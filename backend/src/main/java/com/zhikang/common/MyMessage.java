package com.zhikang.common;

import lombok.Data;

/**
 * 统一响应封装（课程里叫 MyMessage）。
 *
 * <p>四个字段的含义：
 * <ul>
 *   <li>code：HTTP 状态码语义（200/400/401/403/500）</li>
 *   <li>message：给用户看的提示文字</li>
 *   <li>success：前端统一用它判断成功与否</li>
 *   <li>tag：泛型业务数据，可以是对象、数组、分页对象或 null</li>
 * </ul>
 *
 * @param <T> 业务数据类型
 */
@Data
public class MyMessage<T> {

    private Integer code;
    private String message;
    private Boolean success;
    private T tag;

    private MyMessage(Integer code, String message, Boolean success, T tag) {
        this.code = code;
        this.message = message;
        this.success = success;
        this.tag = tag;
    }

    /** 成功且带数据 */
    public static <T> MyMessage<T> ok(T data) {
        return new MyMessage<>(200, "操作成功", true, data);
    }

    /** 成功且带自定义提示 */
    public static <T> MyMessage<T> ok(String message, T data) {
        return new MyMessage<>(200, message, true, data);
    }

    /** 成功但无数据 */
    public static <T> MyMessage<T> ok() {
        return new MyMessage<>(200, "操作成功", true, null);
    }

    /** 失败，默认 500 */
    public static <T> MyMessage<T> fail(String message) {
        return new MyMessage<>(500, message, false, null);
    }

    /** 失败，指定状态码 */
    public static <T> MyMessage<T> fail(Integer code, String message) {
        return new MyMessage<>(code, message, false, null);
    }

    /** 参数错误 400 */
    public static <T> MyMessage<T> badRequest(String message) {
        return new MyMessage<>(400, message, false, null);
    }

    /** 未登录 401 */
    public static <T> MyMessage<T> unauthorized(String message) {
        return new MyMessage<>(401, message, false, null);
    }

    /** 无权限 403 */
    public static <T> MyMessage<T> forbidden(String message) {
        return new MyMessage<>(403, message, false, null);
    }
}
