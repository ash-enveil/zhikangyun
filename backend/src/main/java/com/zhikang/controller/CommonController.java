package com.zhikang.controller;

import com.zhikang.common.MyMessage;
import com.zhikang.dto.LoginRequest;
import com.zhikang.service.AiService;
import com.zhikang.service.AuthService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/**
 * 公共接口控制器：验证码、登录、健康检查。
 *
 * <p>这几个接口必须在拦截器里放行（/api/common/**），否则用户根本没法登录。
 */
@Slf4j
@RestController
@RequestMapping("/api/common")
public class CommonController {

    @Autowired
    private AuthService authService;

    @Autowired
    private AiService aiService;

    /** 获取验证码：返回 Base64 图片 + 验证码临时 Token */
    @GetMapping("/captcha")
    public MyMessage<Map<String, Object>> captcha() {
        log.info("CommonController.captcha - 获取验证码");
        return MyMessage.ok(authService.captcha());
    }

    /** 登录 */
    @PostMapping("/login")
    public MyMessage<Map<String, Object>> login(@RequestBody LoginRequest req) {
        log.info("CommonController.login - 用户 {} 请求登录", req.getUsername());
        return MyMessage.ok("登录成功", authService.login(req));
    }

    /** 系统健康检查（前端启动时探活） */
    @GetMapping("/health")
    public MyMessage<Map<String, Object>> health() {
        log.info("CommonController.health - 系统健康检查");
        Map<String, Object> data = new HashMap<>();
        data.put("backend", "ok");
        data.put("timestamp", System.currentTimeMillis());
        data.putAll(aiService.health());
        return MyMessage.ok(data);
    }
}
