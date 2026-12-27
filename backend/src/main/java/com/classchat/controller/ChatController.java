package com.classchat.controller;

import com.classchat.dto.ChatDtos.*;
import com.classchat.service.ChatMessageService;
import com.classchat.service.FileStorageService;
import com.classchat.service.IdentityService;
import com.classchat.ws.ChatWebSocketHandler;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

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

    @GetMapping("/health")
    public Map<String, Object> health() {
        return Map.of(
                "status", "UP",
                "online", webSocketHandler.getOnlineStatus().count()
        );
    }

    @PostMapping("/identity/random")
    public IdentityVO randomIdentity(@RequestParam(required = false) String token) {
        return identityService.createIdentity(token);
    }

    @GetMapping("/messages")
    public HistoryResponse history(
            @RequestParam(required = false) Long beforeId,
            @RequestParam(defaultValue = "30") int limit
    ) {
        return chatMessageService.getHistory(beforeId, limit);
    }

    @PostMapping("/messages/reaction")
    public ReactionUpdateVO toggleReaction(@RequestBody ToggleReactionRequest req) {
        ReactionUpdateVO update = chatMessageService.toggleReaction(req);
        webSocketHandler.broadcastReactionUpdate(update);
        return update;
    }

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
