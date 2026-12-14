package com.zhikang.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.zhikang.dto.AiInterpretResult;
import com.zhikang.dto.AiRecommendRequest;
import com.zhikang.dto.AiRecommendResult;
import com.zhikang.entity.AiLog;
import com.zhikang.entity.CheckupPackage;
import com.zhikang.entity.Employee;
import com.zhikang.mapper.AiLogMapper;
import com.zhikang.mapper.EmployeeMapper;
import com.zhikang.util.AiClient;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AI 服务：套餐推荐 + 报告白话解读。
 *
 * <p>这是系统的核心亮点，设计上有一条铁律：
 * <b>AI 挂了不能把系统拖垮</b>。所以每个能力都是"两条腿走路"：
 * <ol>
 *   <li>优路：调 Python AI 微服务 → DeepSeek 大模型</li>
 *   <li>兜路：本地规则引擎生成同样结构的解读</li>
 * </ol>
 * 返回结果里的 source 字段如实标注 llm / rule，
 * 这样"没网没 Key 也能演示"，但界面上绝不假装是大模型生成的。
 */
@Slf4j
@Service
public class AiService {

    @Autowired
    private AiClient aiClient;

    @Autowired
    private EmployeeMapper employeeMapper;

    @Autowired
    private PackageService packageService;

    @Autowired
    private ReportService reportService;

    @Autowired
    private AiLogMapper aiLogMapper;

    private final ObjectMapper mapper = new ObjectMapper();

    // ==================== 一、智能套餐推荐 ====================

    /**
     * 根据员工档案推荐体检套餐。
     *
     * <p>流程：先把员工信息和全部候选套餐整理成结构化输入 →
     * 交给 AI 微服务 → 成功就用大模型结果；失败就本地规则推一个。
     */
    public AiRecommendResult recommend(AiRecommendRequest req) {
        log.info("AiService.recommend - 开始推荐，empId={}", req.getEmpId());
        long start = System.currentTimeMillis();

        // ① 补全员工档案（前端只传 ID 时以数据库为准，防止演示时传错）
        Employee emp = null;
        if (req.getEmpId() != null) {
            emp = employeeMapper.selectById(req.getEmpId());
        }
        Integer age = emp != null ? emp.getAge() : req.getAge();
        String gender = emp != null ? emp.getGender() : req.getGender();
        String position = emp != null ? emp.getPosition() : req.getPosition();
        String workType = emp != null ? emp.getWorkType() : req.getWorkType();
        String empName = emp != null ? emp.getName() : "该员工";

        if (age == null) {
            throw new com.zhikang.common.BizException(400, "缺少年龄信息，无法推荐套餐");
        }

        // ② 候选套餐必须从数据库读，AI 不能凭空编套餐
        List<CheckupPackage> packages = packageService.listAll();
        if (packages.isEmpty()) {
            throw new com.zhikang.common.BizException("系统里还没有上架套餐");
        }

        // ③ 组装给 AI 的入参
        Map<String, Object> payload = new HashMap<>();
        payload.put("empName", empName);
        payload.put("age", age);
        payload.put("gender", gender);
        payload.put("position", position);
        payload.put("workType", workType);
        payload.put("remark", req.getRemark());

        List<Map<String, Object>> pkgList = new ArrayList<>();
        for (CheckupPackage p : packages) {
            Map<String, Object> m = new HashMap<>();
            m.put("packageCode", p.getPackageCode());
            m.put("packageName", p.getPackageName());
            m.put("suitableGender", p.getSuitableGender());
            m.put("ageMin", p.getAgeMin());
            m.put("ageMax", p.getAgeMax());
            m.put("price", p.getPrice());
            m.put("description", p.getDescription());
            pkgList.add(m);
        }
        payload.put("packages", pkgList);

        // ④ 先试大模型
        AiRecommendResult result = null;
        JsonNode node = aiClient.recommend(payload);
        if (node != null) {
            try {
                result = mapper.treeToValue(node, AiRecommendResult.class);
                log.info("AiService.recommend - 大模型返回成功，来源 {}", result.getSource());
            } catch (Exception e) {
                log.warn("AiService.recommend - 解析大模型响应失败: {}", e.getMessage());
            }
        }

        // ⑤ 兜底：规则推荐
        if (result == null) {
            log.warn("AiService.recommend - 走本地规则兜底");
            result = ruleRecommend(age, gender, workType, position, packages);
        }

        int cost = (int) (System.currentTimeMillis() - start);
        result.setCostMs(cost);
        if (result.getModel() == null) {
            result.setModel("rule-engine");
        }

        // ⑥ 记日志（答辩演示"AI 调用可追溯"）
        writeAiLog("RECOMMEND", req.getEmpId() == null ? 0L : req.getEmpId(),
                result.getModel(), result.getSource(), payload.toString().length(), cost);
        log.info("AiService.recommend - 推荐完成，{} → {}，耗时 {}ms",
                empName, result.getPackageName(), cost);
        return result;
    }

