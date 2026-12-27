CREATE DATABASE IF NOT EXISTS class_chat
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_unicode_ci;

USE class_chat;

CREATE TABLE IF NOT EXISTS chat_message (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
    sender_token    VARCHAR(64)  NOT NULL COMMENT '匿名会话标识',
    sender_name     VARCHAR(64)  NOT NULL COMMENT '发送时的匿名花名快照',
    sender_avatar   VARCHAR(128) NOT NULL COMMENT '头像表情与配色',
    msg_type        VARCHAR(16)  NOT NULL DEFAULT 'TEXT' COMMENT 'TEXT / IMAGE',
    content         TEXT         NULL     COMMENT '文本内容',
    image_url       VARCHAR(512) NULL     COMMENT '图片访问路径',
    reply_to_id     BIGINT       NULL     COMMENT '被引用的消息 ID',
    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    INDEX idx_created_id (id DESC)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS chat_message_reaction (
    id           BIGINT      PRIMARY KEY AUTO_INCREMENT,
    message_id   BIGINT      NOT NULL,
    user_token   VARCHAR(64) NOT NULL,
    emoji        VARCHAR(16) NOT NULL,
    created_at   DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    UNIQUE KEY uk_msg_user_emoji (message_id, user_token, emoji),
    INDEX idx_msg_id (message_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
