# 智康云 —— 企业员工健康管理与体检服务平台

> 打破传统医疗数据壁垒，用国产大模型赋予健康报告"温度"。

一个完整的前后端分离 + AI 微服务的企业员工健康管理平台。员工体检数据落库后，系统自动判定异常项，再由国产大模型（DeepSeek）把专业的体检指标翻译成大白话建议。

---

## 关于本仓库

- 项目由 3 人小组协作完成，开源版已移除成员姓名、学校与课程信息，统一以「成员 A/B/C」标注。
- **本仓库作者负责 AI 微服务（`ai-service/`）**：FastAPI 封装 DeepSeek 调用、结构化 JSON 输出校验、三级降级链（大模型 → 本地规则）、调用记录落库以保证可追溯。
- 前端与后端业务代码一并开源，便于整体复现：`backend/`（Spring Boot 3 + MyBatis-Plus + JWT）、`frontend/`（Vue 3 + Vite + Element Plus）、`sql/`（10 张表）、`docs/`（接口契约与开发指南）。

## 一、这个系统能做什么

| 能力 | 说明 |
| --- | --- |
| 员工档案管理 | 员工工号、姓名、性别、年龄、部门、岗位、工作性质（久坐 / 高温 / 粉尘 / 倒班 / 外勤 / 日常办公） |
| 体检套餐管理 | 8 个套餐，按适用性别、年龄区间、价格、所含项目维护 |
| 预约管理 | 员工体检预约、改期、取消，状态流转 |
| 体检报告管理 | 报告录入 → 后端按参考区间**自动判定**偏高 / 偏低 / 正常 → 统计异常项数 |
| **智能套餐推荐** | 根据员工年龄 / 性别 / 岗位 / 工作性质，推荐最合适的体检套餐并说明理由 |
| **AI 报告白话解读** | 把体检指标翻译成"是什么 / 说明什么 / 怎么办"三段式，再给生活方式建议与就医提示 |
| 数据看板 | 员工数、预约数、报告数、异常报告数；部门分布、工作性质分布、月度趋势、异常项 TOP5、AI 调用统计 |

## 二、技术架构

```
浏览器
  │  http://localhost:5173
  ▼
┌─────────────────────────────────────────┐
│ 前端  Vue 3 + Element Plus + ECharts     │  ← 队友 B
│        Vite 构建，端口 5173              │
└─────────────────────────────────────────┘
  │  /api/**  （Vite 代理）
  ▼
┌─────────────────────────────────────────┐
│ 后端  Java 21 + Spring Boot 3.2          │  ← 队友 A
│        MyBatis-Plus + JDBC + MySQL       │
│        端口 8080                         │
└─────────────────────────────────────────┘
  │  HTTP  POST /ai/recommend、/ai/interpret
  ▼
┌─────────────────────────────────────────┐
│ AI 微服务  Python 3 + FastAPI            │  ← 队友 C
│           DeepSeek API（国产大模型）      │
│           端口 8000                      │
└─────────────────────────────────────────┘
  │  无 Key 时自动降级
  ▼
  MySQL 9（库名 zhikang_cloud，10 张表）
```

**为什么这样拆？**

1. **前端只管交互** —— Vue 3 负责极致交互体验，不碰任何业务判定。
2. **后端只管数据与规则** —— Java 负责持久化、参考区间判定、JWT 鉴权。**异常判定绝不给 AI**，因为 AI 会算错、会编造，而参考区间比对是确定性逻辑。
3. **AI 只管翻译** —— Python 微服务把结构化数据变成人话。API Key 只存在于 Python 进程的环境变量里，Java 与前端都接触不到。
4. **三端高内聚低耦合** —— AI 服务挂了，后端自动走本地规则引擎兜底，主业务完全不受影响。

## 三、目录结构

