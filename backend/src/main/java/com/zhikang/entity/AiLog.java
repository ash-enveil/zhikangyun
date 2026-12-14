package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** AI 调用日志实体，答辩时用来证明"AI 调用是可追溯的"。 */
@Data
@TableName("ai_log")
public class AiLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** RECOMMEND 套餐推荐 / INTERPRET 报告解读 */
    private String bizType;

    private Long bizId;

    private String model;

    /** llm / rule */
    private String source;

    private Integer promptChars;

    private Integer answerChars;

    private Integer costMs;

    private LocalDateTime createTime;
}
