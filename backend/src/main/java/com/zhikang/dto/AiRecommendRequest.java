package com.zhikang.dto;

import lombok.Data;

/**
 * AI 套餐推荐请求。
 *
 * <p>两种用法：传 empId 让后端自己去查员工档案，或手动传年龄/性别/岗位做"如果换个岗位会怎样"的演示。
 * 后端优先用 empId，因为这样 AI 看到的是真实数据而不是前端编的。
 */
@Data
public class AiRecommendRequest {

    /** 员工 ID，传了就以数据库档案为准 */
    private Long empId;

    /** 年龄（不传 empId 时使用） */
    private Integer age;

    /** 性别（不传 empId 时使用） */
    private String gender;

    /** 岗位（不传 empId 时使用） */
    private String position;

    /** 工作性质：久坐 / 倒班 / 外勤 / 高温 / 粉尘 */
    private String workType;

    /** 额外说明，比如"最近经常头晕" */
    private String remark;
}
