package com.classchat.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.nio.file.Paths;

/**
 * Web MVC 基础配置：跨域放行与上传图片的静态资源映射。
 */
@Configuration
public class WebConfig implements WebMvcConfigurer {

    /** 图片存储根目录（来自 application.yml 中的 app.upload-dir） */
    private final String uploadDir;

    public WebConfig(@Value("${app.upload-dir}") String uploadDir) {
        this.uploadDir = uploadDir;
    }

    /**
     * 配置全局 CORS 跨域规则，方便前后端分离开发调试与局域网/公网访问。
     */
    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/**")
                .allowedOriginPatterns("*")
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }

    /**
     * 将 /uploads/** 请求映射到本地磁盘的图片上传目录。
     */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String uri = Paths.get(uploadDir).toAbsolutePath().normalize().toUri().toString();
        if (!uri.endsWith("/")) {
            uri += "/";
        }
        registry.addResourceHandler("/uploads/**")
                .addResourceLocations(uri);
    }
}
