package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/** 员工表实体。 */
@Data
@TableName("employee")
public class Employee {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** 工号，唯一 */
    private String empNo;

    private String name;

    /** 男 / 女 */
    private String gender;

    private Integer age;

    private String phone;

    private Long deptId;

    private String position;

    /** 工作性质：久坐 / 倒班 / 外勤 / 高温 / 粉尘 / 日常办公 */
    private String workType;

    /** 1 在职，0 离职 */
    private Integer status;

    private LocalDateTime createTime;
}
