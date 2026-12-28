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

/**
 * 群聊 WebSocket 实时消息处理器。
 * 负责维护在线会话连接池、同步在线人数到 Redis、处理心跳、消息广播与表情回应实时同步。
 */
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private static final Logger log = LoggerFactory.getLogger(ChatWebSocketHandler.class);

    /** Redis 中记录当前在线匿名用户 token 集合的 Key */
    private static final String ONLINE_USERS_KEY = "chat:online:users";

    /** 已建立的 WebSocket 会话映射（key 为 sessionId） */
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();

    /** 每个会话当前绑定的匿名身份信息（换马甲时会实时覆盖） */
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

    /** 新客户端连接建立时加入会话池并广播最新在线人数 */
    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        sessions.put(session.getId(), session);
        broadcastOnlineStatus();
    }

    /**
     * 处理客户端发来的 JSON 文本帧，根据 type 分发到对应事件：
     * - PING：心跳保活
     * - IDENTIFY：上报或更新匿名身份
     * - MESSAGE：发送新聊天消息并持久化广播
     * - REACTION：切换消息表情回应并广播
     */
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
            log.warn("WebSocket 消息处理异常: {}", e.getMessage());
            sendToSession(session, Map.of("type", "ERROR", "payload", Map.of("message", e.getMessage() == null ? "消息处理失败" : e.getMessage())));
        }
    }

    /** 连接关闭时清理会话与身份，并广播最新在线人数 */
    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
        sessionIdentities.remove(session.getId());
        syncRedisOnline();
        broadcastOnlineStatus();
    }

    /** 连接传输异常时同样清理会话并刷新在线人数 */
    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        sessions.remove(session.getId());
        sessionIdentities.remove(session.getId());
        syncRedisOnline();
        broadcastOnlineStatus();
    }

    /** 供 REST 控制器调用，广播表情回应变更 */
    public void broadcastReactionUpdate(ReactionUpdateVO update) {
        broadcast(Map.of("type", "REACTION_UPDATE", "payload", update));
    }

    /** 汇总当前在线人数与去重后的在线成员匿名列表 */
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

    /** 将在线用户 token 集合同步到 Redis Set，便于监控或后续扩展 */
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
            log.debug("同步在线状态到 Redis 失败（已忽略）: {}", e.getMessage());
        }
    }

    /** 向所有处于打开状态的客户端会话线程安全地广播消息 */
    private void broadcast(Object data) {
        String json = objectMapper.writeValueAsString(data);
        TextMessage textMessage = new TextMessage(json);
        for (WebSocketSession s : sessions.values()) {
            if (s.isOpen()) {
                synchronized (s) {
                    try {
                        s.sendMessage(textMessage);
                    } catch (IOException e) {
                        log.debug("向会话 {} 广播失败: {}", s.getId(), e.getMessage());
                    }
                }
            }
        }
    }

    /** 向单个客户端会话发送响应消息 */
    private void sendToSession(WebSocketSession session, Object data) {
        if (!session.isOpen()) {
            return;
        }
        String json = objectMapper.writeValueAsString(data);
        synchronized (session) {
            try {
                session.sendMessage(new TextMessage(json));
            } catch (IOException e) {
                log.debug("向会话 {} 回复失败: {}", session.getId(), e.getMessage());
            }
        }
    }
}
