# 智康云 · 三人分工与文件归属说明

> 本文件仅用于说明项目文件的归属划分，**未改动任何现有文件**。
> 生成依据：`README.md`、`docs/guide/README.md`、`docs/接口契约.md`、`docs/智康云_三人分工开发指南.md` 及实际目录内容。
> 项目内**没有出现任何真实姓名**（全局检索 `@author`/`作者`/`姓名` 仅命中业务字段），Git 仓库也尚无提交记录（`main` 分支无 commit），因此统一使用 **成员A / 成员B / 成员C** 作为占位标识。

---

## 一、结论速览

| 同学 | 角色 | 负责目录 | 文件数 | 代码行数 | 启动端口 |
| --- | --- | --- | --- | --- | --- |
| 成员A | 后端 + 数据库 | `sql/`、`backend/` | 58 | 约 3873 | 8080 / 3306 |
| 成员B | 前端 | `frontend/` | 19 | 约 4438 | 5173 |
| 成员C | AI 微服务 | `ai-service/` | 4 | 约 687 | 8000 |
| 待确认 | 公共/工程级 | 根目录 2 项、`docs/`、`scripts/` | 15 | — | — |

> 合计 96 个源文件（不含 `node_modules/` 与自动生成的 `package-lock.json`），加上本说明文档共 97 个。行数为 `wc -l` 实测值，含注释与空行。

**一句话记法**：A 管"数据怎么存、规则怎么判"，B 管"界面怎么点"，C 管"AI 怎么把话说成人话"。三者只通过 `docs/接口契约.md` 交接，互不改对方目录。

**划分原则（原文依据）**：`docs/guide/README.md` 第三节明确"**按'层'切，不按'页面'切**"，因为页面会跨界（如报告页要显示后端算出的异常项数），按层切边界天然清楚。

---

## 二、成员A —— 后端 + 数据库

**角色定位**：Spring Boot 3.2 + MyBatis-Plus + MySQL；负责全部持久化、参考区间判定、JWT 鉴权，以及 32 个 REST 接口的实现。

### 2.1 负责的文件/模块

| 模块 | 文件 | 行数 | 主要职责 |
| --- | --- | --- | --- |
| 数据库脚本 | `sql/01_schema.sql` | 156 | 建库 + 10 张表、索引、注释：`department`、`employee`、`checkup_item`、`checkup_package`、`package_item`、`checkup_order`、`checkup_report`、`report_item`、`sys_user`、`ai_log` |
| 数据库脚本 | `sql/02_data.sql` | 233 | 种子数据：12 员工 / 28 检查项目 / 8 套餐 / 7 预约 / 3 报告 / 72 条明细 |
| 构建配置 | `backend/pom.xml` | 103 | 依赖与打包（产出 `zhikang-backend-1.0.0.jar`） |
| 启动类 | `ZhikangApplication.java` | 24 | 应用入口 |
| 通用层 | `common/`：`MyMessage`、`PageResult`、`BizException`、`GlobalExceptionHandler` | 202 | 统一响应体、分页封装、业务异常、全局异常兜底 |
| 配置层 | `config/`：`MyBatisPlusConfig`、`CorsConfig`、`WebConfig` | 100 | 分页拦截器、跨域放行 5173、拦截器注册 |
| 拦截器 | `interceptor/LoginInterceptor.java` | 63 | JWT 登录校验，白名单放行 |
| 工具类 | `util/`：`JwtUtil`、`CaptchaUtil`、`AiClient` | 281 | Token 签发/校验、图形验证码、调用 Python AI 服务的 HTTP 客户端 |
| 实体 | `entity/`（8 个：`Employee`、`CheckupItem`、`CheckupPackage`、`CheckupOrder`、`CheckupReport`、`ReportItem`、`SysUser`、`AiLog`） | 288 | 对应 8 张主表的 ORM 实体；`department`、`package_item` 无独立实体（部门在前端硬编码为常量，套餐-项目关联由 SQL 直接处理） |
| 数据访问 | `mapper/`（8 个） | 179 | MyBatis-Plus Mapper，含看板聚合、报告联表等自定义 SQL |
| 传输对象 | `dto/`（8 个：`LoginRequest`、`DashboardVO`、`ReportDetailVO`、`ReportItemVO`、`AiRecommendRequest/Result`、`AiInterpretRequest/Result`） | 277 | 出入参结构，与接口契约一一对应 |
| 业务服务 | `service/`（7 个：`AuthService`、`EmployeeService`、`PackageService`、`OrderService`、`ReportService`、`AiService`、`DashboardService`） | 1367 | 核心业务规则，见 2.2 |
| 控制器 | `controller/`（7 个：`Common`、`Employee`、`Package`、`Order`、`Report`、`Ai`、`Dashboard`） | 470 | `/api/**` 共 32 个接口的入参校验与响应封装。注意：`/api/item/list`、`/api/item/categories` 写在 `PackageController` 内（类级映射为 `/api`），**没有独立的 ItemController** |
| 资源配置 | `resources/`：`application.yml`、`application-dev.yml`、`application-test.yml`、`application-self.yml`、`logback.xml` | 130 | 多环境数据源、JWT 密钥、AI 超时（25s）、日志滚动 |

