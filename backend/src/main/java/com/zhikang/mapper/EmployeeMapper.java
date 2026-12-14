package com.zhikang.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhikang.entity.Employee;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * 员工 Mapper。
 *
 * <p>继承 BaseMapper 就自动拥有 insert/deleteById/updateById/selectById/selectList/selectPage，
 * 只有按部门统计这类联表查询才需要自己写注解 SQL。
 */
@Mapper
public interface EmployeeMapper extends BaseMapper<Employee> {

    /** 按部门分组统计在职人数（首页柱状图用） */
    @Select("SELECT d.dept_name AS deptName, COUNT(e.id) AS total " +
            "FROM department d LEFT JOIN employee e ON d.id = e.dept_id AND e.status = 1 " +
            "GROUP BY d.id, d.dept_name ORDER BY d.id")
    List<Map<String, Object>> countByDept();

    /** 按工作性质统计人数（首页饼图用，AI 推荐也依赖这个维度） */
    @Select("SELECT work_type AS workType, COUNT(*) AS total FROM employee " +
            "WHERE status = 1 GROUP BY work_type ORDER BY total DESC")
    List<Map<String, Object>> countByWorkType();

    /** 员工详情带部门名 */
    @Select("SELECT e.*, d.dept_name AS deptName FROM employee e " +
            "LEFT JOIN department d ON e.dept_id = d.id WHERE e.id = #{id}")
    Map<String, Object> selectDetailById(@Param("id") Long id);
}
