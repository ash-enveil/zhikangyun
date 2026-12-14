-- ============================================================
-- 智康云 · 企业员工健康管理与体检服务平台
-- 01_schema.sql  建库建表脚本
-- 执行方式：mysql -uroot -p < 01_schema.sql
-- ============================================================

DROP DATABASE IF EXISTS zhikang_cloud;
CREATE DATABASE zhikang_cloud DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE zhikang_cloud;

-- ------------------------------------------------------------
-- 1. 部门表
-- ------------------------------------------------------------
CREATE TABLE department (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    dept_name   VARCHAR(50)  NOT NULL                    COMMENT '部门名称',
    manager     VARCHAR(30)                              COMMENT '部门负责人',
    create_time DATETIME     DEFAULT CURRENT_TIMESTAMP   COMMENT '创建时间'
) ENGINE = InnoDB COMMENT '部门表';

-- ------------------------------------------------------------
-- 2. 员工表
-- ------------------------------------------------------------
CREATE TABLE employee (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    emp_no      VARCHAR(20)  NOT NULL UNIQUE             COMMENT '工号',
    name        VARCHAR(30)  NOT NULL                    COMMENT '姓名',
    gender      CHAR(1)      NOT NULL DEFAULT '男'        COMMENT '性别：男/女',
    age         INT          NOT NULL                    COMMENT '年龄',
    phone       VARCHAR(20)                              COMMENT '手机号',
    dept_id     BIGINT                                   COMMENT '所属部门',
    position    VARCHAR(50)                              COMMENT '岗位名称',
    work_type   VARCHAR(20)                              COMMENT '工作性质：久坐/倒班/外勤/高温/粉尘/日常办公',
    status      TINYINT      DEFAULT 1                   COMMENT '状态：1在职 0离职',
    create_time DATETIME     DEFAULT CURRENT_TIMESTAMP   COMMENT '创建时间',
    KEY idx_dept (dept_id),
    KEY idx_name (name)
) ENGINE = InnoDB COMMENT '员工表';

-- ------------------------------------------------------------
-- 3. 体检项目字典表
--    参考区间 ref_min / ref_max 用于自动判定 偏高 / 偏低 / 正常
-- ------------------------------------------------------------
CREATE TABLE checkup_item (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    item_code   VARCHAR(30)  NOT NULL UNIQUE             COMMENT '项目编码',
    item_name   VARCHAR(50)  NOT NULL                    COMMENT '项目名称',
    category    VARCHAR(30)  NOT NULL                    COMMENT '所属科室：一般检查/血常规/生化/尿常规/影像/心电',
    unit        VARCHAR(20)                              COMMENT '单位',
    ref_min     DECIMAL(10,2)                            COMMENT '参考下限',
    ref_max     DECIMAL(10,2)                            COMMENT '参考上限',
    description VARCHAR(200)                             COMMENT '项目说明',
    KEY idx_category (category)
) ENGINE = InnoDB COMMENT '体检项目字典表';

-- ------------------------------------------------------------
-- 4. 体检套餐表
-- ------------------------------------------------------------
CREATE TABLE checkup_package (
    id              BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    package_code    VARCHAR(30)  NOT NULL UNIQUE            COMMENT '套餐编码',
    package_name    VARCHAR(50)  NOT NULL                   COMMENT '套餐名称',
    suitable_gender VARCHAR(4)   DEFAULT '通用'              COMMENT '适用性别：男/女/通用',
    age_min         INT          DEFAULT 18                 COMMENT '适用最小年龄',
    age_max         INT          DEFAULT 80                 COMMENT '适用最大年龄',
    price           DECIMAL(10,2) DEFAULT 0                 COMMENT '套餐价格（元）',
    description     VARCHAR(300)                            COMMENT '套餐说明',
    status          TINYINT      DEFAULT 1                  COMMENT '状态：1上架 0下架',
    create_time     DATETIME     DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间'
) ENGINE = InnoDB COMMENT '体检套餐表';

-- ------------------------------------------------------------
-- 5. 套餐-项目 关联表
-- ------------------------------------------------------------
CREATE TABLE package_item (
    id          BIGINT PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    package_id  BIGINT NOT NULL                   COMMENT '套餐ID',
    item_id     BIGINT NOT NULL                   COMMENT '项目ID',
    UNIQUE KEY uk_pkg_item (package_id, item_id)
) ENGINE = InnoDB COMMENT '套餐项目关联表';

