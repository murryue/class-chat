package com.classchat.dto;

import java.util.List;

/**
 * 群聊系统前后端交互 DTO / VO 定义集合（使用 Java Record 保证不可变性与简洁性）。
 */
public class ChatDtos {

    /** 匿名身份信息 */
    public record IdentityVO(String token, String nickname, String avatar) {}

    /** 单条消息下某类表情的点赞汇总（含点赞用户 token 列表，便于前端判断是否已点） */
    public record ReactionSummaryVO(String emoji, int count, List<String> users) {}

    /** 被引用消息的摘要预览 */
    public record ReplyPreviewVO(Long id, String senderName, String msgType, String content, String imageUrl) {}

    /** 返回给前端渲染的完整消息视图对象 */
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

    /** 客户端发送新消息请求体 */
    public record SendMessageRequest(
            String senderToken,
            String senderName,
            String senderAvatar,
            String msgType,
            String content,
            String imageUrl,
            Long replyToId
    ) {}

    /** 切换（点赞/取消）表情回应请求体 */
    public record ToggleReactionRequest(Long messageId, String userToken, String emoji) {}

    /** 表情回应变更广播载荷 */
    public record ReactionUpdateVO(Long messageId, List<ReactionSummaryVO> reactions) {}

    /** 当前在线人数与在线成员列表 */
    public record OnlineStatusVO(int count, List<IdentityVO> users) {}

    /** 历史消息游标分页响应 */
    public record HistoryResponse(List<ChatMessageVO> items, boolean hasMore) {}

    /** 图片上传成功响应 */
    public record UploadResponse(String url, String filename, long size) {}
}
