package com.classchat.ws;

import com.classchat.dto.ChatDtos.*;
import com.classchat.service.ChatMessageService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketHandler.class);
    private static final String ONLINE_USERS_KEY = "chat:online:users";

    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, IdentityVO> sessionIdentities = new ConcurrentHashMap<>();

    private final ChatMessageService chatMessageService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public ChatWebSocketHandler(
            ChatMessageService chatMessageService,
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper
    ) {
        this.chatMessageService = chatMessageService;
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), session);
        broadcastOnlineStatus();
    }

    @Override
    protected void handleTextMessage(WebSocketSession session, TextMessage message) {
        try {
            JsonNode root = objectMapper.readTree(message.getPayload());
            String type = root.path("type").asString("");
            JsonNode payload = root.path("payload");

            switch (type) {
                case "PING" -> sendToSession(session, Map.of("type", "PONG"));
                case "IDENTIFY" -> {
                    IdentityVO identity = objectMapper.treeToValue(payload, IdentityVO.class);
                    if (identity != null && identity.token() != null && !identity.token().isBlank()) {
                        sessionIdentities.put(session.getId(), identity);
                        syncRedisOnline();
                        broadcastOnlineStatus();
                    }
                }
                case "MESSAGE" -> {
                    SendMessageRequest req = objectMapper.treeToValue(payload, SendMessageRequest.class);
                    ChatMessageVO saved = chatMessageService.saveMessage(req);
                    broadcast(Map.of("type", "NEW_MESSAGE", "payload", saved));
                }
                case "REACTION" -> {
                    ToggleReactionRequest req = objectMapper.treeToValue(payload, ToggleReactionRequest.class);
                    ReactionUpdateVO update = chatMessageService.toggleReaction(req);
                    broadcast(Map.of("type", "REACTION_UPDATE", "payload", update));
                }
                default -> sendToSession(session, Map.of("type", "ERROR", "payload", Map.of("message", "未知消息类型: " + type)));
            }
        } catch (Exception e) {
            log.warn("WebSocket message error: {}", e.getMessage());
            sendToSession(session, Map.of("type", "ERROR", "payload", Map.of("message", e.getMessage() == null ? "消息处理失败" : e.getMessage())));
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
        sessionIdentities.remove(session.getId());
        syncRedisOnline();
        broadcastOnlineStatus();
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        sessions.remove(session.getId());
        sessionIdentities.remove(session.getId());
        syncRedisOnline();
        broadcastOnlineStatus();
    }

    public void broadcastReactionUpdate(ReactionUpdateVO update) {
        broadcast(Map.of("type", "REACTION_UPDATE", "payload", update));
    }

    public OnlineStatusVO getOnlineStatus() {
        Map<String, IdentityVO> uniqueByToken = new LinkedHashMap<>();
        for (IdentityVO id : sessionIdentities.values()) {
            if (id != null && id.token() != null) {
                uniqueByToken.put(id.token(), id);
            }
        }
        int count = Math.max(uniqueByToken.size(), sessions.size());
        List<IdentityVO> users = new ArrayList<>(uniqueByToken.values());
        return new OnlineStatusVO(count, users);
    }

    private void broadcastOnlineStatus() {
        broadcast(Map.of("type", "ONLINE_COUNT", "payload", getOnlineStatus()));
    }

    private void syncRedisOnline() {
        try {
            redisTemplate.delete(ONLINE_USERS_KEY);
            List<String> tokens = sessionIdentities.values().stream()
                    .map(IdentityVO::token)
                    .filter(t -> t != null && !t.isBlank())
                    .distinct()
                    .toList();
            if (!tokens.isEmpty()) {
                redisTemplate.opsForSet().add(ONLINE_USERS_KEY, tokens.toArray(new String[0]));
            }
        } catch (Exception e) {
            log.debug("Redis online sync skipped: {}", e.getMessage());
        }
    }

    private void broadcast(Object data) {
        String json = objectMapper.writeValueAsString(data);
        TextMessage textMessage = new TextMessage(json);
        for (WebSocketSession s : sessions.values()) {
            if (s.isOpen()) {
                synchronized (s) {
                    try {
                        s.sendMessage(textMessage);
                    } catch (IOException e) {
                        log.debug("Failed to send to session {}: {}", s.getId(), e.getMessage());
                    }
                }
            }
        }
    }

    private void sendToSession(WebSocketSession session, Object data) {
        if (!session.isOpen()) {
            return;
        }
        String json = objectMapper.writeValueAsString(data);
        synchronized (session) {
            try {
                session.sendMessage(new TextMessage(json));
            } catch (IOException e) {
                log.debug("Failed to reply to session {}: {}", session.getId(), e.getMessage());
            }
        }
    }
}
