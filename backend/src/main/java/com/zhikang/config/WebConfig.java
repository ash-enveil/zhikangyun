package com.zhikang.config;

import com.zhikang.interceptor.LoginInterceptor;
import com.zhikang.interceptor.RoleInterceptor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Web MVC 配置：注册登录拦截器。
 *
 * <p>放行规则（课程 10-23 强调过）：
 * <ul>
 *   <li>/api/common/**：登录、验证码、健康检查，必须先能访问</li>
 *   <li>/error：Spring Boot 内部错误转发，拦了会死循环</li>
 *   <li>*.ico：浏览器自动请求的站点图标</li>
 * </ul>
 */
@Slf4j
@Configuration
public class WebConfig implements WebMvcConfigurer {

    @Autowired
    private LoginInterceptor loginInterceptor;

    @Autowired
    private RoleInterceptor roleInterceptor;

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        log.info("WebConfig.addInterceptors - 注册登录拦截器与角色拦截器");
        // ① 登录拦截器：先校验 Token，并往 request 塞 loginUsername/loginRole/loginEmpId
        registry.addInterceptor(loginInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/common/**",
                        "/error",
                        "*.ico"
                );
        // ② 角色拦截器：再按 @RequireRole 注解校验角色（依赖上一步写入的 loginRole）
        registry.addInterceptor(roleInterceptor)
                .addPathPatterns("/api/**")
                .excludePathPatterns(
                        "/api/common/**",
                        "/error",
                        "*.ico"
                );
    }
}
