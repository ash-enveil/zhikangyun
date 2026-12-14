package com.zhikang.common;

import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * 全局异常处理。
 *
 * <p>作用：任何 Controller 抛出的异常都在这里被兜住，统一转成 MyMessage 格式返回，
 * 前端永远只需要处理一种 JSON 结构，不会出现"后端报错返回 HTML 页面"的情况。
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    /** 业务异常（我们自己抛的） */
    @ExceptionHandler(BizException.class)
    public MyMessage<Void> handleBiz(BizException e) {
        log.warn("GlobalExceptionHandler.handleBiz - 业务异常: {}", e.getMessage());
        return MyMessage.fail(e.getCode(), e.getMessage());
    }

    /** 参数校验失败 */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public MyMessage<Void> handleValid(MethodArgumentNotValidException e) {
        log.warn("GlobalExceptionHandler.handleValid - 参数校验失败: {}", e.getMessage());
        String msg = e.getBindingResult().getFieldError() == null
                ? "参数校验失败"
                : e.getBindingResult().getFieldError().getDefaultMessage();
        return MyMessage.badRequest(msg);
    }

    /** 其他所有未捕获异常 */
    @ExceptionHandler(Exception.class)
    public MyMessage<Void> handleOther(Exception e) {
        log.error("GlobalExceptionHandler.handleOther - 系统异常", e);
        return MyMessage.fail("系统繁忙，请稍后再试：" + e.getClass().getSimpleName());
    }
}
