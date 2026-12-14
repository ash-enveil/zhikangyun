package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 体检套餐实体。 */
@Data
@TableName("checkup_package")
public class CheckupPackage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String packageCode;

    private String packageName;

    /** 男 / 女 / 通用 */
    private String suitableGender;

    private Integer ageMin;

    private Integer ageMax;

    private BigDecimal price;

    private String description;

    /** 1 上架，0 下架 */
    private Integer status;

    private LocalDateTime createTime;
}
