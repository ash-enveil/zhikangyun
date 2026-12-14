package com.zhikang.dto;

import lombok.Data;

import java.math.BigDecimal;

/** 报告单行明细 VO。 */
@Data
public class ReportItemVO {

    private Long id;
    private Long itemId;
    private String itemCode;
    private String itemName;
    private String category;
    private String unit;

    /** 数值结果（影像类为 null） */
    private BigDecimal resultValue;

    /** 文字结果（数值类为 null） */
    private String resultText;

    /** 正常 / 偏高 / 偏低 / 异常 */
    private String status;

    /** 参考区间下限 */
    private BigDecimal refMin;

    /** 参考区间上限 */
    private BigDecimal refMax;

    /** 项目说明，AI 解读时作为背景知识喂给模型 */
    private String description;
}
