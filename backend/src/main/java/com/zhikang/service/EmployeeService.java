package com.zhikang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhikang.common.BizException;
import com.zhikang.entity.Employee;
import com.zhikang.mapper.EmployeeMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 员工管理服务。 */
@Slf4j
@Service
public class EmployeeService {

    @Autowired
    private EmployeeMapper employeeMapper;

    /**
     * 分页查询员工，可按姓名/工号模糊搜索、按部门过滤。
     *
     * <p>注意 MyBatis-Plus 的 Page 是 1 起始的（current 从 1 开始，不是 0）。
     */
    public IPage<Employee> page(Integer current, Integer size, String keyword, Long deptId) {
        log.info("EmployeeService.page - 第 {} 页，每页 {} 条，关键字 {}", current, size, keyword);
        LambdaQueryWrapper<Employee> wrapper = new LambdaQueryWrapper<>();
        if (keyword != null && !keyword.isBlank()) {
            // 姓名或工号任意一个匹配即可，套一层括号避免或条件把其他条件吃掉
            wrapper.and(w -> w.like(Employee::getName, keyword).or().like(Employee::getEmpNo, keyword));
        }
        if (deptId != null) {
            wrapper.eq(Employee::getDeptId, deptId);
        }
        wrapper.orderByAsc(Employee::getId);
        return employeeMapper.selectPage(new Page<>(current, size), wrapper);
    }

    /** 按 ID 查详情（带部门名） */
    public Map<String, Object> detail(Long id) {
        log.info("EmployeeService.detail - 查询员工 {}", id);
        Map<String, Object> detail = employeeMapper.selectDetailById(id);
        if (detail == null) {
            throw BizException.param("员工不存在");
        }
        return detail;
    }

    /** 新增员工 */
    public Employee add(Employee employee) {
        log.info("EmployeeService.add - 新增员工 {}", employee.getName());
        if (employee.getName() == null || employee.getName().isBlank()) {
            throw BizException.param("员工姓名不能为空");
        }
        if (employee.getEmpNo() == null || employee.getEmpNo().isBlank()) {
            throw BizException.param("工号不能为空");
        }
        // 工号唯一性校验
        Long exist = employeeMapper.selectCount(new LambdaQueryWrapper<Employee>()
                .eq(Employee::getEmpNo, employee.getEmpNo()));
        if (exist != null && exist > 0) {
            throw BizException.param("工号 " + employee.getEmpNo() + " 已存在");
        }
        if (employee.getStatus() == null) {
            employee.setStatus(1);
        }
        employee.setCreateTime(LocalDateTime.now());
        employeeMapper.insert(employee);
        log.info("EmployeeService.add - 新增成功，id={}", employee.getId());
        return employee;
    }

    /** 修改员工，只更新传了值的字段 */
    public Employee update(Employee employee) {
        log.info("EmployeeService.update - 修改员工 {}", employee.getId());
        if (employee.getId() == null) {
            throw BizException.param("缺少员工 ID");
        }
        employeeMapper.updateById(employee);
        return employeeMapper.selectById(employee.getId());
    }

    /** 删除员工（真实业务应是离职软删，这里演示用物理删） */
    public void delete(Long id) {
        log.info("EmployeeService.delete - 删除员工 {}", id);
        employeeMapper.deleteById(id);
    }

    /** 全量员工（下拉框用） */
    public List<Employee> listAll() {
        log.info("EmployeeService.listAll - 查询全部在职员工");
        return employeeMapper.selectList(new LambdaQueryWrapper<Employee>()
                .eq(Employee::getStatus, 1).orderByAsc(Employee::getId));
    }
}
