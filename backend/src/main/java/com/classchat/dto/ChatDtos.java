package com.classchat.dto;

import java.util.List;

public class ChatDtos {

    public record IdentityVO(String token, String nickname, String avatar) {}

    public record ReactionSummaryVO(String emoji, int count, List<String> users) {}

    public record ReplyPreviewVO(Long id, String senderName, String msgType, String content, String imageUrl) {}

    public record ChatMessageVO(
            Long id,
            String senderToken,
            String senderName,
            String senderAvatar,
            String msgType,
            String content,
            String imageUrl,
            Long replyToId,
            ReplyPreviewVO replyPreview,
            String createdAt,
            List<ReactionSummaryVO> reactions
    ) {}

    public record SendMessageRequest(
            String senderToken,
            String senderName,
            String senderAvatar,
            String msgType,
            String content,
            String imageUrl,
            Long replyToId
    ) {}

    public record ToggleReactionRequest(Long messageId, String userToken, String emoji) {}

    public record ReactionUpdateVO(Long messageId, List<ReactionSummaryVO> reactions) {}

    public record OnlineStatusVO(int count, List<IdentityVO> users) {}

    public record HistoryResponse(List<ChatMessageVO> items, boolean hasMore) {}

    public record UploadResponse(String url, String filename, long size) {}
}