-- ------------------------------------------------------------
-- 6. 体检预约单
-- ------------------------------------------------------------
CREATE TABLE checkup_order (
    id           BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    order_no     VARCHAR(40)  NOT NULL UNIQUE            COMMENT '预约单号',
    emp_id       BIGINT       NOT NULL                   COMMENT '员工ID',
    package_id   BIGINT       NOT NULL                   COMMENT '套餐ID',
    checkup_date DATE                                    COMMENT '体检日期',
    hospital     VARCHAR(100) DEFAULT '智康云体检中心'      COMMENT '体检机构',
    status       VARCHAR(10)  DEFAULT '待体检'             COMMENT '状态：待体检/已完成/已取消',
    remark       VARCHAR(200)                            COMMENT '备注',
    create_time  DATETIME     DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
    KEY idx_emp (emp_id)
) ENGINE = InnoDB COMMENT '体检预约单';

-- ------------------------------------------------------------
-- 7. 体检报告主表
-- ------------------------------------------------------------
CREATE TABLE checkup_report (
    id             BIGINT      PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    report_no      VARCHAR(40) NOT NULL UNIQUE            COMMENT '报告编号',
    order_id       BIGINT      NOT NULL                   COMMENT '关联预约单',
    emp_id         BIGINT      NOT NULL                   COMMENT '员工ID',
    package_id     BIGINT      NOT NULL                   COMMENT '套餐ID',
    doctor         VARCHAR(30) DEFAULT '王医生'            COMMENT '总检医生',
    total_status   VARCHAR(10) DEFAULT '正常'              COMMENT '总体结论：正常/异常',
    abnormal_count INT         DEFAULT 0                  COMMENT '异常项数量',
    ai_summary     LONGTEXT                               COMMENT 'AI 白话解读结果（JSON 字符串）',
    ai_source      VARCHAR(20)                            COMMENT '解读来源：llm/rule',
    create_time    DATETIME    DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
    KEY idx_emp (emp_id)
) ENGINE = InnoDB COMMENT '体检报告主表';

-- ------------------------------------------------------------
-- 8. 报告明细表
-- ------------------------------------------------------------
CREATE TABLE report_item (
    id           BIGINT        PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    report_id    BIGINT        NOT NULL                   COMMENT '报告ID',
    item_id      BIGINT        NOT NULL                   COMMENT '项目ID',
    result_value DECIMAL(10,2)                            COMMENT '数值型检验结果',
    result_text  VARCHAR(50)                              COMMENT '文字型结论（影像类项目用）',
    status       VARCHAR(10)   DEFAULT '正常'              COMMENT '判定：正常/偏高/偏低/异常',
    KEY idx_report (report_id)
) ENGINE = InnoDB COMMENT '报告明细表';

-- ------------------------------------------------------------
-- 9. 系统用户表（登录用）
-- ------------------------------------------------------------
CREATE TABLE sys_user (
    id          BIGINT       PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    username    VARCHAR(30)  NOT NULL UNIQUE            COMMENT '登录账号',
    password    VARCHAR(100) NOT NULL                   COMMENT '密码（BCrypt 加密）',
    real_name   VARCHAR(30)                             COMMENT '真实姓名',
    role        VARCHAR(20)  DEFAULT 'EMPLOYEE'         COMMENT '角色：ADMIN/DOCTOR/EMPLOYEE',
    emp_id      BIGINT                                  COMMENT '关联员工ID',
    create_time DATETIME     DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间'
) ENGINE = InnoDB COMMENT '系统用户表';

-- ------------------------------------------------------------
-- 10. AI 调用日志表（评审演示"AI 可追溯"用）
-- ------------------------------------------------------------
CREATE TABLE ai_log (
    id           BIGINT      PRIMARY KEY AUTO_INCREMENT COMMENT '主键',
    biz_type     VARCHAR(20) NOT NULL                   COMMENT '业务类型：RECOMMEND/INTERPRET',
    biz_id       BIGINT                                 COMMENT '业务ID（报告ID等）',
    model        VARCHAR(40)                            COMMENT '模型名称',
    source       VARCHAR(20)                            COMMENT '来源：llm 大模型 / rule 本地规则',
    prompt_chars INT                                    COMMENT '提示词字数',
    answer_chars INT                                    COMMENT '回答字数',
    cost_ms      INT                                    COMMENT '耗时毫秒',
    create_time  DATETIME    DEFAULT CURRENT_TIMESTAMP  COMMENT '创建时间',
    KEY idx_type (biz_type)
) ENGINE = InnoDB COMMENT 'AI 调用日志表';
