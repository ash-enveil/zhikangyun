package com.zhikang.dto;

import lombok.Data;

import java.util.List;

/**
 * AI 报告解读结果。
 *
 * <p>白话解读不是简单翻译，而是按维度拆：总体结论、每项异常怎么理解、生活建议、就医提示。
 * 结构化的原因：前端要做"分块卡片"展示，纯字符串没法排版。
 */
@Data
public class AiInterpretResult {

    /** 总体结论（一段话，给员工看的大白话） */
    private String summary;

    /** 逐项解读 */
    private List<ItemExplain> details;

    /** 生活方式建议 */
    private List<String> suggestions;

    /** 是否需要就医 / 多久复查 */
    private String medicalTip;

    /** llm / rule */
    private String source;

    private String model;

    private Integer costMs;

    /** 单项解读 */
    @Data
    public static class ItemExplain {
        private String itemName;
        /** 偏高 / 偏低 / 异常 */
        private String status;
        /** 这个指标是干什么的（大白话） */
        private String what;
        /** 你这次的结果说明什么 */
        private String meaning;
        /** 该怎么办 */
        private String action;
    }
}