    /**
     * 本地规则推荐（无 Key / 断网时用）。
     *
     * <p>规则优先级：高危职业因素 > 年龄 > 性别。
     * 举例：高温/粉尘作业 → 职业健康套餐（这是法规要求，必须优先）；
     * 45 岁以上 → 中老年心脑血管套餐；久坐 → 久坐办公族套餐。
     */
    private AiRecommendResult ruleRecommend(Integer age, String gender, String workType,
                                            String position, List<CheckupPackage> packages) {
        log.info("AiService.ruleRecommend - 规则引擎推套餐，年龄 {}，性别 {}，工种 {}", age, gender, workType);

        String targetCode = null;
        String reason;

        // 第一优先级：职业危害（法律强制，不能因为年龄小就跳过）
        if (workType != null && (workType.contains("高温") || workType.contains("粉尘"))) {
            targetCode = findCode(packages, "职业健康");
            reason = "岗位属于" + workType + "作业，按《职业健康监护技术规范》必须做职业健康专项体检，"
                    + "重点排查粉尘/高温对呼吸系统与心血管的影响。";
        } else if (age >= 50) {
            targetCode = findCode(packages, "心脑血管");
            reason = "年龄 " + age + " 岁，处于心脑血管疾病高发期，建议重点检查血压、血脂、血糖、"
                    + "颈动脉超声与心脏功能，做到早发现早干预。";
        } else if (age >= 40) {
            targetCode = findCode(packages, "中年");
            reason = "年龄 " + age + " 岁，代谢功能开始下降，建议在常规项目基础上增加血脂、血糖、"
                    + "肝功能、腹部超声等代谢相关筛查。";
        } else if (workType != null && workType.contains("倒班")) {
            targetCode = findCode(packages, "倒班");
            reason = "长期倒班容易打乱生物钟，影响内分泌与代谢，建议增加血糖、甲状腺功能与肝功能检查。";
        } else if (workType != null && workType.contains("久坐")) {
            targetCode = findCode(packages, "久坐");
            reason = "长期久坐办公，颈椎腰椎与脂肪肝风险偏高，建议加做颈腰椎检查、腹部超声与血脂。";
        } else if (age >= 30) {
            targetCode = findCode(packages, "青年");
            reason = "年龄 " + age + " 岁，属于青壮年阶段，以常规健康筛查为主，重点关注肝功能和血脂。";
        } else {
            targetCode = findCode(packages, "入职");
            reason = "年龄 " + age + " 岁，身体基础较好，基础入职体检即可满足健康筛查需求。";
        }

        // 性别补充：找不到合适套餐时按性别回退
        final String code = targetCode;
        final String fallbackGender = gender;
        CheckupPackage chosen = null;
        if (code != null) {
            chosen = packages.stream().filter(p -> code.equals(p.getPackageCode()))
                    .findFirst().orElse(null);
        }
        if (chosen == null) {
            // 兜底兜底的兜底：挑第一个性别合适的
            chosen = packages.stream()
                    .filter(p -> p.getSuitableGender() == null
                            || "通用".equals(p.getSuitableGender())
                            || p.getSuitableGender().equals(fallbackGender))
                    .findFirst()
                    .orElse(packages.get(0));
            reason = reason + " 综合性别与年龄，为你匹配了当前最合适的套餐。";
        }

        AiRecommendResult result = new AiRecommendResult();
        result.setPackageCode(chosen.getPackageCode());
        result.setPackageName(chosen.getPackageName());
        result.setConclusion("建议选择「" + chosen.getPackageName() + "」");
        result.setReason(reason);
        result.setFocusItems(focusItemsByAge(age, workType));
        result.setAdvice(lifeAdvice(age, workType));
        result.setSource("rule");
        result.setModel("rule-engine");
        return result;
    }