### 2.2 核心职责（代码级）

- **异常判定 `judge()`**（`ReportService.java:249`）：拿指标值与 `checkup_item` 的参考上下限比对，输出 偏高/偏低/正常，并统计 `abnormal_count`。这是全系统唯一有权"判定异常"的地方。
- **报告全流程**（`ReportService.java`）：录入 `createReport()` → 逐项判定 → 详情 `detail()` → 组装 AI 入参 `buildAiPayload()` → 解读结果缓存 `saveAiSummary()`（写入 `checkup_report.ai_summary`）。
- **AI 双路降级**（`AiService.java`）：`recommend()` / `interpret()` 先调 Python，失败或返回非法编码时回落到 Java 本地规则引擎（`ruleRecommend()` / `ruleInterpret()`），并写 `ai_log`（`writeAiLog()`）。
- **鉴权与账号**（`AuthService`、`JwtUtil`、`CaptchaUtil`、`LoginInterceptor`）：登录发 Token、验证码校验、120 分钟过期、401 统一拦截。
- **看板聚合**（`DashboardService` + 自定义 Mapper SQL）：员工数/预约数/报告数/异常报告数、部门分布、工作性质分布、月度趋势、异常项 TOP5、AI 调用统计。

### 2.3 判断依据

1. `README.md:34` 架构图后端框右侧标注 `← 队友 A`。
2. `docs/guide/README.md:52-62` 分工表：队友 A"写哪些文件 = `sql/`、`backend/` 全部"，"负责的表 = 全部 10 张表读写入口；`ai_log` 只写不删"，"负责的接口 = `/api/common`、`/api/employee`、`/api/item`、`/api/package`、`/api/order`、`/api/report`、`/api/ai`、`/api/dashboard`"。
3. `docs/接口契约.md:14` 后端 8080 一行标注"队友 A"；`:289-299` 协作图中"队友 A = 后端实现"。
4. `docs/智康云_三人分工开发指南.md:28` "队友 A（后端 + 数据库）：第 1 章 → 第 2 章 → 第 3 章"，第 2、3 章标题分别为"后端骨架与通用层""后端业务层"。
5. 文件实测：`backend/src` 下 50 个 `.java`，与分工表"50 个 java：12 通用 + 38 业务"吻合（通用层 common/config/interceptor/util = 11 个 + 启动类 1 个）。

---

## 三、成员B —— 前端

**角色定位**：Vue 3 + Element Plus + ECharts + Vite；只做交互与展示，不做任何业务判定，一张表都不写。

### 3.1 负责的文件/模块

| 模块 | 文件 | 行数 | 主要职责 |
| --- | --- | --- | --- |
| 工程配置 | `frontend/package.json`、`vite.config.js`、`index.html`、`public/favicon.svg` | 69 | 依赖、5173 端口、`/api` 代理到 8080、站点壳 |
| 应用入口 | `src/main.js`、`src/App.vue` | 37 | 挂载 Vue、注册 Element Plus / 路由 |
| 全局样式 | `src/assets/main.css` | 79 | 主题、布局基础样式 |
| 网络层 | `src/api/service.js` | 70 | axios 实例：注入 `Authorization: Bearer`、统一拆 `MyMessage`、401 自动跳登录 |
| 网络层 | `src/api/index.js` | 74 | 全部接口函数（登录、员工、套餐、预约、报告、AI、看板），与契约 32 个接口对应 |
| 路由 | `src/router/index.js` | 101 | 路由表 + 登录守卫 + 角色可见性 |
| 页面 | `src/views/Login.vue` | 437 | 登录页，含图形验证码交互 |
| 页面 | `src/views/Layout.vue` | 357 | 主框架：侧边菜单、顶栏用户信息、**AI 服务状态灯** |
| 页面 | `src/views/Dashboard.vue` | 584 | 数据看板，3 个 ECharts（部门/工作性质/月度趋势）+ TOP5 + 统计卡 |
| 页面 | `src/views/Employee.vue` | 387 | 员工档案增删改查、分页、按部门/姓名筛选 |
| 页面 | `src/views/Package.vue` | 393 | 体检套餐列表与维护（性别/年龄区间/价格/项目） |
| 页面 | `src/views/Order.vue` | 320 | 预约管理：新增、改期、取消、状态流转 |
| 页面 | `src/views/Report.vue` | 459 | 报告列表、录入入口、异常项数展示 |
| 页面 | `src/views/ReportDetail.vue` | 482 | 报告详情：逐项指标表 + **AI 解读弹窗**（三段式）+ "重新生成" |
| 页面 | `src/views/AiRecommend.vue` | 589 | 智能套餐推荐页：填员工信息 → 推荐结果 + 理由 + 重点关注项 + 来源标识 |

