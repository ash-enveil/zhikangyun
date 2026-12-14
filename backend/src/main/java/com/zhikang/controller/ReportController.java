package com.zhikang.controller;

import com.zhikang.annotation.RequireRole;
import com.zhikang.common.MyMessage;
import com.zhikang.common.PageResult;
import com.zhikang.common.Roles;
import com.zhikang.dto.ReportDetailVO;
import com.zhikang.entity.CheckupReport;
import com.zhikang.service.ReportService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/** 体检报告控制器。 */
@Slf4j
@RestController
@RequestMapping("/api/report")
public class ReportController {

    @Autowired
    private ReportService reportService;

    @GetMapping("/page")
    public MyMessage<PageResult<Map<String, Object>>> page(
            @RequestParam(defaultValue = "1") Integer current,
            @RequestParam(defaultValue = "10") Integer size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String totalStatus,
            HttpServletRequest request) {
        log.info("ReportController.page - 第 {} 页，状态 {}", current, totalStatus);
        // 员工角色只看本人报告
        Long filterEmpId = Roles.EMPLOYEE.equals(role(request)) ? currentEmpId(request) : null;
        return MyMessage.ok(PageResult.of(reportService.page(current, size, keyword, totalStatus, filterEmpId)));
    }

    /** 联表列表，带员工姓名、年龄、套餐名 */
    @GetMapping("/list")
    public MyMessage<List<Map<String, Object>>> list(HttpServletRequest request) {
        log.info("ReportController.list - 查询报告列表（联表）");
        Long operatorEmpId = Roles.EMPLOYEE.equals(role(request)) ? currentEmpId(request) : null;
        return MyMessage.ok(reportService.listWithName(operatorEmpId));
    }

    /** 报告详情（含明细与历史 AI 解读）。员工只能看本人报告。id 限定为数字，避免与 /export 等字面路径冲突 */
    @GetMapping("/{id:\\d+}")
    public MyMessage<ReportDetailVO> detail(@PathVariable Long id, HttpServletRequest request) {
        log.info("ReportController.detail - 查询报告 {}", id);
        reportService.checkViewPermission(id, role(request), currentEmpId(request));
        return MyMessage.ok(reportService.detail(id));
    }

    /** 只查异常项 */
    @GetMapping("/{id:\\d+}/abnormal")
    public MyMessage<List<Map<String, Object>>> abnormal(@PathVariable Long id, HttpServletRequest request) {
        log.info("ReportController.abnormal - 查询报告 {} 的异常项", id);
        reportService.checkViewPermission(id, role(request), currentEmpId(request));
        return MyMessage.ok(reportService.listAbnormalItems(id));
    }

    /**
     * 录入报告（管理员/医生；员工禁止）。
     *
     * <p>请求体：{empId, packageId, doctor, items:[{itemId, resultValue, resultText}]}
     * 后端会自动比对参考区间判定偏高/偏低，不需要前端算。
     */
    @PostMapping
    @RequireRole({Roles.ADMIN, Roles.DOCTOR})
    @SuppressWarnings("unchecked")
    public MyMessage<CheckupReport> create(@RequestBody Map<String, Object> body) {
        log.info("ReportController.create - 录入报告，参数 {}", body.keySet());
        Long empId = body.get("empId") == null ? null : Long.valueOf(body.get("empId").toString());
        Long packageId = body.get("packageId") == null ? null : Long.valueOf(body.get("packageId").toString());
        String doctor = body.get("doctor") == null ? null : body.get("doctor").toString();
        List<Map<String, Object>> items = (List<Map<String, Object>>) body.get("items");
        return MyMessage.ok("录入成功", reportService.createReport(empId, packageId, doctor, items));
    }

    /**
     * 导出报告 CSV（下载）。员工角色自动只导出本人报告。
     * 前端用 <a> 携带 token 直接请求，走浏览器下载。
     */
    @GetMapping("/export")
    public void export(@RequestParam(required = false) String totalStatus,
                       HttpServletRequest request,
                       HttpServletResponse response) throws IOException {
        log.info("ReportController.export - 导出报告，状态 {}", totalStatus);
        Long operatorEmpId = Roles.EMPLOYEE.equals(role(request)) ? currentEmpId(request) : null;
        String csv = reportService.exportCsv(operatorEmpId, totalStatus);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader("Content-Disposition", "attachment; filename=checkup_reports.csv");
        response.getWriter().write(csv);
    }

    /** 从 CSV 批量导入报告（管理员/医生） */
    @PostMapping("/import")
    @RequireRole({Roles.ADMIN, Roles.DOCTOR})
    public MyMessage<Map<String, Object>> importCsv(@RequestParam("file") MultipartFile file) {
        log.info("ReportController.importCsv - 导入文件 {}", file.getOriginalFilename());
        return MyMessage.ok("导入完成", reportService.importFromCsv(file));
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
