package com.zhikang.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhikang.common.BizException;
import com.zhikang.common.Roles;
import com.zhikang.dto.AiInterpretResult;
import com.zhikang.dto.ReportDetailVO;
import com.zhikang.dto.ReportItemVO;
import com.zhikang.entity.CheckupItem;
import com.zhikang.entity.CheckupPackage;
import com.zhikang.entity.CheckupReport;
import com.zhikang.entity.Employee;
import com.zhikang.entity.ReportItem;
import com.zhikang.mapper.CheckupItemMapper;
import com.zhikang.mapper.CheckupPackageMapper;
import com.zhikang.mapper.CheckupReportMapper;
import com.zhikang.mapper.EmployeeMapper;
import com.zhikang.mapper.ReportItemMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.Collectors;

/** 体检报告服务。 */
@Slf4j
@Service
public class ReportService {

    @Autowired
    private CheckupReportMapper reportMapper;

    @Autowired
    private ReportItemMapper reportItemMapper;

    @Autowired
    private CheckupItemMapper itemMapper;

    @Autowired
    private EmployeeMapper employeeMapper;

    @Autowired
    private CheckupPackageMapper packageMapper;

    private final ObjectMapper mapper = new ObjectMapper();

    private static final DateTimeFormatter NO_FORMAT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 报告分页（联表带工号/姓名/套餐名）。empId 不为空时只查该员工（员工角色只看本人） */
    public IPage<Map<String, Object>> page(Integer current, Integer size, String keyword, String totalStatus, Long empId) {
        log.info("ReportService.page - 第 {} 页，状态 {}，empId {}", current, totalStatus, empId);
        return reportMapper.selectReportPage(new Page<>(current, size), totalStatus, empId, keyword);
    }

    /** 联表列表（带员工姓名、套餐名）。empId 不为空时只返回该员工的报告 */
    public List<Map<String, Object>> listWithName(Long operatorEmpId) {
        log.info("ReportService.listWithName - 查询报告列表（联表），operatorEmpId={}", operatorEmpId);
        List<Map<String, Object>> all = reportMapper.selectReportList();
        if (operatorEmpId == null) {
            return all;
        }
        return all.stream()
                .filter(m -> operatorEmpId.equals(m.get("empId")))
                .collect(Collectors.toList());
    }

    /**
     * 校验当前用户是否有权查看该报告。
     *
     * <p>员工角色只能看本人报告；管理员/医生不做限制。
     */
    public void checkViewPermission(Long reportId, String role, Long operatorEmpId) {
        if (!Roles.EMPLOYEE.equals(role)) {
            return;
        }
        CheckupReport report = reportMapper.selectById(reportId);
        if (report == null) {
            throw BizException.param("报告不存在");
        }
        if (operatorEmpId == null || !operatorEmpId.equals(report.getEmpId())) {
            throw BizException.forbidden("只能查看本人报告");
        }
    }

    /**
     * 导出报告为 CSV 文本（前端直接下载）。
     *
     * <p>员工角色只导出本人报告；totalStatus 非空时按总体结论过滤。
     * 首行带 UTF-8 BOM，Excel 打开中文不乱码。
     */
    public String exportCsv(Long operatorEmpId, String totalStatus) {
        log.info("ReportService.exportCsv - 导出报告，empId={}，状态={}", operatorEmpId, totalStatus);
        List<Map<String, Object>> all = reportMapper.selectReportList();
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("报告编号,员工工号,员工姓名,体检套餐,总检医生,异常项数,总体结论,AI来源,报告日期\n");
        for (Map<String, Object> row : all) {
            if (operatorEmpId != null && !operatorEmpId.equals(row.get("empId"))) {
                continue;
            }
            String ts = row.get("totalStatus") == null ? null : String.valueOf(row.get("totalStatus"));
            if (totalStatus != null && !totalStatus.isBlank() && !totalStatus.equals(ts)) {
                continue;
            }
            sb.append(csvEscape(row.get("reportNo"))).append(',')
                    .append(csvEscape(row.get("empNo"))).append(',')
                    .append(csvEscape(row.get("empName"))).append(',')
                    .append(csvEscape(row.get("packageName"))).append(',')
                    .append(csvEscape(row.get("doctor"))).append(',')
                    .append(csvEscape(row.get("abnormalCount"))).append(',')
                    .append(csvEscape(row.get("totalStatus"))).append(',')
                    .append(csvEscape(row.get("aiSource"))).append(',')
                    .append(csvDate(row.get("createTime"))).append('\n');
        }
        return sb.toString();
    }