```
zhikang-cloud/
├── sql/                          # 数据库脚本（先跑这两个）
│   ├── 01_schema.sql             #   建库 + 10 张表
│   └── 02_data.sql               #   种子数据（12 员工 / 28 项目 / 8 套餐 / 3 报告）
├── backend/                      # Java Spring Boot 后端
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/zhikang/
│       │   ├── ZhikangApplication.java
│       │   ├── common/           #   MyMessage 统一响应 / 异常 / 分页封装
│       │   ├── config/           #   分页插件 / CORS / 拦截器注册
│       │   ├── interceptor/      #   登录拦截器
│       │   ├── util/             #   JWT / 验证码 / AI 客户端
│       │   ├── entity/           #   8 个实体
│       │   ├── mapper/           #   8 个 Mapper
│       │   ├── dto/              #   8 个传输对象
│       │   ├── service/          #   7 个业务服务
│       │   └── controller/       #   7 个 REST 控制器
│       └── resources/            #   多环境配置 + logback
├── frontend/                     # Vue 3 前端
│   ├── package.json
│   ├── vite.config.js            #   端口 5173 + /api 代理
│   └── src/
│       ├── api/                  #   axios 封装 + 全部接口
│       ├── router/               #   路由 + 守卫
│       ├── assets/main.css
│       └── views/                #   登录 / 布局 / 看板 / 员工 / 套餐 / 预约 / 报告 / 报告详情 / AI 推荐
├── ai-service/                   # Python AI 微服务
│   ├── main.py                   #   FastAPI + DeepSeek 接入 + 规则引擎兜底
│   ├── requirements.txt
│   ├── .env.example              #   配 DEEPSEEK_API_KEY 的模板
│   └── test_api.py               #   不依赖 Java 的独立自测脚本
├── scripts/                      # 一键启停
│   ├── start-all.sh  / stop-all.sh    # Mac / Linux
│   └── start-all.bat                  # Windows
└── docs/
    ├── 接口契约.md               # 三人协作的唯一约定（先读这个）
    ├── 智康云_三人分工开发指南.md  # 施工图级开发指南（单文件，16392 行）
    └── guide/
        ├── README.md             #   指南总览：分工、架构、怎么开始
        └── parts/                #   七章原文（合并成上面那个单文件）
```

**文档怎么读**：想快速跑起来看本文件；想知道三个人怎么分工、从哪开始，看 `docs/guide/README.md`；想照着敲代码，看 `docs/智康云_三人分工开发指南.md`（第 1 章起按顺序，后面每章都假设前面的文件已存在）。

## 四、快速开始

### 前置要求

| 软件 | 版本 | 说明 |
| --- | --- | --- |
| JDK | 21 或 17 | 本项目按 21 配置 |
| Maven | 3.6+ | 打包后端 |
| Node.js | 18+ | 构建前端 |
| Python | 3.9 ~ 3.12（**推荐 3.12**） | 跑 AI 微服务。3.14 上 `pydantic==2.10.4` 没有预编译轮子，会卡在源码编译，见下方说明 |
| MySQL | 8.0+ | 本项目实测 9.4.0 |

> **Python 版本踩坑（实测）**：`requirements.txt` 锁死的 `pydantic==2.10.4` 在 Python 3.14 上没有预编译 wheel，`pip install` 会去现场编译 Rust 扩展，卡在 `Preparing metadata (pyproject.toml)` 十几分钟不动。用 Python 3.12 实测一路装通（fastapi 0.115.6 / uvicorn 0.34.0 / pydantic 2.10.4 / openai 1.59.6 / requests 2.32.3 全部就位），并且 `uvicorn main:app` 起服务、`/ai/health` 与 `/ai/recommend` 都正常返回。所以**要么用 3.12，要么别锁 pydantic 版本**——这是本项目唯一一个环境相关的硬限制。

### 四个步骤

```bash
# 0. 进入项目目录
cd zhikang-cloud

# 1. 准备本机配置（只需第一次）：密码、端口等本机配置只改 .env 一处
cp .env.example .env
#    然后按需修改 .env（DB_PASSWORD 必填，其余有默认值）

# 2. 导入数据库（提示时输入 root 密码）
mysql -uroot -p < sql/01_schema.sql
mysql -uroot -p < sql/02_data.sql
```

