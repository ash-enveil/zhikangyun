package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 体检预约单实体。 */
@Data
@TableName("checkup_order")
public class CheckupOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String orderNo;

    private Long empId;

    private Long packageId;

    private LocalDate checkupDate;

    private String hospital;

    /** 待体检 / 已完成 / 已取消 */
    private String status;

    private String remark;

    private LocalDateTime createTime;
}