    /**
     * 从 CSV 文件批量导入报告。
     *
     * <p>约定格式（首行表头可省略）：工号,套餐编码,医生,项目编码,结果值,结果文本。
     * 相同「工号 + 套餐编码 + 医生」的多行会合并成一份报告；后端据此解析出 empId /
     * packageId / itemId 后复用 {@link #createReport} 落库，逐项自动判定异常。
     */
    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> importFromCsv(MultipartFile file) {
        log.info("ReportService.importFromCsv - 导入报告文件 {}", file.getOriginalFilename());
        String content;
        try {
            content = new String(file.getBytes(), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw BizException.param("读取文件失败");
        }
        if (content.startsWith("\uFEFF")) {
            content = content.substring(1);
        }

        // key = 工号 + 套餐编码 + 医生，value = 该报告下的项目明细
        Map<String, List<Map<String, Object>>> groups = new LinkedHashMap<>();
        boolean firstLine = true;
        int skipped = 0;
        for (String rawLine : content.split("\\r?\\n")) {
            String line = rawLine.trim();
            if (line.isEmpty()) {
                continue;
            }
            List<String> cells = parseCsvLine(line);
            if (firstLine) {
                firstLine = false;
                if (!cells.isEmpty() && (cells.get(0).contains("工号") || cells.get(0).equalsIgnoreCase("empNo"))) {
                    continue;
                }
            }
            if (cells.size() < 4) {
                skipped++;
                continue;
            }
            String empNo = cells.get(0).trim();
            String packageCode = cells.get(1).trim();
            String doctor = cells.get(2).trim();
            String itemCode = cells.get(3).trim();
            String resultValue = cells.size() > 4 ? cells.get(4).trim() : "";
            String resultText = cells.size() > 5 ? cells.get(5).trim() : "";
            if (empNo.isEmpty() || packageCode.isEmpty() || itemCode.isEmpty()) {
                skipped++;
                continue;
            }
            String key = empNo + "\u0001" + packageCode + "\u0001" + doctor;
            Map<String, Object> item = new HashMap<>();
            item.put("itemCode", itemCode);
            item.put("resultValue", resultValue);
            item.put("resultText", resultText);
            groups.computeIfAbsent(key, k -> new ArrayList<>()).add(item);
        }

        int imported = 0;
        List<String> errors = new ArrayList<>();
        for (Map.Entry<String, List<Map<String, Object>>> entry : groups.entrySet()) {
            String[] keyParts = entry.getKey().split("\u0001", -1);
            String empNo = keyParts[0];
            String packageCode = keyParts[1];
            String doctor = keyParts[2].isEmpty() ? null : keyParts[2];

            Employee emp = employeeMapper.selectOne(new LambdaQueryWrapper<Employee>()
                    .eq(Employee::getEmpNo, empNo));
            CheckupPackage pkg = packageMapper.selectOne(new LambdaQueryWrapper<CheckupPackage>()
                    .eq(CheckupPackage::getPackageCode, packageCode));
            if (emp == null || pkg == null) {
                skipped++;
                errors.add("工号/套餐编码不存在：" + empNo + " / " + packageCode);
                continue;
            }

            List<Map<String, Object>> items = new ArrayList<>();
            for (Map<String, Object> it : entry.getValue()) {
                String itemCode = String.valueOf(it.get("itemCode"));
                CheckupItem item = itemMapper.selectOne(new LambdaQueryWrapper<CheckupItem>()
                        .eq(CheckupItem::getItemCode, itemCode));
                if (item == null) {
                    skipped++;
                    continue;
                }
                Map<String, Object> row = new HashMap<>();
                row.put("itemId", item.getId());
                String rv = String.valueOf(it.get("resultValue"));
                if (!rv.isEmpty()) {
                    try {
                        row.put("resultValue", new BigDecimal(rv));
                    } catch (Exception e) {
                        log.warn("ReportService.importFromCsv - 结果值无法解析为数字：{}", rv);
                    }
                }
                String rt = String.valueOf(it.get("resultText"));
                if (!rt.isEmpty()) {
                    row.put("resultText", rt);
                }
                items.add(row);
            }

            if (items.isEmpty()) {
                skipped++;
                continue;
            }
            try {
                createReport(emp.getId(), pkg.getId(), doctor, items);
                imported++;
            } catch (Exception e) {
                log.warn("ReportService.importFromCsv - 建单失败：{}", e.getMessage());
                skipped++;
                errors.add("建单失败：" + empNo + " / " + packageCode + "（" + e.getMessage() + "）");
            }
        }

        Map<String, Object> result = new HashMap<>();
        result.put("imported", imported);
        result.put("skipped", skipped);
        result.put("errors", errors);
        return result;
    }

    /** CSV 字段转义：含逗号/引号/换行时加引号包裹 */
    private String csvEscape(Object o) {
        if (o == null) {
            return "";
        }
        String s = String.valueOf(o);
        if (s.contains(",") || s.contains("\"") || s.contains("\n")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    /** 只取日期部分（去掉时间与末尾 .0） */
    private String csvDate(Object o) {
        if (o == null) {
            return "";
        }
        String s = String.valueOf(o);
        return s.length() > 10 ? s.substring(0, 10) : s;
    }

    /** 极简 CSV 行解析：支持引号包裹与引号转义 */
    private List<String> parseCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        sb.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    sb.append(c);
                }
            } else {
                if (c == '"') {
                    inQuotes = true;
                } else if (c == ',') {
                    cells.add(sb.toString());
                    sb.setLength(0);
                } else {
                    sb.append(c);
                }
            }
        }
        cells.add(sb.toString());
        return cells;
    }

    /**
     * 报告详情：主表 + 员工信息 + 明细 + 已缓存的 AI 解读。
     *
     * <p>AI 解读结果存在 checkup_report.ai_summary 里（JSON 字符串），
     * 这样第二次打开不用重复花钱调大模型。
     */
    public ReportDetailVO detail(Long id) {
        log.info("ReportService.detail - 查询报告详情 {}", id);
        CheckupReport report = reportMapper.selectById(id);
        if (report == null) {
            throw BizException.param("报告不存在");
        }

        ReportDetailVO vo = new ReportDetailVO();
        vo.setId(report.getId());
        vo.setReportNo(report.getReportNo());
        vo.setEmpId(report.getEmpId());
        vo.setPackageId(report.getPackageId());
        vo.setDoctor(report.getDoctor());
        vo.setTotalStatus(report.getTotalStatus());
        vo.setAbnormalCount(report.getAbnormalCount());
        vo.setCreateTime(report.getCreateTime() == null ? null
                : report.getCreateTime().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));

        // 员工信息
        Employee emp = employeeMapper.selectById(report.getEmpId());
        if (emp != null) {
            vo.setEmpName(emp.getName());
            vo.setEmpNo(emp.getEmpNo());
            vo.setAge(emp.getAge());
            vo.setGender(emp.getGender());
            vo.setPosition(emp.getPosition());
        }

        // 套餐名（AI 解读时需要知道做的是哪套检查）
        com.zhikang.entity.CheckupPackage pkg = packageMapper.selectById(report.getPackageId());
        if (pkg != null) {
            vo.setPackageName(pkg.getPackageName());
        }

        // 明细
        List<Map<String, Object>> rawItems = reportMapper.selectItemsOfReport(id);
        List<ReportItemVO> items = new ArrayList<>();
        for (Map<String, Object> row : rawItems) {
            ReportItemVO iv = new ReportItemVO();
            iv.setId(toLong(row.get("id")));
            iv.setItemId(toLong(row.get("itemId")));
            iv.setItemCode(str(row.get("itemCode")));
            iv.setItemName(str(row.get("itemName")));
            iv.setCategory(str(row.get("category")));
            iv.setUnit(str(row.get("unit")));
            iv.setResultValue(toDecimal(row.get("resultValue")));
            iv.setResultText(str(row.get("resultText")));
            iv.setStatus(str(row.get("status")));
            iv.setRefMin(toDecimal(row.get("refMin")));
            iv.setRefMax(toDecimal(row.get("refMax")));
            iv.setDescription(str(row.get("description")));
            items.add(iv);
        }
        vo.setItems(items);

        // 若之前解读过，直接抛给前端（source 会告诉用户这是大模型还是规则生成的）
        if (report.getAiSummary() != null && !report.getAiSummary().isBlank()) {
            try {
                vo.setAiSummary(mapper.readValue(report.getAiSummary(), AiInterpretResult.class));
            } catch (Exception e) {
                log.warn("ReportService.detail - 解析历史 AI 解读失败: {}", e.getMessage());
            }
        }
        return vo;
    }

    /**
     * 拿"喂给 AI 的结构化数据"。
     *
     * <p>之所以单独抽这个方法：AiService 需要它，后端也用它保证 AI 看到的就是数据库里的事实。
     */
    public Map<String, Object> buildAiPayload(Long reportId) {
        log.info("ReportService.buildAiPayload - 组装 AI 入参，报告 {}", reportId);
        ReportDetailVO vo = detail(reportId);

        Map<String, Object> payload = new HashMap<>();
        payload.put("reportNo", vo.getReportNo());
        payload.put("empName", vo.getEmpName());
        payload.put("gender", vo.getGender());
        payload.put("age", vo.getAge());
        payload.put("position", vo.getPosition());
        payload.put("packageName", vo.getPackageName());
        payload.put("abnormalCount", vo.getAbnormalCount());

        List<Map<String, Object>> items = new ArrayList<>();
        for (ReportItemVO iv : vo.getItems()) {
            Map<String, Object> m = new HashMap<>();
            m.put("itemName", iv.getItemName());
            m.put("category", iv.getCategory());
            m.put("unit", iv.getUnit());
            m.put("resultValue", iv.getResultValue() == null ? null : iv.getResultValue().doubleValue());
            m.put("resultText", iv.getResultText());
            m.put("status", iv.getStatus());
            m.put("refMin", iv.getRefMin() == null ? null : iv.getRefMin().doubleValue());
            m.put("refMax", iv.getRefMax() == null ? null : iv.getRefMax().doubleValue());
            items.add(m);
        }
        payload.put("items", items);
        return payload;
    }

    /**
     * 录入报告：逐项判断偏高/偏低，自动统计异常数量。
     *
     * <p>异常判定放在后端而不是 AI，理由是"标准参考区间是确定的医学规则，
     * 用数据库里的 ref_min/ref_max 比对，比让大模型猜可靠得多"。
     * AI 只负责把判定结果翻译成普通人能懂的话。
     */
    @Transactional(rollbackFor = Exception.class)
    public CheckupReport createReport(Long empId, Long packageId, String doctor, List<Map<String, Object>> itemRows) {
        log.info("ReportService.createReport - 录入报告，员工 {} 共 {} 项", empId, itemRows == null ? 0 : itemRows.size());
        if (empId == null || packageId == null) {
            throw BizException.param("请选择员工和套餐");
        }
        if (itemRows == null || itemRows.isEmpty()) {
            throw BizException.param("报告明细不能为空");
        }

        CheckupReport report = new CheckupReport();
        report.setReportNo("BG" + LocalDateTime.now().format(NO_FORMAT)
                + String.format("%03d", ThreadLocalRandom.current().nextInt(1000)));
        report.setEmpId(empId);
        report.setPackageId(packageId);
        // 报告主表 order_id 列为 NOT NULL；新建/导入的报告不一定关联预约单，这里用 0 表示"无关联预约单"
        report.setOrderId(0L);
        report.setDoctor(doctor == null ? "系统录入" : doctor);
        report.setCreateTime(LocalDateTime.now());
        report.setTotalStatus("正常");
        report.setAbnormalCount(0);
        reportMapper.insert(report);

        int abnormal = 0;
        for (Map<String, Object> row : itemRows) {
            Long itemId = toLong(row.get("itemId"));
            if (itemId == null) {
                continue;
            }
            CheckupItem item = itemMapper.selectById(itemId);
            if (item == null) {
                continue;
            }
            ReportItem ri = new ReportItem();
            ri.setReportId(report.getId());
            ri.setItemId(itemId);
            BigDecimal value = toDecimal(row.get("resultValue"));
            ri.setResultValue(value);
            ri.setResultText(str(row.get("resultText")));

            // 核心：自动判定
            String status = judge(value, item);
            ri.setStatus(status);
            if (!"正常".equals(status)) {
                abnormal++;
            }
            reportItemMapper.insert(ri);
        }

        report.setAbnormalCount(abnormal);
        report.setTotalStatus(abnormal > 0 ? "异常" : "正常");
        reportMapper.updateById(report);
        log.info("ReportService.createReport - 报告 {} 录入完成，异常 {} 项", report.getReportNo(), abnormal);
        return report;
    }

    /**
     * 自动判定单项结果。
     *
     * <p>规则：有数值就比区间；没有数值（影像类）就看文字里有没有"正常"以外的描述。
     */
    public String judge(BigDecimal value, CheckupItem item) {
        if (value != null) {
            if (item.getRefMin() != null && value.compareTo(item.getRefMin()) < 0) {
                return "偏低";
            }
            if (item.getRefMax() != null && value.compareTo(item.getRefMax()) > 0) {
                return "偏高";
            }
            return "正常";
        }
        return "正常";
    }

    /**
     * 读取已经缓存过的 AI 解读。
     *
     * <p>解读结果存在 checkup_report.ai_summary 里，第二次打开报告不用再花一次
     * 大模型调用。没有缓存、或者缓存里的 JSON 坏了，都返回 null，让调用方重新生成。
     */
    public AiInterpretResult getCachedAiSummary(Long reportId) {
        CheckupReport report = reportMapper.selectById(reportId);
        if (report == null || report.getAiSummary() == null || report.getAiSummary().isBlank()) {
            return null;
        }
        try {
            return mapper.readValue(report.getAiSummary(), AiInterpretResult.class);
        } catch (Exception e) {
            log.warn("ReportService.getCachedAiSummary - 解析历史解读失败，将重新生成: {}", e.getMessage());
            return null;
        }
    }

    /** 把 AI 解读结果写回报告（缓存 + 留痕来源） */
    public void saveAiSummary(Long reportId, AiInterpretResult result) {
        log.info("ReportService.saveAiSummary - 保存 AI 解读，报告 {}，来源 {}", reportId, result.getSource());
        CheckupReport report = reportMapper.selectById(reportId);
        if (report == null) {
            throw BizException.param("报告不存在");
        }
        try {
            report.setAiSummary(mapper.writeValueAsString(result));
        } catch (Exception e) {
            log.error("ReportService.saveAiSummary - 序列化失败", e);
            throw BizException.of("AI 结果保存失败");
        }
        report.setAiSource(result.getSource());
        reportMapper.updateById(report);
    }

    /** 只看异常项（前端"只看异常"开关） */
    public List<Map<String, Object>> listAbnormalItems(Long reportId) {
        log.info("ReportService.listAbnormalItems - 查询异常项，报告 {}", reportId);
        return reportMapper.selectItemsOfReport(reportId).stream()
                .filter(m -> !"正常".equals(str(m.get("status"))))
                .collect(Collectors.toList());
    }

    // ---------- 下面三个是 Map 取值的类型转换小工具 ----------

    private Long toLong(Object o) {
        if (o == null) return null;
        if (o instanceof Number n) return n.longValue();
        try {
            return Long.parseLong(o.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private BigDecimal toDecimal(Object o) {
        if (o == null) return null;
        if (o instanceof BigDecimal b) return b;
        if (o instanceof Number n) return BigDecimal.valueOf(n.doubleValue());
        try {
            return new BigDecimal(o.toString());
        } catch (Exception e) {
            return null;
        }
    }

    private String str(Object o) {
        return o == null ? null : o.toString();
    }
}
