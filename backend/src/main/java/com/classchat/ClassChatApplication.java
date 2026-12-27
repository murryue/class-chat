package com.classchat;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.classchat.mapper")
public class ClassChatApplication {

    public static void main(String[] args) {
        SpringApplication.run(ClassChatApplication.class, args);
    }
}
