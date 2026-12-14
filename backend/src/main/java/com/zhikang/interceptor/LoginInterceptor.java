package com.zhikang.interceptor;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhikang.common.MyMessage;
import com.zhikang.util.JwtUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * 登录拦截器。
 *
 * <p>课程 10-23 讲的坑：前后端分离时拦截器里 response.sendRedirect 是无效的，
 * 所以这里改成"返回 401 JSON"，让前端自己判断跳登录页。
 *
 * <p>Token 从请求头 Authorization 取，不带 Bearer 前缀（我们自己在 service.js 里拼）。
 */
@Slf4j
@Component
public class LoginInterceptor implements HandlerInterceptor {

    @Autowired
    private JwtUtil jwtUtil;

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {
        // 浏览器预检请求直接放行，否则跨域一定失败
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        String token = request.getHeader("Authorization");
        if (token == null || token.isBlank()) {
            token = request.getParameter("token");
        }
        String username = jwtUtil.getUsername(token);

        if (username == null) {
            log.warn("LoginInterceptor.preHandle - 未登录或 Token 失效，URI={}", request.getRequestURI());
            writeUnauthorized(response);
            return false;
        }

        log.debug("LoginInterceptor.preHandle - 用户 {} 通过鉴权，URI={}", username, request.getRequestURI());
        // 把用户名、角色、关联员工 ID 塞进 request，Controller / 后续拦截器随时能拿
        request.setAttribute("loginUsername", username);
        request.setAttribute("loginRole", jwtUtil.getRole(token));
        request.setAttribute("loginEmpId", jwtUtil.getEmpId(token));
        return true;
    }

    /** 前后端分离不能跳转，直接写 JSON 回去 */
    private void writeUnauthorized(HttpServletResponse response) throws Exception {
        response.setStatus(HttpServletResponse.SC_OK);
        response.setContentType("application/json;charset=UTF-8");
        MyMessage<Void> body = MyMessage.unauthorized("登录已过期，请重新登录");
        response.getWriter().write(MAPPER.writeValueAsString(body));
    }
}
