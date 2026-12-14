package com.zhikang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhikang.dto.DashboardVO;
import com.zhikang.entity.AiLog;
import com.zhikang.entity.CheckupOrder;
import com.zhikang.entity.CheckupReport;
import com.zhikang.entity.Employee;
import com.zhikang.mapper.AiLogMapper;
import com.zhikang.mapper.CheckupOrderMapper;
import com.zhikang.mapper.CheckupReportMapper;
import com.zhikang.mapper.EmployeeMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.List;

/** 首页看板服务。 */
@Slf4j
@Service
public class DashboardService {

    @Autowired
    private EmployeeMapper employeeMapper;

    @Autowired
    private CheckupOrderMapper orderMapper;

    @Autowired
    private CheckupReportMapper reportMapper;

    @Autowired
    private AiLogMapper aiLogMapper;

    /** 一次性返回首页所有卡片数据，减少前端请求次数 */
    public DashboardVO overview() {
        log.info("DashboardService.overview - 汇总首页数据");
        DashboardVO vo = new DashboardVO();

        vo.setEmpTotal(toInt(employeeMapper.selectCount(
                new LambdaQueryWrapper<Employee>().eq(Employee::getStatus, 1))));
        vo.setOrderTotal(toInt(orderMapper.selectCount(null)));
        vo.setReportTotal(toInt(reportMapper.selectCount(null)));
        vo.setAbnormalReportTotal(toInt(reportMapper.selectCount(
                new LambdaQueryWrapper<CheckupReport>().eq(CheckupReport::getTotalStatus, "异常"))));

        vo.setDeptDistribution(employeeMapper.countByDept());
        vo.setWorkTypeDistribution(employeeMapper.countByWorkType());
        vo.setTopAbnormalItems(reportMapper.countTopAbnormalItems());
        vo.setMonthlyOrders(orderMapper.countMonthly());

        // AI 调用统计：区分大模型与规则兜底，答辩时能直接讲"我们有降级策略"
        List<AiLog> logs = aiLogMapper.selectList(null);
        vo.setAiCallTotal(logs.size());
        vo.setAiLlmTotal((int) logs.stream().filter(l -> "llm".equals(l.getSource())).count());
        vo.setAiRuleTotal((int) logs.stream().filter(l -> "rule".equals(l.getSource())).count());

        log.info("DashboardService.overview - 员工 {} 人，报告 {} 份，AI 调用 {} 次",
                vo.getEmpTotal(), vo.getReportTotal(), vo.getAiCallTotal());
        return vo;
    }

    private Integer toInt(Long v) {
        return v == null ? 0 : v.intValue();
    }
}
