package com.zhikang.annotation;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口级角色校验注解。
 *
 * <p>标注在 Controller 的方法或类上，声明该接口允许哪些角色访问。
 * 由 {@code RoleInterceptor} 统一拦截校验，不满足时返回 403。
 *
 * <p>示例：{@code @RequireRole("ADMIN")} 仅管理员；{@code @RequireRole({"ADMIN", "DOCTOR"})}
 * 管理员与医生都可以。注意角色用 {@link com.zhikang.common.Roles} 里的常量，不要手写字符串。
 */
@Documented
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
public @interface RequireRole {

    /** 允许访问的角色列表，命中任意一个即放行 */
    String[] value();
}
