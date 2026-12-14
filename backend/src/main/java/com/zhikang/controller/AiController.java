package com.zhikang.controller;

import com.zhikang.common.BizException;
import com.zhikang.common.MyMessage;
import com.zhikang.common.Roles;
import com.zhikang.dto.AiInterpretRequest;
import com.zhikang.dto.AiInterpretResult;
import com.zhikang.dto.AiRecommendRequest;
import com.zhikang.dto.AiRecommendResult;
import com.zhikang.service.AiService;
import com.zhikang.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * AI 能力控制器 —— 这是整个项目最核心的两个接口。
 *
 * <p>两个能力都是"大模型优先 + 规则兜底"，返回里的 source 字段如实标注来源。
 */
@Slf4j
@RestController
@RequestMapping("/api/ai")
public class AiController {

    @Autowired
    private AiService aiService;

    @Autowired
    private ReportService reportService;

    /**
     * 智能套餐推荐。
     *
     * <p>请求体：{empId} 或 {age, gender, workType, position, remark}。
     * 员工角色如果传了 empId，必须是自己本人，避免借推荐接口窥探他人档案。
     */
    @PostMapping("/recommend")
    public MyMessage<AiRecommendResult> recommend(@RequestBody AiRecommendRequest req, HttpServletRequest request) {
        log.info("AiController.recommend - 套餐推荐请求，empId={}", req.getEmpId());
        if (Roles.EMPLOYEE.equals(role(request)) && req.getEmpId() != null
                && !req.getEmpId().equals(currentEmpId(request))) {
            throw BizException.forbidden("员工只能为本人推荐体检套餐");
        }
        return MyMessage.ok("推荐完成", aiService.recommend(req));
    }

    /**
     * 报告白话解读。员工只能解读本人报告。
     *
     * <p>请求体：{reportId, forceRefresh}
     */
    @PostMapping("/interpret")
    public MyMessage<AiInterpretResult> interpret(@RequestBody AiInterpretRequest req, HttpServletRequest request) {
        log.info("AiController.interpret - 报告解读请求，reportId={}", req.getReportId());
        if (req.getReportId() == null) {
            return MyMessage.badRequest("缺少报告 ID");
        }
        reportService.checkViewPermission(req.getReportId(), role(request), currentEmpId(request));
        return MyMessage.ok("解读完成", aiService.interpret(req.getReportId(), req.getForceRefresh()));
    }

    /** AI 微服务状态探测 */
    @GetMapping("/health")
    public MyMessage<Map<String, Object>> health() {
        log.info("AiController.health - 探测 AI 微服务");
        return MyMessage.ok(aiService.health());
    }

    // ---------- 从 request 取登录上下文 ----------

    private String role(HttpServletRequest request) {
        Object r = request.getAttribute("loginRole");
        return r == null ? null : r.toString();
    }

    private Long currentEmpId(HttpServletRequest request) {
        Object e = request.getAttribute("loginEmpId");
        return e == null ? null : Long.valueOf(e.toString());
    }
}
