package com.zhikang.common;

/**
 * 角色常量。
 *
 * <p>把 ADMIN / DOCTOR / EMPLOYEE 三个角色统一定义在这里，
 * 避免各 Service / Controller 里到处散落魔法字符串，改起来漏改。
 */
public final class Roles {

    /** 系统管理员：保留全部权限 */
    public static final String ADMIN = "ADMIN";

    /** 医生：总检医生视角，可查报告、录入报告、维护套餐，但不能动员工与预约 */
    public static final String DOCTOR = "DOCTOR";

    /** 员工：权限最低，只能围绕本人做预约相关操作 */
    public static final String EMPLOYEE = "EMPLOYEE";

    private Roles() {
    }
}
