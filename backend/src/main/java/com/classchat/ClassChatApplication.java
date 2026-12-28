package com.classchat;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 班级匿名公共群聊后端服务启动类。
 * 扫描 MyBatis-Plus Mapper 接口并启动 Spring Boot 应用。
 */
@SpringBootApplication
@MapperScan("com.classchat.mapper")
public class ClassChatApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClassChatApplication.class, args);
    }
}