### 3.2 核心职责

- 7 个业务页面的交互实现（登录、看板、员工、套餐、预约、报告、报告详情、AI 推荐）。
- Token 生命周期管理：请求头注入、401 拦截跳登录、用户信息存 `localStorage`。
- 数据可视化：看板三类分布图与趋势图。
- **诚实标注 AI 来源**：界面按 `source` 字段显示"大模型"或"本地规则引擎"，不伪装在线。
- 只消费接口，不参与 `abnormal_count` 计算，也不对 `aiSummary` 二次 `JSON.parse`（后端已转对象）。

### 3.3 判断依据

1. `README.md:28` 架构图前端框右侧标注 `← 队友 B`。
2. `docs/guide/README.md:57` "写哪些文件：`frontend/` 全部（package.json、vite 配置、10 个 .vue、api 封装、路由）"；`:60` "负责的表：**一张表都不写**，只消费接口"。
3. `docs/guide/README.md:91-92` 第 4、5 章归属"队友 B"，内容为"axios 封装（Token 头 + 401 拦截）、32 个接口函数、路由表、登录页、主布局"与"7 个 .vue 全文"。
4. `docs/接口契约.md:13` 前端 5173 一行标注"队友 B"。
5. 文件实测：`frontend/src/views` 下 9 个业务 `.vue` + `App.vue`，合计 10 个，与"10 个 .vue"吻合。

---

## 四、成员C —— AI 微服务

**角色定位**：Python 3 + FastAPI + DeepSeek；不连数据库，数据全部由后端塞进请求体；只提供 3 个 `/ai/*` 接口。

### 4.1 负责的文件/模块

| 模块 | 文件 | 行数 | 主要职责 |
| --- | --- | --- | --- |
| 服务主体 | `ai-service/main.py` | 563 | FastAPI 应用：`/ai/health`、`/ai/recommend`、`/ai/interpret`；DeepSeek 调用、三层 JSON 安全解析、防幻觉二次校验、本地规则引擎、降级链 |
| 依赖清单 | `ai-service/requirements.txt` | 5 | fastapi / uvicorn / pydantic / openai / requests（版本锁死，Python 3.12 实测可用） |
| 配置模板 | `ai-service/.env.example` | 26 | `DEEPSEEK_API_KEY` 配置模板，Key 只存在 Python 进程环境变量 |
| 自测脚本 | `ai-service/test_api.py` | 93 | 不依赖 Java 的独立接口自测（健康检查、推荐、解读） |

### 4.2 核心职责（代码级）

- **三个接口**：`health()`（:458，返回 `llmAvailable`/`model`/`mode`）、`recommend()`（:475）、`interpret()`（:512）。
- **大模型接入**：`llm_available()`（:53）判断 Key 是否可用；`call_llm()`（:154）以 `temperature=0.3`、`response_format=json_object` 调用 DeepSeek。
- **三层 JSON 解析兜底**：`parse_json_safely()`（:188），解析失败即回落规则引擎。
- **规则引擎**：`rule_recommend()`（:224，年龄/性别/工作性质打分择优）、`rule_interpret()`（:306，指标关键词字典 → 是什么/说明什么/怎么办）。
- **防幻觉**：推荐结果必须能在候选套餐编码内命中，否则判无效走规则。
- `source` 标记 `llm` / `rule`，供前端如实展示。

### 4.3 判断依据

1. `README.md:41` 架构图 AI 微服务框右侧标注 `← 队友 C`。
2. `docs/guide/README.md:57` "写哪些文件：`ai-service/` 全部（main.py、requirements.txt、.env.example）"；`:60` "**完全不连库**，数据全由后端塞进请求体"；`:61` "负责的接口：`/ai/health`、`/ai/recommend`、`/ai/interpret`"。
3. `docs/guide/README.md:93` 第 6 章"Python AI 微服务"归属"队友 C"。
4. `docs/接口契约.md:15` AI 微服务 8000 一行标注"队友 C"；`:281-287` "AI 微服务内部策略"由 C 落实。
5. 文件实测：`ai-service/` 恰为 4 个文件，`main.py` 内 3 个 `@app` 路由与契约一致。

---

## 五、待确认归属（公共 / 工程级文件）

以下文件在 README 与分工文档中**均未指明负责人**，不做臆测，标注为待确认：

