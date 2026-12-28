package com.classchat.controller;

import com.classchat.dto.ChatDtos.*;
import com.classchat.service.ChatMessageService;
import com.classchat.service.FileStorageService;
import com.classchat.service.IdentityService;
import com.classchat.ws.ChatWebSocketHandler;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

/**
 * 班级匿名公共群聊 REST API 控制器。
 * 提供服务健康检查、匿名身份生成/换马甲、历史消息分页、表情回应与图片上传接口。
 */
@Tag(name = "群聊核心接口", description = "健康检查、匿名身份、历史消息、表情回应与图片上传")
@RestController
@RequestMapping("/api")
public class ChatController {

    private final IdentityService identityService;
    private final ChatMessageService chatMessageService;
    private final FileStorageService fileStorageService;
    private final ChatWebSocketHandler webSocketHandler;

    public ChatController(
            IdentityService identityService,
            ChatMessageService chatMessageService,
            FileStorageService fileStorageService,
            ChatWebSocketHandler webSocketHandler
    ) {
        this.identityService = identityService;
        this.chatMessageService = chatMessageService;
        this.fileStorageService = fileStorageService;
        this.webSocketHandler = webSocketHandler;
    }

    /**
     * 健康检查接口，返回服务状态和当前 WebSocket 在线人数。
     */
    @Operation(summary = "服务健康检查与当前在线人数")
    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "online", webSocketHandler.getOnlineStatus().count()
        );
    }

    /**
     * 随机生成匿名身份；若传入已有 token，则保留原 token 仅刷新花名和头像（实现“换马甲”）。
     */
    @Operation(summary = "生成或刷新随机匿名身份（换马甲）")
    @PostMapping("/identity/random")
    public IdentityVO randomIdentity(
            @Parameter(description = "已有匿名会话 token，不传则生成新 token")
            @RequestParam(required = false) String token
    ) {
        return identityService.createIdentity(token);
    }

    /**
     * 游标分页拉取历史消息：首页不传 beforeId 优先读 Redis 缓存，向上翻页传最早消息 ID 查 MySQL。
     */
    @Operation(summary = "游标分页拉取历史消息（优先命中 Redis 缓存）")
    @GetMapping("/messages")
    public HistoryResponse history(
            @Parameter(description = "游标消息 ID，不传则拉取最新消息")
            @RequestParam(required = false) Long beforeId,
            @Parameter(description = "每页条数（1~50）")
            @RequestParam(defaultValue = "30") int limit
    ) {
        return chatMessageService.getHistory(beforeId, limit);
    }

    /**
     * 通过 HTTP 方式切换某条消息的表情回应，并同步通过 WebSocket 广播给所有在线成员。
     */
    @Operation(summary = "点赞或取消消息表情回应")
    @PostMapping("/messages/reaction")
    public ReactionUpdateVO toggleReaction(@RequestBody ToggleReactionRequest req) {
        ReactionUpdateVO update = chatMessageService.toggleReaction(req);
        webSocketHandler.broadcastReactionUpdate(update);
        return update;
    }

    /**
     * 上传聊天图片并落盘到本地静态目录，返回可直接访问的相对路径 /uploads/...。
     */
    @Operation(summary = "上传聊天图片（JPG/PNG/GIF/WebP，单张 ≤ 5MB）")
    @PostMapping("/upload/image")
    public ResponseEntity<?> uploadImage(@RequestParam("file") MultipartFile file) {
        try {
            return ResponseEntity.ok(fileStorageService.storeImage(file));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (IOException e) {
            return ResponseEntity.internalServerError().body(Map.of("message", "图片保存失败"));
        }
    }
}
