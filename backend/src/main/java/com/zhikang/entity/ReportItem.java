package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/** 报告明细实体。 */
@Data
@TableName("report_item")
public class ReportItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long reportId;

    private Long itemId;

    /** 数值型结果，影像类为 null */
    private BigDecimal resultValue;

    /** 文字型结论，如"轻度脂肪肝" */
    private String resultText;

    /** 正常 / 偏高 / 偏低 / 异常 */
    private String status;
}