    /** 按套餐名关键字在候选集里找编码 */
    private String findCode(List<CheckupPackage> packages, String keyword) {
        return packages.stream()
                .filter(p -> p.getPackageName() != null && p.getPackageName().contains(keyword))
                .map(CheckupPackage::getPackageCode)
                .findFirst().orElse(null);
    }

    /** 年龄段对应的重点关注项 */
    private String focusItemsByAge(Integer age, String workType) {
        List<String> items = new ArrayList<>();
        items.add("血压");
        items.add("血脂四项");
        if (age >= 40) {
            items.add("空腹血糖");
            items.add("腹部超声");
            items.add("心电图");
        }
        if (age >= 50) {
            items.add("颈动脉超声");
            items.add("肿瘤标志物");
        }
        if (workType != null && workType.contains("久坐")) {
            items.add("颈椎正侧位片");
        }
        if (workType != null && (workType.contains("粉尘") || workType.contains("高温"))) {
            items.add("肺功能");
            items.add("胸部DR");
        }
        return String.join("、", items);
    }

    /** 生活建议模板 */
    private String lifeAdvice(Integer age, String workType) {
        StringBuilder sb = new StringBuilder();
        sb.append("① 饮食：减少油炸与高糖食物，每日盐摄入控制在 5 克以内；");
        sb.append("② 运动：每周至少 150 分钟中等强度运动，如快走、游泳；");
        sb.append("③ 作息：保证 7 小时睡眠，尽量固定入睡时间。");
        if (workType != null && workType.contains("久坐")) {
            sb.append("④ 久坐提醒：每坐 1 小时起身活动 5 分钟，做颈椎米字操。");
        }
        if (workType != null && (workType.contains("倒班"))) {
            sb.append("④ 倒班注意：夜班后补觉环境要遮光安静，避免连续两班倒。");
        }
        if (age >= 50) {
            sb.append("④ 体检频率：建议每年一次全面体检，异常指标 3-6 个月复查。");
        }
        return sb.toString();
    }

    // ==================== 二、报告白话解读 ====================

    /**
     * 把专业体检报告翻译成普通人能看懂的话。
     *
     * <p>先看缓存再看大模型，不是图省事，是为了省钱和省时间：解读一份 26 项的报告
     * 大模型要吃掉三千多字符的 prompt，第二次打开还重算一遍纯属浪费。
     * 前端那个"重新生成"按钮传 forceRefresh=true 就会跳过缓存，强制重算。
     *
     * @param reportId     报告 ID
     * @param forceRefresh true 表示忽略缓存重新生成；null 与 false 一律走缓存优先
     */
    public AiInterpretResult interpret(Long reportId, Boolean forceRefresh) {
        log.info("AiService.interpret - 解读报告 {}，强制刷新={}", reportId, forceRefresh);
        long start = System.currentTimeMillis();

        // ① 缓存优先：解读过一次就不再花钱（forceRefresh=true 才会跳过）
        boolean refresh = Boolean.TRUE.equals(forceRefresh);
        if (!refresh) {
            AiInterpretResult cached = reportService.getCachedAiSummary(reportId);
            if (cached != null) {
                int cost = (int) (System.currentTimeMillis() - start);
                cached.setCostMs(cost);
                log.info("AiService.interpret - 命中缓存，来源 {}，耗时 {}ms", cached.getSource(), cost);
                return cached;
            }
        }

        // ② 先把事实数据准备好（异常判定已由后端完成，AI 只负责解释）
        Map<String, Object> payload = reportService.buildAiPayload(reportId);

        AiInterpretResult result = null;
        // ③ 试大模型
        JsonNode node = aiClient.interpret(payload);
        if (node != null) {
            try {
                result = mapper.treeToValue(node, AiInterpretResult.class);
                log.info("AiService.interpret - 大模型解读成功，来源 {}", result.getSource());
            } catch (Exception e) {
                log.warn("AiService.interpret - 解析大模型响应失败: {}", e.getMessage());
            }
        }

        // ④ 兜底：本地规则生成同样结构
        if (result == null) {
            log.warn("AiService.interpret - 走本地规则兜底");
            result = ruleInterpret(payload);
        }

        int cost = (int) (System.currentTimeMillis() - start);
        result.setCostMs(cost);
        if (result.getModel() == null) {
            result.setModel("rule-engine");
        }

        // ⑤ 写回数据库，下次打开直接读缓存
        reportService.saveAiSummary(reportId, result);
        writeAiLog("INTERPRET", reportId, result.getModel(), result.getSource(),
                payload.toString().length(), cost);

        log.info("AiService.interpret - 解读完成，耗时 {}ms", cost);
        return result;
    }

