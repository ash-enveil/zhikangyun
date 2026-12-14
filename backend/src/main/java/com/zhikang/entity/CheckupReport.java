package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 体检报告主表实体。 */
@Data
@TableName("checkup_report")
public class CheckupReport {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String reportNo;

    private Long orderId;

    private Long empId;

    private Long packageId;

    private String doctor;

    /** 正常 / 异常 */
    private String totalStatus;

    private Integer abnormalCount;

    /** AI 解读结果（JSON 字符串），未解读时为 null */
    private String aiSummary;

    /** 解读来源：llm 大模型 / rule 本地规则 */
    private String aiSource;

    private LocalDateTime createTime;
}
