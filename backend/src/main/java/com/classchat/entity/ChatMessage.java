package com.classchat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 聊天消息实体类，对应数据库表 chat_message。
 */
@TableName("chat_message")
public class ChatMessage {

    /** 主键自增 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 发送者匿名会话标识（同一浏览器持久化，换马甲不变） */
    private String senderToken;

    /** 发送消息时的匿名花名快照 */
    private String senderName;

    /** 发送消息时的头像与配色快照（格式：表情|背景色|前景色） */
    private String senderAvatar;

    /** 消息类型：TEXT（文本）/ IMAGE（图片） */
    private String msgType;

    /** 文本消息内容 */
    private String content;

    /** 图片消息访问路径（相对路径 /uploads/...） */
    private String imageUrl;

    /** 被引用的原消息 ID（非引用消息为 null） */
    private Long replyToId;

    /** 消息创建时间 */
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getSenderToken() { return senderToken; }
    public void setSenderToken(String senderToken) { this.senderToken = senderToken; }
    public String getSenderName() { return senderName; }
    public void setSenderName(String senderName) { this.senderName = senderName; }
    public String getSenderAvatar() { return senderAvatar; }
    public void setSenderAvatar(String senderAvatar) { this.senderAvatar = senderAvatar; }
    public String getMsgType() { return msgType; }
    public void setMsgType(String msgType) { this.msgType = msgType; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public Long getReplyToId() { return replyToId; }
    public void setReplyToId(Long replyToId) { this.replyToId = replyToId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
