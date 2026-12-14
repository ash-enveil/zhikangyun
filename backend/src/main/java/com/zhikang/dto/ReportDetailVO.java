package com.zhikang.dto;

import lombok.Data;

import java.util.List;

/**
 * 报告详情 VO（View Object，专给前端看的结构）。
 *
 * <p>为什么不直接返回实体？因为前端要"报告主表 + 员工信息 + 套餐名 + 明细列表"四合一的卡片，
 * 用实体得前端拼四次，用 VO 后端一次给全。
 */
@Data
public class ReportDetailVO {

    /** 报告主表字段 */
    private Long id;
    private String reportNo;
    private Long empId;
    private Long packageId;
    private String doctor;
    private String totalStatus;
    private Integer abnormalCount;
    private String createTime;

    /** 员工信息（拍平，前端好取值） */
    private String empName;
    private String empNo;
    private Integer age;
    private String gender;
    private String position;
    private String deptName;

    /** 套餐名 */
    private String packageName;

    /** 明细列表 */
    private List<ReportItemVO> items;

    /** AI 解读结果，null 表示还没解读过 */
    private AiInterpretResult aiSummary;
}
