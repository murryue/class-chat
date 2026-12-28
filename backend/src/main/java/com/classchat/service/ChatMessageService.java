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

/**
 * 聊天消息与表情回应核心业务服务。
 * 结合 MySQL 持久化存储与 Redis 最新消息缓存（List），支持游标分页、引用组装与表情点赞统计。
 */
@Service
public class ChatMessageService {

    private static final Logger log = LoggerFactory.getLogger(ChatMessageService.class);

    /** Redis 中缓存最新消息列表的 Key（左侧为最新消息） */
    private static final String RECENT_MESSAGES_KEY = "chat:recent:messages";

    /** 统一输出给前端的 ISO 时间格式 */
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

    /**
     * 校验并保存一条新消息到 MySQL，同时推入 Redis 最新消息缓存。
     */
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
        // 单条文本最长截断至 2000 字符，防止超长刷屏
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

        // 若包含引用回复，查询原消息并组装摘要预览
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

    /**
     * 游标分页查询历史消息（返回按时间从旧到新排列的结果及 hasMore 标记）。
     * 首次进群（beforeId 为空）优先从 Redis 读取，未命中再查 MySQL 并回填缓存。
     */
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
            // 多查 1 条用于判断是否还有更早的历史消息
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

        // 反转为时间正序（旧消息在上，新消息在下）方便前端直接渲染
        List<ChatMessage> ordered = new ArrayList<>(entities);
        Collections.reverse(ordered);

        List<ChatMessageVO> vos = enrichMessages(ordered);
        return new HistoryResponse(vos, hasMore);
    }

    /**
     * 切换消息的表情回应：已点过则取消，未点过则新增，返回该消息最新表情汇总。
     */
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

    /**
     * 查询单条消息下的全部表情回应并按表情分组汇总。
     */
    public List<ReactionSummaryVO> getReactionsForMessage(Long messageId) {
        LambdaQueryWrapper<ChatMessageReaction> qw = new LambdaQueryWrapper<>();
        qw.eq(ChatMessageReaction::getMessageId, messageId).orderByAsc(ChatMessageReaction::getId);
        return summarizeReactions(reactionMapper.selectList(qw));
    }

    /**
     * 批量补全消息列表中的“引用原消息摘要”与“表情回应汇总”，避免 N+1 查询。
     */
    private List<ChatMessageVO> enrichMessages(List<ChatMessage> messages) {
        if (messages.isEmpty()) {
            return List.of();
        }
        List<Long> ids = messages.stream().map(ChatMessage::getId).toList();

        // 1. 批量加载被引用的原消息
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

        // 2. 批量加载这批消息对应的全部表情回应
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

    /**
     * 将明细表记录按表情类型聚合成 ReactionSummaryVO 列表（保持首次出现顺序）。
     */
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

    /** 将新消息写入 Redis 列表头部并裁剪长度，异常时降级不影响主流程 */
    private void pushRecentCache(ChatMessage entity) {
        try {
            String json = objectMapper.writeValueAsString(entity);
            redisTemplate.opsForList().leftPush(RECENT_MESSAGES_KEY, json);
            redisTemplate.opsForList().trim(RECENT_MESSAGES_KEY, 0, recentCacheSize - 1L);
        } catch (Exception e) {
            log.warn("写入 Redis 最新消息缓存失败（已降级）: {}", e.getMessage());
        }
    }

    /** 缓存未命中时使用 MySQL 查询结果预热 Redis 列表 */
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
            log.warn("预热 Redis 最新消息缓存失败（已降级）: {}", e.getMessage());
        }
    }

    /** 尝试从 Redis 读取最新 count 条消息，异常时返回 null 交由 MySQL 兜底 */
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
            log.warn("读取 Redis 缓存失败，自动降级查询 MySQL: {}", e.getMessage());
            return null;
        }
    }

    private String safeText(String val, String fallback) {
        return (val == null || val.isBlank()) ? fallback : val.trim();
    }
}