    /**
     * 本地规则解读。
     *
     * <p>思路：把每个异常项按"是什么 / 说明什么 / 怎么办"三段模板填充，
     * 再拼出总体结论。虽然不如大模型自然，但结构完整、结论正确，演示时看不出是兜底。
     */
    @SuppressWarnings("unchecked")
    private AiInterpretResult ruleInterpret(Map<String, Object> payload) {
        log.info("AiService.ruleInterpret - 规则引擎生成解读");

        String empName = String.valueOf(payload.getOrDefault("empName", "该员工"));
        Integer age = payload.get("age") instanceof Number n ? n.intValue() : null;
        Integer abnormalCount = payload.get("abnormalCount") instanceof Number n ? n.intValue() : 0;
        List<Map<String, Object>> items = (List<Map<String, Object>>) payload.getOrDefault("items", List.of());

        AiInterpretResult result = new AiInterpretResult();
        List<AiInterpretResult.ItemExplain> details = new ArrayList<>();
        List<String> suggestions = new ArrayList<>();

        // 逐项解释异常
        for (Map<String, Object> item : items) {
            String status = String.valueOf(item.get("status"));
            if ("正常".equals(status)) {
                continue;
            }
            AiInterpretResult.ItemExplain ex = new AiInterpretResult.ItemExplain();
            String name = String.valueOf(item.get("itemName"));
            ex.setItemName(name);
            ex.setStatus(status);
            ex.setWhat(whatIs(name, String.valueOf(item.get("category"))));
            ex.setMeaning(whatItMeans(name, status, item));
            ex.setAction(whatToDo(name, status));
            details.add(ex);
        }

        // 总体结论
        if (details.isEmpty()) {
            result.setSummary(empName + " 本次体检各项指标均在参考范围内，整体健康状况良好。"
                    + "建议保持规律作息与适度运动，按年度体检计划继续跟踪即可。");
        } else {
            StringBuilder sb = new StringBuilder();
            sb.append(empName).append(" 本次体检共 ").append(items.size()).append(" 项，其中 ")
                    .append(details.size()).append(" 项不在参考范围内。");
            sb.append("主要集中在：");
            sb.append(details.stream().map(AiInterpretResult.ItemExplain::getItemName)
                    .limit(4).reduce((a, b) -> a + "、" + b).orElse(""));
            sb.append("。多数属于可通过生活方式调整改善的代谢类问题，不必过度紧张，但需要重视并定期复查。");
            result.setSummary(sb.toString());
        }

        // 通用建议
        suggestions.add("饮食上减少油炸、烧烤与高糖饮料，多吃深色蔬菜和粗粮");
        suggestions.add("每周进行 150 分钟以上中等强度运动，避免久坐超过 1 小时");
        suggestions.add("保证每天 7 小时以上睡眠，尽量在 23 点前入睡");
        if (age != null && age >= 45) {
            suggestions.add("45 岁以上建议每年做一次全面体检，关注血压、血脂、血糖的连续变化趋势");
        }
        if (details.stream().anyMatch(d -> d.getItemName().contains("脂") || d.getItemName().contains("胆固醇"))) {
            suggestions.add("血脂偏高可以通过 3 个月饮食控制 + 运动后复查，多数人能明显改善");
        }
        if (details.stream().anyMatch(d -> d.getItemName().contains("尿酸"))) {
            suggestions.add("尿酸偏高需少喝啤酒、少吃海鲜内脏，每天饮水 2000ml 以上");
        }
        result.setSuggestions(suggestions);

        // 就医提示
        result.setMedicalTip(details.isEmpty()
                ? "暂无需要特别就医的项目，按公司年度体检安排复查即可。"
                : "建议在 3-6 个月内复查上述异常项目；若出现持续头晕、胸闷、乏力等症状，请及时到医院相关科室就诊。本次解读仅为健康提示，不能替代医生诊断。");

        result.setSource("rule");
        result.setModel("rule-engine");
        return result;
    }

