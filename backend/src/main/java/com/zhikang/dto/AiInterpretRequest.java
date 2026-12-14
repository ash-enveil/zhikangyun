package com.zhikang.dto;

import lombok.Data;

/**
 * AI 报告解读请求。
 *
 * <p>只要一个 reportId，其余数据（报告明细、参考区间、员工年龄性别）由后端查库补全，
 * 这样 AI 拿到的是"事实"，不会因为前端传错参数给出离谱建议。
 */
@Data
public class AiInterpretRequest {

    private Long reportId;

    /** true 表示不走缓存、强制重新生成 */
    private Boolean forceRefresh;
}
