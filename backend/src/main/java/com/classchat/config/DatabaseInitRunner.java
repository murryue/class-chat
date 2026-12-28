package com.classchat.config;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 数据库表结构自检初始化器。
 * 后端每次启动时以幂等方式（CREATE TABLE IF NOT EXISTS）确保核心业务表存在，避免首次部署漏建表。
 */
@Component
public class DatabaseInitRunner implements ApplicationRunner {

    private final JdbcTemplate jdbcTemplate;

    public DatabaseInitRunner(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    @Override
    public void run(ApplicationArguments args) {
        // 初始化聊天消息主表
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS chat_message (
                    id              BIGINT       PRIMARY KEY AUTO_INCREMENT,
                    sender_token    VARCHAR(64)  NOT NULL,
                    sender_name     VARCHAR(64)  NOT NULL,
                    sender_avatar   VARCHAR(128) NOT NULL,
                    msg_type        VARCHAR(16)  NOT NULL DEFAULT 'TEXT',
                    content         TEXT         NULL,
                    image_url       VARCHAR(512) NULL,
                    reply_to_id     BIGINT       NULL,
                    created_at      DATETIME(3)  NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                    INDEX idx_created_id (id DESC)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);

        // 初始化消息表情回应表（唯一索引保证同一用户对同一消息的同一表情仅记录一次）
        jdbcTemplate.execute("""
                CREATE TABLE IF NOT EXISTS chat_message_reaction (
                    id           BIGINT      PRIMARY KEY AUTO_INCREMENT,
                    message_id   BIGINT      NOT NULL,
                    user_token   VARCHAR(64) NOT NULL,
                    emoji        VARCHAR(16) NOT NULL,
                    created_at   DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
                    UNIQUE KEY uk_msg_user_emoji (message_id, user_token, emoji),
                    INDEX idx_msg_id (message_id)
                ) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
                """);
    }
}
