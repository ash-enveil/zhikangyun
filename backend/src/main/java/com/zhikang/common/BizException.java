package com.zhikang.common;

import lombok.Getter;

/**
 * 业务异常。
 *
 * <p>在 Service 层遇到"用户不存在""验证码错误"这类可预期的问题时抛出它，
 * 由 {@link GlobalExceptionHandler} 统一转成 MyMessage。
 */
@Getter
public class BizException extends RuntimeException {

    private final Integer code;

    public BizException(String message) {
        super(message);
        this.code = 500;
    }

    public BizException(Integer code, String message) {
        super(message);
        this.code = code;
    }

    public static BizException of(String message) {
        return new BizException(message);
    }

    public static BizException param(String message) {
        return new BizException(400, message);
    }

    public static BizException auth(String message) {
        return new BizException(401, message);
    }

    /** 无权限（403），用于角色/数据权限拦截 */
    public static BizException forbidden(String message) {
        return new BizException(403, message);
    }
}
