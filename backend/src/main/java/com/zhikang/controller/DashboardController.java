package com.zhikang.controller;

import com.zhikang.common.MyMessage;
import com.zhikang.dto.DashboardVO;
import com.zhikang.service.DashboardService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 首页看板控制器。 */
@Slf4j
@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    @Autowired
    private DashboardService dashboardService;

    /** 首页全部统计卡片 */
    @GetMapping("/overview")
    public MyMessage<DashboardVO> overview() {
        log.info("DashboardController.overview - 查询首页看板");
        return MyMessage.ok(dashboardService.overview());
    }
}