| 文件 | 行数 | 现状说明 | 归属 |
| --- | --- | --- | --- |
| `README.md` | 280 | 项目总说明、快速开始、常见问题 | 待确认（疑为集体/组长整理） |
| `.gitignore` | 37 | 忽略 `target/`、`node_modules/`、`.env` 等 | 待确认（疑为最先建仓者） |
| `scripts/start-all.sh` | 116 | Mac/Linux 一键起 MySQL → Python → Java → 前端，并轮询健康检查 | 待确认（跨三端，疑为公共工具） |
| `scripts/stop-all.sh` | 43 | 停止三个服务 | 待确认（同上） |
| `scripts/start-all.bat` | 96 | Windows 版一键启动 | 待确认（同上） |
| `docs/接口契约.md` | 325 | 32 个接口、统一响应、JWT、字段命名约定 | **三人共同约定**，具体执笔人待确认 |
| `docs/guide/README.md` | 230 | 分工总览、架构、启动顺序、评审口径 | 三人共同（第 0 章） |
| `docs/guide/parts/01_数据库与接口契约.md` | 1438 | 第 1 章：建表 SQL + 契约全文 | **三人全读**；内容主体偏 A，执笔人待确认 |
| `docs/guide/parts/02_后端_骨架与通用层.md` | 1395 | 第 2 章 | 成员A（对应后端通用层） |
| `docs/guide/parts/03_后端_业务层.md` | 3581 | 第 3 章 | 成员A（对应后端业务层） |
| `docs/guide/parts/04_前端_脚手架与登录布局.md` | 2301 | 第 4 章 | 成员B |
| `docs/guide/parts/05_前端_业务页面.md` | 5088 | 第 5 章 | 成员B |
| `docs/guide/parts/06_AI微服务.md` | 1243 | 第 6 章 | 成员C |
| `docs/guide/parts/07_跑通验证与踩坑记录.md` | 1447 | 第 7 章：环境、六个验证步骤、十一个坑、评审话术、录屏脚本 | **三人全读**，执笔人待确认 |
| `docs/智康云_三人分工开发指南.md` | 16873 | 上述 7 章合并成的单文件（README 称 16392 行，实测 16873 行，略有出入） | 合订本，执笔人待确认 |

> 说明：`docs/` 属于文档资产，不构成运行时代码。第 2~6 章与 A/B/C 的对应关系是明确的（章节表已标注"谁该读"），但"谁写的文档"无从考证，故文档执笔人统一记为待确认。

---

## 六、三个易混淆的交界点（重点看这里）

| 交界文件 | 表面看像谁 | 实际归属 | 理由 |
| --- | --- | --- | --- |
| `backend/.../util/AiClient.java` | 像 C | **成员A** | 它是 Java 侧调用 Python 的 HTTP 客户端，位于 `backend/` 目录内，由 A 维护；C 只负责 8000 端口的被调方 |
| `backend/.../service/AiService.java`（526 行） | 像 C | **成员A** | 这是 A 的"双路降级"实现：调 C 失败后用 Java 规则引擎兜底，并写 `ai_log` |
| `frontend/src/views/AiRecommend.vue`（589 行） | 像 C | **成员B** | 页面渲染归 B；推荐算法在 C 的 `main.py` 与 A 的 `AiService` 各有一套，页面只展示 |
| `sql/` 两个脚本 | — | **成员A** | 分工表把 `sql/` 明确列入 A 的交付范围；第 1 章虽三人全读，但建库导数据由 A 执行 |
| `scripts/` 一键启停 | 三端都涉及 | **待确认** | 脚本同时拉起 8000/8080/5173，无任何作者线索 |

**另一处需注意的"双份逻辑"**：规则引擎存在两套实现——Python 侧 `rule_recommend`/`rule_interpret`（成员C）与 Java 侧 `ruleRecommend`/`ruleInterpret`（成员A）。前者是 AI 服务无 Key 时的兜底，后者是 AI 服务整体不可用时的兜底，属于两条独立降级链，不要误认为重复代码而合并。

---

## 七、验收视角（各自交付物）

| 同学 | 交付标准（原文口径） |
| --- | --- |
| 成员A | 能 `java -jar` 起来、`curl http://localhost:8080/api/xxx` 与契约一致的 8080；数据库 12 员工 / 3 报告 / 72 明细可查 |
| 成员B | 能 `npm run dev` 起来、7 个页面点得动的 5173；401 能自动跳登录 |
| 成员C | 能 `uvicorn main:app --port 8000` 起来、`/ai/health` 返回 JSON 的 8000；无 Key 时 `source` 为 `rule` |

---

## 八、待补充信息

如需把占位标识替换为真实姓名，请提供以下任一信息，我可据此更新本文件：

1. 三人的真实姓名及其对应的 A/B/C 角色；
2. Git 提交记录（当前仓库 `main` 分支无任何 commit，无法据作者字段判定）；
3. 评审 PPT 或小组分工表。

在拿到上述信息前，本文件所有"成员A/B/C"均为占位，**真实姓名一律待确认**。