### 本机配置（.env）

`.env` 是唯一的本机配置来源：后端启动时自动读取，一键脚本也读同一份文件。
换机器、换端口、换数据库密码都只改这里，**不需要动代码**。

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_HOST` | `localhost` | MySQL 主机 |
| `DB_PORT` | `3306` | MySQL 端口 |
| `DB_NAME` | `zhikang_cloud` | 库名（改库名需同步改 `sql/01_schema.sql`） |
| `DB_USER` | `root` | 数据库用户名 |
| `DB_PASSWORD` | 无（**必填**） | 缺失时后端启动失败并提示 |
| `SERVER_PORT` | `8080` | 后端端口，前端代理会自动跟随 |
| `AI_PORT` | `8000` | AI 微服务端口 |
| `FRONTEND_PORT` | `5173` | 前端端口 |
| `AI_BASE_URL` | 按 `AI_PORT` 推导 | 后端访问 AI 服务的地址 |
| `JWT_SECRET` | 内置默认值 | 生产环境建议覆盖 |
| `SPRING_PROFILES_ACTIVE` | `dev` | 可选 `test` / `self` |

临时覆盖（不必改文件）：

```bash
SERVER_PORT=28080 bash scripts/start-all.sh
```

> 前端单独启动（不走一键脚本）时，端口和后端地址可用同样两个变量：
> `FRONTEND_PORT=5273 VITE_API_TARGET=http://localhost:28080 npm run dev`

然后三选一启动：

**方式 A：一键脚本（推荐）**

```bash
bash scripts/start-all.sh      # Mac / Linux
scripts\start-all.bat          # Windows（双击）
bash scripts/stop-all.sh       # 停止全部
```

**方式 B：三个终端分别启动**

```bash
# 终端 1：AI 微服务（先启动，这样后端启动时健康检查就能拿到真实状态）
cd ai-service
python3 -m pip install -r requirements.txt -i https://mirrors.aliyun.com/pypi/simple/
python3 -m uvicorn main:app --host 0.0.0.0 --port 8000

# 终端 2：Java 后端
cd backend
mvn -DskipTests package
java -jar target/zhikang-backend-1.0.0.jar

# 终端 3：前端
cd frontend
npm install
npm run dev
```

**方式 C：IDEA 里运行 `ZhikangApplication`**（录视频展示"后端在跑"时用这个）

### 访问

| 入口 | 地址 |
| --- | --- |
| 前端界面 | http://localhost:5173 |
| 后端接口 | http://localhost:8080 |
| AI 微服务文档 | http://localhost:8000/docs |

演示账号（密码均为 `123456`）：

| 账号 | 角色 | 说明 |
| --- | --- | --- |
| `admin` | 管理员 | 系统管理员，全部功能 |
| `doctor` | 医生 | 总检医生视角 |
| `employee` | 员工 | 员工视角 |

## 五、配置 DeepSeek API Key（可选但推荐）

**不配 Key 也能完整跑通全流程** —— AI 微服务会自动切换到本地规则引擎，界面上会如实标注"规则生成"而不是假装大模型。这是刻意设计的可靠性兜底，评审时是加分项。

配了 Key 就走真大模型：

```bash
cd ai-service
cp .env.example .env
# 编辑 .env，填入你的 Key
# DEEPSEEK_API_KEY=sk-xxxxxxxxxxxxxxxx
```

或者在启动前设环境变量：

```bash
export DEEPSEEK_API_KEY=sk-xxxxxxxxxxxxxxxx
python3 -m uvicorn main:app --host 0.0.0.0 --port 8000
```

验证是否生效：

```bash
curl http://localhost:8000/ai/health
# 有 Key：  {"status":"ok","llmAvailable":true,"model":"deepseek-chat","mode":"大模型在线"}
# 没 Key：  {"status":"ok","llmAvailable":false,"model":"rule-engine","mode":"本地规则兜底"}
```