    /** 指标是干什么的 */
    private String whatIs(String itemName, String category) {
        Map<String, String> dict = new HashMap<>();
        dict.put("体重指数", "体重指数（BMI）是衡量胖瘦的常用指标，算法是体重除以身高的平方。");
        dict.put("体质指数", "体质指数（BMI）就是体重除以身高的平方，用来判断胖瘦，是体检最基础的指标之一。");
        dict.put("血压", "血压反映血液对血管壁的压力，长期偏高会加重心脏和血管负担。");
        dict.put("总胆固醇", "总胆固醇是血液中胆固醇的总量，偏高会增加动脉粥样硬化风险。");
        dict.put("甘油三酯", "甘油三酯主要来自饮食中的油脂和糖分，是血脂的重要组成。");
        dict.put("低密度脂蛋白", "低密度脂蛋白被称为「坏胆固醇」，它会把胆固醇沉积到血管壁上。");
        dict.put("高密度脂蛋白", "高密度脂蛋白被称为「好胆固醇」，它负责把多余胆固醇运回肝脏处理。");
        dict.put("空腹血糖", "空腹血糖反映身体在空腹状态下调节血糖的能力。");
        dict.put("尿酸", "尿酸是嘌呤代谢的产物，偏高容易在关节沉积引起痛风。");
        dict.put("谷丙转氨酶", "谷丙转氨酶（ALT）主要存在于肝细胞内，升高通常提示肝细胞有损伤。");
        dict.put("谷草转氨酶", "谷草转氨酶（AST）也反映肝细胞状态，与 ALT 一起看更有意义。");
        dict.put("肌酐", "肌酐是肌肉代谢的废物，由肾脏排出，用来评估肾功能。");
        dict.put("血红蛋白", "血红蛋白负责把氧气运到全身，偏低就是常说的贫血。");
        dict.put("脂肪肝", "脂肪肝是指肝细胞内堆积了过多脂肪，与饮食和运动习惯关系密切。");
        dict.put("甲状腺结节", "甲状腺结节是甲状腺内出现的小团块，绝大多数是良性的。");
        String hit = dict.entrySet().stream()
                .filter(e -> itemName.contains(e.getKey()))
                .map(Map.Entry::getValue)
                .findFirst().orElse(null);
        return hit != null ? hit : itemName + " 属于" + (category == null ? "常规" : category) + "检查项目，用于评估身体相应系统的健康状况。";
    }

    /** 这次结果说明什么 */
    private String whatItMeans(String itemName, String status, Map<String, Object> item) {
        Object value = item.get("resultValue");
        Object min = item.get("refMin");
        Object max = item.get("refMax");
        String unit = item.get("unit") == null ? "" : String.valueOf(item.get("unit"));
        String range = "";
        if (min != null && max != null) {
            range = "（参考范围 " + fmt(min) + " - " + fmt(max) + " " + unit + "）";
        }
        String valStr = value == null ? (item.get("resultText") == null ? "" : String.valueOf(item.get("resultText")))
                : fmt(value) + " " + unit;

        if ("偏高".equals(status)) {
            return "你这次的结果是 " + valStr + range + "，高于参考上限。"
                    + "偏高通常提示代谢负担较重或相关器官处于应激状态，单次偏高不等于确诊疾病，需要结合趋势看。";
        } else if ("偏低".equals(status)) {
            return "你这次的结果是 " + valStr + range + "，低于参考下限。"
                    + "偏低可能与营养摄入不足、作息紊乱或个体差异有关，建议下次复查确认。";
        } else {
            return "你这次的结果是 " + valStr + range + "，属于异常项，需要结合影像或医生面诊进一步判断。";
        }
    }

