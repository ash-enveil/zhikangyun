package com.zhikang.controller;

import com.zhikang.annotation.RequireRole;
import com.zhikang.common.MyMessage;
import com.zhikang.common.PageResult;
import com.zhikang.common.Roles;
import com.zhikang.entity.Employee;
import com.zhikang.service.EmployeeService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 员工管理控制器。
 *
 * <p>RESTful 风格（课程 10-22）：同一路径不同方法表达不同语义，
 * GET 查、POST 增、PUT 改、DELETE 删。
 *
 * <p>权限：查看仅管理员/医生（员工不开放"员工管理"页）；增删改仅管理员。
 */
@Slf4j
@RestController
@RequestMapping("/api/employee")
public class EmployeeController {

    @Autowired
    private EmployeeService employeeService;

    /** 分页列表（员工管理页数据，员工角色不可见） */
    @GetMapping("/page")
    @RequireRole({Roles.ADMIN, Roles.DOCTOR})
    public MyMessage<PageResult<Employee>> page(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long deptId) {
        log.info("EmployeeController.page - 第 {} 页，关键字 {}", current, keyword);
        return MyMessage.ok(PageResult.of(employeeService.page(current, size, keyword, deptId)));
    }

    /** 全部员工（下拉框，预约/推荐选择员工时用，所有角色可用） */
    @GetMapping("/list")
    public MyMessage<List<Employee>> list() {
        log.info("EmployeeController.list - 查询全部员工");
        return MyMessage.ok(employeeService.listAll());
    }

    /** 详情 */
    @GetMapping("/{id}")
    public MyMessage<Map<String, Object>> detail(@PathVariable Long id) {
        log.info("EmployeeController.detail - 查询员工 {}", id);
        return MyMessage.ok(employeeService.detail(id));
    }

    /** 新增（仅管理员） */
    @PostMapping
    @RequireRole(Roles.ADMIN)
    public MyMessage<Employee> add(@RequestBody Employee employee) {
        log.info("EmployeeController.add - 新增员工 {}", employee.getName());
        return MyMessage.ok("新增成功", employeeService.add(employee));
    }

    /** 修改（仅管理员） */
    @PutMapping
    @RequireRole(Roles.ADMIN)
    public MyMessage<Employee> update(@RequestBody Employee employee) {
        log.info("EmployeeController.update - 修改员工 {}", employee.getId());
        return MyMessage.ok("修改成功", employeeService.update(employee));
    }

    /** 删除（仅管理员） */
    @DeleteMapping("/{id}")
    @RequireRole(Roles.ADMIN)
    public MyMessage<Void> delete(@PathVariable Long id) {
        log.info("EmployeeController.delete - 删除员工 {}", id);
        employeeService.delete(id);
        return MyMessage.ok("删除成功", null);
    }
}
