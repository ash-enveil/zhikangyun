package com.zhikang.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 跨域配置。
 *
 * <p>前后端分离，前端跑在 5173，后端跑在 8080，浏览器会拦跨域请求，
 * 必须在后端显式声明放行。这里用全局配置（WebMvcConfigurer），
 * 比在每个 Controller 上写 @CrossOrigin 更好维护。
 */
@Slf4j
@Configuration
public class CorsConfig implements WebMvcConfigurer {

    @Value("${zhikang.cors.allowed-origins}")
    private String allowedOrigins;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        log.info("CorsConfig.addCorsMappings - 放行来源: {}", allowedOrigins);
        registry.addMapping("/**")
                // allowedOrigins 不能写 "*"，否则和 allowCredentials 冲突
                .allowedOrigins(allowedOrigins.split(","))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS")
                .allowedHeaders("*")
                .allowCredentials(true)
                .maxAge(3600);
    }
}
