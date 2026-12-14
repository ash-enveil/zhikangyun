package com.zhikang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhikang.entity.CheckupOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** 体检预约单 Mapper。 */
@Mapper
public interface CheckupOrderMapper extends BaseMapper<CheckupOrder> {

    /** 预约列表带员工名和套餐名（联表，一次查完避免 N+1） */
    @Select("SELECT o.id, o.order_no AS orderNo, o.emp_id AS empId, o.package_id AS packageId, " +
            "o.checkup_date AS checkupDate, o.hospital, o.status, o.remark, o.create_time AS createTime, " +
            "e.name AS empName, e.emp_no AS empNo, e.age AS age, e.gender AS gender, " +
            "p.package_name AS packageName, p.price AS price " +
            "FROM checkup_order o " +
            "LEFT JOIN employee e ON o.emp_id = e.id " +
            "LEFT JOIN checkup_package p ON o.package_id = p.id " +
            "ORDER BY o.id DESC")
    List<Map<String, Object>> selectOrderList();

    /** 首页：近 6 个月预约量趋势 */
    @Select("SELECT DATE_FORMAT(checkup_date, '%Y-%m') AS month, COUNT(*) AS total " +
            "FROM checkup_order GROUP BY month ORDER BY month DESC LIMIT 6")
    List<Map<String, Object>> countMonthly();
}
