package com.zhikang.controller;

import com.zhikang.annotation.RequireRole;
import com.zhikang.common.MyMessage;
import com.zhikang.common.PageResult;
import com.zhikang.common.Roles;
import com.zhikang.entity.CheckupOrder;
import com.zhikang.service.OrderService;
import jakarta.servlet.http.HttpServletRequest;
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
 * 体检预约控制器。
 *
 * <p>权限：
 * <ul>
 *   <li>管理员：可查全部、新建、修改、取消、删除任意预约单</li>
 *   <li>医生：只读（查看），禁止新建/取消/删除预约单</li>
 *   <li>员工：只能看本人预约单，只能为本人新建，只能取消/删除本人预约单</li>
 * </ul>
 */
@Slf4j
@RestController
@RequestMapping("/api/order")
public class OrderController {

    @Autowired
    private OrderService orderService;

    @GetMapping("/page")
    public MyMessage<PageResult<CheckupOrder>> page(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long empId,
            HttpServletRequest request) {
        log.info("OrderController.page - 第 {} 页，状态 {}", current, status);
        // 员工角色只能看本人预约单，强制把 empId 收敛为本人
        Long filterEmpId = empId;
        if (Roles.EMPLOYEE.equals(role(request))) {
            filterEmpId = currentEmpId(request);
        }
        return MyMessage.ok(PageResult.of(orderService.page(current, size, status, filterEmpId)));
    }

    /** 联表列表：带员工名与套餐名，前端表格直接用 */
    @GetMapping("/list")
    public MyMessage<List<Map<String, Object>>> list(HttpServletRequest request) {
        log.info("OrderController.list - 查询预约列表（联表）");
        Long operatorEmpId = Roles.EMPLOYEE.equals(role(request)) ? currentEmpId(request) : null;
        return MyMessage.ok(orderService.listWithName(operatorEmpId));
    }

    /** 新建预约（医生禁止；员工只能为本人预约） */
    @PostMapping
    @RequireRole({Roles.ADMIN, Roles.EMPLOYEE})
    public MyMessage<CheckupOrder> add(@RequestBody CheckupOrder order, HttpServletRequest request) {
        log.info("OrderController.add - 新建预约，员工 {}", order.getEmpId());
        return MyMessage.ok("预约成功", orderService.create(order, role(request), currentEmpId(request)));
    }

    /** 修改预约（医生禁止；员工只能改本人预约单） */
    @PutMapping
    @RequireRole({Roles.ADMIN, Roles.EMPLOYEE})
    public MyMessage<CheckupOrder> update(@RequestBody CheckupOrder order, HttpServletRequest request) {
        log.info("OrderController.update - 修改预约 {}", order.getId());
        return MyMessage.ok("修改成功", orderService.update(order, role(request), currentEmpId(request)));
    }

    /** 取消预约：只改状态，不物理删除（业务留痕）。医生禁止；员工只能取消本人预约单 */
    @PutMapping("/cancel/{id}")
    @RequireRole({Roles.ADMIN, Roles.EMPLOYEE})
    public MyMessage<Void> cancel(@PathVariable Long id, HttpServletRequest request) {
        log.info("OrderController.cancel - 取消预约 {}", id);
        orderService.cancel(id, role(request), currentEmpId(request));
        return MyMessage.ok("已取消", null);
    }

    /** 切换体检状态（医生/管理员），在「待体检」「已完成」之间自由切换 */
    @PutMapping("/{id}/status")
    @RequireRole({Roles.ADMIN, Roles.DOCTOR})
    public MyMessage<CheckupOrder> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        String status = body.get("status") == null ? null : body.get("status").toString();
        log.info("OrderController.updateStatus - 切换预约 {} 状态为 {}", id, status);
        return MyMessage.ok("状态已更新", orderService.updateStatus(id, status));
    }

    /** 删除预约。医生禁止；员工只能删除本人预约单 */
    @DeleteMapping("/{id}")
    @RequireRole({Roles.ADMIN, Roles.EMPLOYEE})
    public MyMessage<Void> delete(@PathVariable Long id, HttpServletRequest request) {
        log.info("OrderController.delete - 删除预约 {}", id);
        orderService.delete(id, role(request), currentEmpId(request));
        return MyMessage.ok("删除成功", null);
    }

    // ---------- 从 request 取登录上下文 ----------

    private String role(HttpServletRequest request) {
        Object r = request.getAttribute("loginRole");
        return r == null ? null : r.toString();
    }

    private Long currentEmpId(HttpServletRequest request) {
        Object e = request.getAttribute("loginEmpId");
        return e == null ? null : Long.valueOf(e.toString());
    }
}
