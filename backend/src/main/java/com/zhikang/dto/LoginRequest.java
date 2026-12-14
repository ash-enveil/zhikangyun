package com.zhikang.dto;

import lombok.Data;

/** 登录请求体（课程 10-23：登录接口用 Request Body 收账号密码）。 */
@Data
public class LoginRequest {

    private String username;

    private String password;

    /** 用户输入的验证码 */
    private String code;

    /** 获取验证码时后端下发的临时 Token */
    private String captchaToken;
}
