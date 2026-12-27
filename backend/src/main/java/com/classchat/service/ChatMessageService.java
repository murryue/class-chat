package com.classchat.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.classchat.dto.ChatDtos.*;
import com.classchat.entity.ChatMessage;
import com.classchat.entity.ChatMessageReaction;
import com.classchat.mapper.ChatMessageMapper;
import com.classchat.mapper.ChatMessageReactionMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class ChatMessageService {

    private static final Logger log = LoggerFactory.getLogger(ChatMessageService.class);
    private static final String RECENT_MESSAGES_KEY = "chat:recent:messages";
    private static final DateTimeFormatter ISO_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS");

    private final ChatMessageMapper messageMapper;
    private final ChatMessageReactionMapper reactionMapper;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final int recentCacheSize;

    public ChatMessageService(
            ChatMessageMapper messageMapper,
            ChatMessageReactionMapper reactionMapper,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            @Value("${app.recent-cache-size:100}") int recentCacheSize
    ) {
        this.messageMapper = messageMapper;
        this.reactionMapper = reactionMapper;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.recentCacheSize = recentCacheSize;
    }

    public ChatMessageVO saveMessage(SendMessageRequest req) {
        String msgType = (req.msgType() == null || req.msgType().isBlank()) ? "TEXT" : req.msgType().toUpperCase();
        String content = req.content() == null ? "" : req.content().trim();
        String imageUrl = req.imageUrl() == null ? "" : req.imageUrl().trim();

        if ("TEXT".equals(msgType) && content.isEmpty()) {
            throw new IllegalArgumentException("消息内容不能为空");
        }
        if ("IMAGE".equals(msgType) && imageUrl.isEmpty()) {
            throw new IllegalArgumentException("图片地址不能为空");
        }
        if (content.length() > 2000) {
            content = content.substring(0, 2000);
        }

        ChatMessage entity = new ChatMessage();
        entity.setSenderToken(safeText(req.senderToken(), "anonymous"));
        entity.setSenderName(safeText(req.senderName(), "匿名同学"));
        entity.setSenderAvatar(safeText(req.senderAvatar(), "🐱|#DBEAFE|#2563EB"));
        entity.setMsgType(msgType);
        entity.setContent(content.isEmpty() ? null : content);
        entity.setImageUrl(imageUrl.isEmpty() ? null : imageUrl);
        entity.setReplyToId(req.replyToId());
        entity.setCreatedAt(LocalDateTime.now());

        messageMapper.insert(entity);

        ReplyPreviewVO replyPreview = null;
        if (entity.getReplyToId() != null) {
            ChatMessage parent = messageMapper.selectById(entity.getReplyToId());
            if (parent != null) {
                replyPreview = toReplyPreview(parent);
            }
        }

        ChatMessageVO vo = toVO(entity, replyPreview, List.of());
        pushRecentCache(entity);
        return vo;
    }

    public HistoryResponse getHistory(Long beforeId, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, 50));
        List<ChatMessage> entities = null;

        if (beforeId == null) {
            entities = readRecentFromCache(safeLimit + 1);
        }

        if (entities == null || entities.isEmpty()) {
            LambdaQueryWrapper<ChatMessage> qw = new LambdaQueryWrapper<>();
            if (beforeId != null) {
                qw.lt(ChatMessage::getId, beforeId);
            }
            qw.orderByDesc(ChatMessage::getId).last("LIMIT " + (safeLimit + 1));
            entities = messageMapper.selectList(qw);
            if (beforeId == null && !entities.isEmpty()) {
                warmRecentCache(entities);
            }
        }

        boolean hasMore = entities.size() > safeLimit;
        if (hasMore) {
            entities = new ArrayList<>(entities.subList(0, safeLimit));
        }

        // Reverse to chronological ascending order (oldest -> newest)
        List<ChatMessage> ordered = new ArrayList<>(entities);
        Collections.reverse(ordered);

        List<ChatMessageVO> vos = enrichMessages(ordered);
        return new HistoryResponse(vos, hasMore);
    }

    public ReactionUpdateVO toggleReaction(ToggleReactionRequest req) {
        if (req.messageId() == null || req.userToken() == null || req.userToken().isBlank()
                || req.emoji() == null || req.emoji().isBlank()) {
            throw new IllegalArgumentException("表情回应参数不完整");
        }
        String emoji = req.emoji().trim();
        if (emoji.length() > 16) {
            throw new IllegalArgumentException("无效的表情");
        }

        LambdaQueryWrapper<ChatMessageReaction> qw = new LambdaQueryWrapper<>();
        qw.eq(ChatMessageReaction::getMessageId, req.messageId())
                .eq(ChatMessageReaction::getUserToken, req.userToken())
                .eq(ChatMessageReaction::getEmoji, emoji);

        ChatMessageReaction existing = reactionMapper.selectOne(qw);
        if (existing != null) {
            reactionMapper.deleteById(existing.getId());
        } else {
            ChatMessageReaction reaction = new ChatMessageReaction();
            reaction.setMessageId(req.messageId());
            reaction.setUserToken(req.userToken());
            reaction.setEmoji(emoji);
            reaction.setCreatedAt(LocalDateTime.now());
            reactionMapper.insert(reaction);
        }

        List<ReactionSummaryVO> summaries = getReactionsForMessage(req.messageId());
        return new ReactionUpdateVO(req.messageId(), summaries);
    }

    public List<ReactionSummaryVO> getReactionsForMessage(Long messageId) {
        LambdaQueryWrapper<ChatMessageReaction> qw = new LambdaQueryWrapper<>();
        qw.eq(ChatMessageReaction::getMessageId, messageId).orderByAsc(ChatMessageReaction::getId);
        return summarizeReactions(reactionMapper.selectList(qw));
    }

    private List<ChatMessageVO> enrichMessages(List<ChatMessage> messages) {
        if (messages.isEmpty()) {
            return List.of();
        }
        List<Long> ids = messages.stream().map(ChatMessage::getId).toList();

        // Batch load reply previews
        Set<Long> replyIds = messages.stream()
                .map(ChatMessage::getReplyToId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        Map<Long, ReplyPreviewVO> replyMap = new HashMap<>();
        if (!replyIds.isEmpty()) {
            for (ChatMessage parent : messageMapper.selectByIds(replyIds)) {
                replyMap.put(parent.getId(), toReplyPreview(parent));
            }
        }

        // Batch load reactions
        LambdaQueryWrapper<ChatMessageReaction> rqw = new LambdaQueryWrapper<>();
        rqw.in(ChatMessageReaction::getMessageId, ids).orderByAsc(ChatMessageReaction::getId);
        Map<Long, List<ChatMessageReaction>> reactionByMsg = reactionMapper.selectList(rqw)
                .stream()
                .collect(Collectors.groupingBy(ChatMessageReaction::getMessageId));

        List<ChatMessageVO> result = new ArrayList<>(messages.size());
        for (ChatMessage msg : messages) {
            ReplyPreviewVO reply = msg.getReplyToId() == null ? null : replyMap.get(msg.getReplyToId());
            List<ReactionSummaryVO> reactions = summarizeReactions(reactionByMsg.getOrDefault(msg.getId(), List.of()));
            result.add(toVO(msg, reply, reactions));
        }
        return result;
    }

    private List<ReactionSummaryVO> summarizeReactions(List<ChatMessageReaction> list) {
        if (list.isEmpty()) {
            return List.of();
        }
        Map<String, List<String>> grouped = new LinkedHashMap<>();
        for (ChatMessageReaction r : list) {
            grouped.computeIfAbsent(r.getEmoji(), k -> new ArrayList<>()).add(r.getUserToken());
        }
        List<ReactionSummaryVO> summaries = new ArrayList<>(grouped.size());
        for (Map.Entry<String, List<String>> entry : grouped.entrySet()) {
            summaries.add(new ReactionSummaryVO(entry.getKey(), entry.getValue().size(), entry.getValue()));
        }
        return summaries;
    }

    private ChatMessageVO toVO(ChatMessage entity, ReplyPreviewVO replyPreview, List<ReactionSummaryVO> reactions) {
        String createdAtStr = entity.getCreatedAt() == null ? "" : entity.getCreatedAt().format(ISO_FMT);
        return new ChatMessageVO(
                entity.getId(),
                entity.getSenderToken(),
                entity.getSenderName(),
                entity.getSenderAvatar(),
                entity.getMsgType(),
                entity.getContent(),
                entity.getImageUrl(),
                entity.getReplyToId(),
                replyPreview,
                createdAtStr,
                reactions
        );
    }

    private ReplyPreviewVO toReplyPreview(ChatMessage parent) {
        String snippet = parent.getContent();
        if (snippet != null && snippet.length() > 60) {
            snippet = snippet.substring(0, 60) + "...";
        }
        return new ReplyPreviewVO(parent.getId(), parent.getSenderName(), parent.getMsgType(), snippet, parent.getImageUrl());
    }

    private void pushRecentCache(ChatMessage entity) {
        try {
            String json = objectMapper.writeValueAsString(entity);
            redisTemplate.opsForList().leftPush(RECENT_MESSAGES_KEY, json);
            redisTemplate.opsForList().trim(RECENT_MESSAGES_KEY, 0, recentCacheSize - 1L);
        } catch (Exception e) {
            log.warn("Failed to push recent message to Redis cache: {}", e.getMessage());
        }
    }

    private void warmRecentCache(List<ChatMessage> descEntities) {
        try {
            redisTemplate.delete(RECENT_MESSAGES_KEY);
            List<String> serialized = new ArrayList<>(descEntities.size());
            for (ChatMessage msg : descEntities) {
                serialized.add(objectMapper.writeValueAsString(msg));
            }
            if (!serialized.isEmpty()) {
                redisTemplate.opsForList().rightPushAll(RECENT_MESSAGES_KEY, serialized);
                redisTemplate.opsForList().trim(RECENT_MESSAGES_KEY, 0, recentCacheSize - 1L);
            }
        } catch (Exception e) {
            log.warn("Failed to warm Redis cache: {}", e.getMessage());
        }
    }

    private List<ChatMessage> readRecentFromCache(int count) {
        try {
            List<String> raw = redisTemplate.opsForList().range(RECENT_MESSAGES_KEY, 0, count - 1L);
            if (raw == null || raw.isEmpty()) {
                return null;
            }
            List<ChatMessage> result = new ArrayList<>(raw.size());
            for (String s : raw) {
                result.add(objectMapper.readValue(s, ChatMessage.class));
            }
            return result;
        } catch (Exception e) {
            log.warn("Failed to read recent messages from Redis, falling back to MySQL: {}", e.getMessage());
            return null;
        }
    }

    private String safeText(String val, String fallback) {
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }
}