## 六、两个 AI 能力怎么工作

### 1. 智能套餐推荐

```
员工档案（年龄/性别/岗位/工作性质）
        ↓
后端查数据库拿全部可用套餐（AI 不能凭空编套餐）
        ↓
POST /ai/recommend 把套餐列表 + 员工信息一起交给 Python
        ↓
Python 有 Key → DeepSeek 从候选里选并给理由
      没 Key → 打分择优规则引擎：
               年龄落在区间 +50 / 性别匹配 +30 / 通用 +20 / 不匹配 -100
               年龄差扣分 / 价格除以 1000 扣分
        ↓
后端二次校验：模型返回的套餐编码必须在候选列表里，否则降级走规则
        ↓
返回 套餐 + 理由 + 重点关注项 + 生活建议 + 来源标记（llm / rule）
```

### 2. AI 报告白话解读

```
报告明细（25 项指标，含参考区间与后端判定的状态）
        ↓
POST /ai/interpret
        ↓
有 Key → DeepSeek 按三段式逐项解读
没 Key → 规则引擎关键词字典（血压 / 血糖 / 血脂 / 甘油三酯 / 肝功 / 尿酸 / BMI ...）
        ↓
返回 总体结论 + 逐项【是什么 / 说明什么 / 怎么办】+ 生活方式建议 + 就医提示 + 来源标记
        ↓
结果缓存在 checkup_report.ai_summary，下次打开秒出；可点"重新生成"强制刷新
```

## 七、常见问题

**Q：启动后前端页面能开但数据都是空的？**
A：数据库没导入。跑一遍 `sql/01_schema.sql` 和 `sql/02_data.sql`。

**Q：后端报 `Communications link failure`？**
A：MySQL 没启动，或 `application-dev.yml` 里的密码不对。

**Q：页面一直在转圈，接口 401？**
A：Token 过期（默认 120 分钟）。重新登录即可。前端在收到 401 时会自动跳登录页。

**Q：AI 接口返回 `source: "rule"` 而不是 `"llm"`？**
A：没配 `DEEPSEEK_API_KEY`，或者 Key 无效 / 余额不足。规则引擎兜底是设计好的行为，不是 bug。

**Q：端口被占用？**
A：`bash scripts/stop-all.sh` 全部停掉，或手动 `lsof -ti:8080 | xargs kill -9`。注意 pkill 之后端口有时要等 3~4 秒才真正释放。

**Q：Maven 离线打包失败？**
A：`mvn -o` 离线模式下 surefire 插件可能缺依赖，加 `-DskipTests` 即可。

## 八、已知的可扩展点（诚实清单）

评审被问"这个系统有什么不足"时可以直接用：

- 部门管理还没做独立接口，前端部门下拉是硬编码的 5 个部门。
- 没有对接真实医院 / 体检机构的 HIS 系统，报告录入是手工或脚本导入。
- 规则引擎覆盖的体检指标还不够全，未命中字典的项目只会给通用建议。
- 权限已做到「角色级 + 按钮级 + 接口级 + 数据级」三层控制（详见 [docs/权限设计.md](docs/权限设计.md)），但还没有更细的按部门/按数据行的授权模型，也没有操作审计日志。
- 没有做数据导出、打印、PDF 报告生成。
- 单机部署，没有做集群与负载均衡。

## 九、文档

| 文档 | 说明 |
| --- | --- |
| [接口契约](docs/接口契约.md) | 三人协作的唯一约定：端口、统一响应、JWT、全部接口清单、字段结构 |
| [权限设计](docs/权限设计.md) | 系统管理员 / 医生 / 员工 三类角色的权限矩阵与实现方式 |
| [三人分工开发指南](docs/智康云_三人分工开发指南.md) | 施工图级别：每个文件的用处 + 完整代码 + 为什么这么写，含踩坑记录与评审话术 |
