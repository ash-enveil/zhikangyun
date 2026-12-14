package com.zhikang.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** 系统用户实体。 */
@Data
@NoArgsConstructor
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    /** BCrypt 密文，绝对不返回给前端 */
    @JsonIgnore
    private String password;

    private String realName;

    /** ADMIN / DOCTOR / EMPLOYEE */
    private String role;

    private Long empId;

    private LocalDateTime createTime;
}
