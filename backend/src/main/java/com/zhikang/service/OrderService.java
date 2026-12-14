package com.zhikang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhikang.common.BizException;
import com.zhikang.common.Roles;
import com.zhikang.entity.CheckupOrder;
import com.zhikang.entity.Employee;
import com.zhikang.mapper.CheckupOrderMapper;
import com.zhikang.mapper.EmployeeMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/** 体检预约服务。 */
@Slf4j
@Service
public class OrderService {

    @Autowired
    private CheckupOrderMapper orderMapper;

    @Autowired
    private EmployeeMapper employeeMapper;

    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 预约分页（多条件：状态、关键字） */
    public IPage<CheckupOrder> page(Integer current, Integer size, String status, Long empId) {
        log.info("OrderService.page - 第 {} 页，状态 {}，员工 {}", current, status, empId);
        LambdaQueryWrapper<CheckupOrder> wrapper = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank() && !"全部".equals(status)) {
            wrapper.eq(CheckupOrder::getStatus, status);
        }
        if (empId != null) {
            wrapper.eq(CheckupOrder::getEmpId, empId);
        }
        wrapper.orderByDesc(CheckupOrder::getId);
        return orderMapper.selectPage(new Page<>(current, size), wrapper);
    }

    /** 联表列表（带员工名、套餐名），员工角色只看本人 */
    public List<Map<String, Object>> listWithName(Long operatorEmpId) {
        log.info("OrderService.listWithName - 查询预约列表（联表），operatorEmpId={}", operatorEmpId);
        List<Map<String, Object>> all = orderMapper.selectOrderList();
        if (operatorEmpId == null) {
            return all;
        }
        return all.stream()
                .filter(m -> operatorEmpId.equals(m.get("empId")))
                .collect(Collectors.toList());
    }

    /**
     * 新建预约。
     *
     * <p>订单号规则：ZK + 时间戳 + 3 位随机数，保证不重复又能看出下单时间。
     *
     * <p>员工角色只能为本人预约（empId 必须等于自己的 empId）。
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckupOrder create(CheckupOrder order, String role, Long operatorEmpId) {
        log.info("OrderService.create - 创建预约，员工 {} 套餐 {}，角色 {}", order.getEmpId(), order.getPackageId(), role);
        if (Roles.EMPLOYEE.equals(role)) {
            if (operatorEmpId == null || !operatorEmpId.equals(order.getEmpId())) {
                throw BizException.forbidden("员工只能为本人预约体检");
            }
        }
        if (order.getEmpId() == null || order.getPackageId() == null) {
            throw BizException.param("请选择员工和体检套餐");
        }
        Employee emp = employeeMapper.selectById(order.getEmpId());
        if (emp == null) {
            throw BizException.param("员工不存在");
        }
        if (order.getCheckupDate() == null) {
            // 默认约到明天
            order.setCheckupDate(LocalDate.now().plusDays(1));
        }
        if (order.getCheckupDate().isBefore(LocalDate.now())) {
            throw BizException.param("体检日期不能早于今天");
        }
        order.setOrderNo("ZK" + LocalDateTime.now().format(NO_FORMAT)
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000)));
        order.setStatus("待体检");
        if (order.getHospital() == null || order.getHospital().isBlank()) {
            order.setHospital("智康云体检中心");
        }
        order.setCreateTime(LocalDateTime.now());
        orderMapper.insert(order);
        log.info("OrderService.create - 建单成功 {}", order.getOrderNo());
        return order;
    }

    /** 修改预约（改期、改状态）。员工只能改本人预约单 */
    public CheckupOrder update(CheckupOrder order, String role, Long operatorEmpId) {
        log.info("OrderService.update - 修改预约 {}", order.getId());
        if (order.getId() == null) {
            throw BizException.param("缺少预约单 ID");
        }
        if (Roles.EMPLOYEE.equals(role)) {
            CheckupOrder exist = orderMapper.selectById(order.getId());
            if (exist == null || !operatorEmpId.equals(exist.getEmpId())) {
                throw BizException.forbidden("只能修改本人预约单");
            }
        }
        orderMapper.updateById(order);
        return orderMapper.selectById(order.getId());
    }

    /** 取消预约（软改状态，不物理删，业务上要留痕）。员工只能取消本人预约单 */
    public void cancel(Long id, String role, Long operatorEmpId) {
        log.info("OrderService.cancel - 取消预约 {}", id);
        CheckupOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw BizException.param("预约单不存在");
        }
        if (Roles.EMPLOYEE.equals(role) && (operatorEmpId == null || !operatorEmpId.equals(order.getEmpId()))) {
            throw BizException.forbidden("只能取消本人预约单");
        }
        if ("已完成".equals(order.getStatus())) {
            throw BizException.param("已完成的预约不能取消");
        }
        order.setStatus("已取消");
        orderMapper.updateById(order);
    }

    /** 删除预约。员工只能删除本人预约单 */
    public void delete(Long id, String role, Long operatorEmpId) {
        log.info("OrderService.delete - 删除预约 {}", id);
        CheckupOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw BizException.param("预约单不存在");
        }
        if (Roles.EMPLOYEE.equals(role) && (operatorEmpId == null || !operatorEmpId.equals(order.getEmpId()))) {
            throw BizException.forbidden("只能删除本人预约单");
        }
        orderMapper.deleteById(id);
    }

    /**
     * 切换预约的体检状态（医生/管理员）。
     *
     * <p>只允许在「待体检」「已完成」之间自由切换，用于标记体检是否做完。
     */
    public CheckupOrder updateStatus(Long id, String status) {
        log.info("OrderService.updateStatus - 切换预约 {} 状态为 {}", id, status);
        CheckupOrder order = orderMapper.selectById(id);
        if (order == null) {
            throw BizException.param("预约单不存在");
        }
        if (status == null || status.isBlank()) {
            throw BizException.param("状态不能为空");
        }
        if (!"待体检".equals(status) && !"已完成".equals(status)) {
            throw BizException.param("仅支持在「待体检」「已完成」之间切换");
        }
        order.setStatus(status);
        orderMapper.updateById(order);
        return order;
    }
}
