package com.zhikang.dto;

import lombok.Data;

/**
 * AI 套餐推荐结果。
 *
 * <p>source 字段是整套系统的核心设计：
 * llm 表示真调用了 DeepSeek，rule 表示本地规则兜底。
 * 没网没 Key 也能演示，但界面上会如实标注来源，不骗人。
 */
@Data
public class AiRecommendResult {

    /** 推荐结论（一句话，如"建议选择中老年心脑血管套餐"） */
    private String conclusion;

    /** 推荐理由（分点，前端用列表渲染） */
    private String reason;

    /** 推荐套餐编码 */
    private String packageCode;

    /** 推荐套餐名 */
    private String packageName;

    /** 重点关注项目（文本，逗号分隔） */
    private String focusItems;

    /** 健康建议（生活中的注意事项） */
    private String advice;

    /** llm / rule */
    private String source;

    /** 实际使用的模型名 */
    private String model;

    /** 耗时毫秒 */
    private Integer costMs;
}
