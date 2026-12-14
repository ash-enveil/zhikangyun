package com.zhikang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhikang.entity.CheckupReport;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/** 体检报告 Mapper。 */
@Mapper
public interface CheckupReportMapper extends BaseMapper<CheckupReport> {

    /** 报告列表带员工与套餐信息 */
    @Select("SELECT r.id, r.report_no AS reportNo, r.order_id AS orderId, r.emp_id AS empId, " +
            "r.package_id AS packageId, r.doctor, r.total_status AS totalStatus, " +
            "r.abnormal_count AS abnormalCount, r.ai_source AS aiSource, " +
            "r.create_time AS createTime, e.name AS empName, e.emp_no AS empNo, " +
            "e.age AS age, e.gender AS gender, e.position AS position, " +
            "p.package_name AS packageName " +
            "FROM checkup_report r " +
            "LEFT JOIN employee e ON r.emp_id = e.id " +
            "LEFT JOIN checkup_package p ON r.package_id = p.id " +
            "ORDER BY r.id DESC")
    List<Map<String, Object>> selectReportList();

    /**
     * 报告分页（联表带员工工号/姓名、套餐名），供列表页直接展示。
     *
     * <p>用 {@code <script>} 注解写动态 SQL：分页插件会根据第一个 Page 参数自动追加 LIMIT，
     * 返回值是 Map，键为下方 SQL 里显式别名的驼峰字段。
     */
    @Select("<script>" +
            "SELECT r.id, r.report_no AS reportNo, r.order_id AS orderId, r.emp_id AS empId, " +
            "r.package_id AS packageId, r.doctor, r.total_status AS totalStatus, " +
            "r.abnormal_count AS abnormalCount, r.ai_source AS aiSource, " +
            "DATE_FORMAT(r.create_time, '%Y-%m-%d %H:%i:%s') AS createTime, " +
            "e.name AS empName, e.emp_no AS empNo, " +
            "p.package_name AS packageName " +
            "FROM checkup_report r " +
            "LEFT JOIN employee e ON r.emp_id = e.id " +
            "LEFT JOIN checkup_package p ON r.package_id = p.id " +
            "<where>" +
            "<if test='totalStatus != null and totalStatus != \"\"'>AND r.total_status = #{totalStatus}</if>" +
            "<if test='empId != null'>AND r.emp_id = #{empId}</if>" +
            "<if test='keyword != null and keyword != \"\"'>" +
            "AND (e.name LIKE CONCAT('%', #{keyword}, '%') OR e.emp_no LIKE CONCAT('%', #{keyword}, '%') OR r.report_no LIKE CONCAT('%', #{keyword}, '%'))" +
            "</if>" +
            "</where>" +
            " ORDER BY r.id DESC" +
            "</script>")
    IPage<Map<String, Object>> selectReportPage(Page<?> page,
                                                @Param("totalStatus") String totalStatus,
                                                @Param("empId") Long empId,
                                                @Param("keyword") String keyword);

    /** 报告明细：报告 + 项目字典联查，带上参考区间供前端标红 */
    @Select("SELECT ri.id, ri.report_id AS reportId, ri.item_id AS itemId, " +
            "ri.result_value AS resultValue, ri.result_text AS resultText, ri.status, " +
            "i.item_code AS itemCode, i.item_name AS itemName, i.category, i.unit, " +
            "i.ref_min AS refMin, i.ref_max AS refMax, i.description " +
            "FROM report_item ri JOIN checkup_item i ON ri.item_id = i.id " +
            "WHERE ri.report_id = #{reportId} ORDER BY i.id")
    List<Map<String, Object>> selectItemsOfReport(@Param("reportId") Long reportId);

    /** 首页：异常项 TOP5（按项目名统计出现次数） */
    @Select("SELECT i.item_name AS itemName, COUNT(*) AS total FROM report_item ri " +
            "JOIN checkup_item i ON ri.item_id = i.id " +
            "WHERE ri.status <> '正常' GROUP BY i.item_name ORDER BY total DESC LIMIT 5")
    List<Map<String, Object>> countTopAbnormalItems();

    /** 统计某员工历史报告数 */
    @Select("SELECT COUNT(*) FROM checkup_report WHERE emp_id = #{empId}")
    Integer countByEmpId(@Param("empId") Long empId);
}
