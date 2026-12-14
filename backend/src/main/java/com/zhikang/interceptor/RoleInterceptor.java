package com.zhikang.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhikang.annotation.RequireRole;
import com.zhikang.common.MyMessage;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.util.Arrays;

/**
 * 角色权限拦截器。
 *
 * <p>依赖 {@link LoginInterceptor} 先行完成登录校验并往 request 里塞了
 * {@code loginRole}，这里只负责比对 {@link RequireRole} 声明的角色：
 * <ul>
 *   <li>方法/类上没有 {@code @RequireRole} → 直接放行（默认所有登录用户可访问）</li>
 *   <li>有注解但当前角色不在白名单 → 返回 403 JSON</li>
 * </ul>
 *
 * <p>注册顺序必须在 LoginInterceptor 之后，否则拿不到 loginRole。
 */
@Slf4j
@Component
public class RoleInterceptor implements HandlerInterceptor {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        if (!(handler instanceof HandlerMethod handlerMethod)) {
            return true;
        }

        // 方法级优先，其次类级
        RequireRole requireRole = handlerMethod.getMethodAnnotation(RequireRole.class);
        if (requireRole == null) {
            requireRole = handlerMethod.getBeanType().getAnnotation(RequireRole.class);
        }
        if (requireRole == null) {
            return true;
        }

        String role = (String) request.getAttribute("loginRole");
        if (role == null || Arrays.stream(requireRole.value()).noneMatch(role::equals)) {
            log.warn("RoleInterceptor.preHandle - 角色 [{}] 越权访问 URI={}，要求角色 {}",
                    role, request.getRequestURI(), Arrays.toString(requireRole.value()));
            writeForbidden(response);
            return false;
        }
        return true;
    }

    /** 与登录拦截器一致：前后端分离不跳转，直接写 JSON 回去 */
    private void writeForbidden(HttpServletResponse response) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        MyMessage<Void> body = MyMessage.forbidden("没有权限执行此操作");
        response.getWriter().write(MAPPER.writeValueAsString(body));
    }
}
