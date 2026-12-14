package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;

/** 体检项目字典实体。 */
@Data
@TableName("checkup_item")
public class CheckupItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String itemCode;

    private String itemName;

    /** 一般检查 / 血常规 / 生化 / 尿常规 / 影像 / 心电 / 肿瘤标志物 */
    private String category;

    private String unit;

    /** 参考下限，影像类为 null */
    private BigDecimal refMin;

    /** 参考上限，影像类为 null */
    private BigDecimal refMax;

    private String description;
}
