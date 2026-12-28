package com.classchat.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.LocalDateTime;

/**
 * 消息表情回应实体类，对应数据库表 chat_message_reaction。
 */
@TableName("chat_message_reaction")
public class ChatMessageReaction {

    /** 主键自增 ID */
    @TableId(type = IdType.AUTO)
    private Long id;

    /** 关联的消息 ID */
    private Long messageId;

    /** 点赞用户的匿名会话标识 */
    private String userToken;

    /** 回应的表情符号（如 👍、😂、❤️） */
    private String emoji;

    /** 创建时间 */
    private LocalDateTime createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getMessageId() { return messageId; }
    public void setMessageId(Long messageId) { this.messageId = messageId; }
    public String getUserToken() { return userToken; }
    public void setUserToken(String userToken) { this.userToken = userToken; }
    public String getEmoji() { return emoji; }
    public void setEmoji(String emoji) { this.emoji = emoji; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