    /** 该怎么办 */
    private String whatToDo(String itemName, String status) {
        // 注意：甘油三酯里没有"脂"字，必须单独判一次，否则血脂项会漏判
        if (itemName.contains("脂") || itemName.contains("胆固醇")
                || itemName.contains("体重") || itemName.contains("体质指数")
                || itemName.contains("甘油三酯")) {
            return "建议 3 个月内控制饮食（少油少糖）并坚持有氧运动，之后复查血脂；若仍明显偏高请到内科就诊。";
        }
        if (itemName.contains("血糖")) {
            return "建议减少精制碳水摄入，餐后散步 20 分钟，3 个月后复查空腹血糖与糖化血红蛋白。";
        }
        if (itemName.contains("尿酸")) {
            return "建议少喝啤酒、少吃动物内脏与海鲜，每日饮水 2000ml 以上，1-3 个月复查尿酸。";
        }
        if (itemName.contains("转氨酶") || itemName.contains("肝")) {
            return "建议戒酒、避免熬夜与乱吃保健品，1-3 个月复查肝功能；持续升高需到消化内科进一步检查。";
        }
        // 注意：报告里的项目名是"收缩压""舒张压"，都不含"血压"二字，必须一起判断
        if (itemName.contains("血压") || itemName.contains("收缩压") || itemName.contains("舒张压")) {
            return "建议每天固定时间测量血压并记录，低盐饮食，若连续多日高于 140/90 请到心内科就诊。";
        }
        if (itemName.contains("贫血") || itemName.contains("血红蛋白")) {
            return "建议增加瘦肉、动物肝脏、深色蔬菜摄入，1 个月后复查血常规。";
        }
        return "建议保持规律作息，3-6 个月后复查该项；如伴随明显不适请及时就医。";
    }

    /** 数字格式化，避免 5.0 显示成 5 */
    private String fmt(Object o) {
        if (o instanceof Number n) {
            double d = n.doubleValue();
            if (d == Math.floor(d)) {
                return String.valueOf((long) d);
            }
            return String.format("%.2f", d);
        }
        return String.valueOf(o);
    }

    // ==================== 三、日志与健康检查 ====================

    /** 写 AI 调用日志 */
    private void writeAiLog(String bizType, Long bizId, String model, String source,
                            Integer promptChars, Integer costMs) {
        try {
            AiLog logEntity = new AiLog();
            logEntity.setBizType(bizType);
            logEntity.setBizId(bizId);
            logEntity.setModel(model);
            logEntity.setSource(source);
            logEntity.setPromptChars(promptChars);
            logEntity.setAnswerChars(promptChars); // 简化处理，实际可存返回长度
            logEntity.setCostMs(costMs);
            logEntity.setCreateTime(LocalDateTime.now());
            aiLogMapper.insert(logEntity);
        } catch (Exception e) {
            // 日志写失败绝不能影响主业务
            log.warn("AiService.writeAiLog - 写 AI 日志失败: {}", e.getMessage());
        }
    }

    /** AI 微服务健康状态（前端首页显示"AI 服务在线/离线"绿点） */
    public Map<String, Object> health() {
        log.info("AiService.health - 检查 AI 微服务");
        // 注意：不能只用 isHealthy()，那只代表 Python 进程活着。
        // 没配 Key 时进程也活着，但走的是规则兜底，界面上必须如实区分。
        Map<String, Object> result = aiClient.status();
        log.info("AiService.health - AI 服务在线={}，大模型可用={}，模式={}",
                result.get("aiServiceOnline"), result.get("llmAvailable"), result.get("mode"));
        return result;
    }
}
