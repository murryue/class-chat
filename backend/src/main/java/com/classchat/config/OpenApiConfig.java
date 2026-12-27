package com.classchat.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI classChatOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("班级匿名公共群聊 API")
                        .version("1.0.0")
                        .description("班级匿名公共群聊 Web 项目后端实时 OpenAPI 文档（支持 Apifox 一键 URL 同步）。WebSocket 端点：/ws/chat"));
    }
}
