package com.zhikang.dto;

import lombok.Data;

import java.util.List;
import java.util.Map;

/** 首页看板数据。 */
@Data
public class DashboardVO {

    /** 员工总数 */
    private Integer empTotal;

    /** 体检单总数 */
    private Integer orderTotal;

    /** 报告总数 */
    private Integer reportTotal;

    /** 异常报告数 */
    private Integer abnormalReportTotal;

    /** 按部门人数 */
    private List<Map<String, Object>> deptDistribution;

    /** 按工作性质人数 */
    private List<Map<String, Object>> workTypeDistribution;

    /** 异常项 TOP5 */
    private List<Map<String, Object>> topAbnormalItems;

    /** 近 6 个月预约趋势 */
    private List<Map<String, Object>> monthlyOrders;

    /** AI 累计调用次数 */
    private Integer aiCallTotal;

    /** 其中大模型调用次数 */
    private Integer aiLlmTotal;

    /** 其中规则兜底次数 */
    private Integer aiRuleTotal;
}
