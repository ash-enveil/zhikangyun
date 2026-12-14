#!/bin/bash
# ============================================================
# 智康云 - 一键启动脚本（Mac / Linux）
# 启动顺序：MySQL 检查 -> Python AI 微服务 -> Java 后端 -> 前端
# 端口与数据库连接见项目根目录 .env（模板 .env.example）
# 用法：
#   bash scripts/start-all.sh        # 后台启动三个服务
#   bash scripts/stop-all.sh         # 停止三个服务
# ============================================================
set -u

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
LOGS="$ROOT/scripts/logs"
mkdir -p "$LOGS"

# ---------- 配置加载 ----------
# 唯一配置来源：项目根目录 .env（模板见 .env.example），加载逻辑见 lib/config.sh。
# 已存在的环境变量优先，可临时覆盖：SERVER_PORT=28080 bash scripts/start-all.sh
ENV_FILE="$ROOT/.env"
PRE_DB_PASSWORD="${DB_PASSWORD:-}"
# shellcheck source=lib/config.sh
source "$ROOT/scripts/lib/config.sh"
if ! zhikang_load_config "$ROOT"; then
  exit 1
fi

if [ -z "${DB_PASSWORD:-}" ]; then
  echo "[错误] 未配置数据库密码 DB_PASSWORD" >&2
  echo "       首次使用请执行：cp .env.example .env，再按需修改 .env" >&2
  exit 1
fi
if [ -n "$PRE_DB_PASSWORD" ]; then
  DB_PASSWORD_FROM="环境变量"
else
  DB_PASSWORD_FROM="$ENV_FILE"
fi
MYSQL_PWD_ENV="$DB_PASSWORD"

# 工具路径：优先 PATH，找不到再回退到常见安装位置
MYSQL_BIN="${MYSQL_BIN:-$(command -v mysql || echo /usr/local/mysql/bin/mysql)}"
MVN_BIN="${MVN_BIN:-$(command -v mvn || echo "$HOME/maven/bin/mvn")}"
PY_BIN="${PY_BIN:-python3}"

echo "==> 项目根目录: $ROOT"
if [ -f "$ENV_FILE" ]; then
  echo "==> 配置文件: $ENV_FILE"
else
  echo "==> 配置文件: $ENV_FILE 不存在，仅使用环境变量与默认值"
fi
echo "==> 数据库: ${DB_USER}@${DB_HOST}:${DB_PORT}/${DB_NAME}（密码来源：${DB_PASSWORD_FROM}，不打印明文）"
echo "==> 服务端口: 前端 ${FRONTEND_PORT} / 后端 ${SERVER_PORT} / AI ${AI_PORT}"

# ---------- 1. 检查 MySQL ----------
echo "==> [1/4] 检查 MySQL ..."
# 统一走 .env 里的连接参数，密码通过 MYSQL_PWD 传递，不出现在命令行
mysql_run() {
  MYSQL_PWD="$MYSQL_PWD_ENV" "$MYSQL_BIN" -h "$DB_HOST" -P "$DB_PORT" -u "$DB_USER" "$@"
}

if mysql_run -N -e "SELECT 1" >/dev/null 2>&1; then
  echo "    MySQL 连接正常（${DB_USER}@${DB_HOST}:${DB_PORT}）"
  CNT=$(mysql_run -N -e "SELECT COUNT(*) FROM ${DB_NAME}.employee" 2>/dev/null || echo "0")
  if [ "$CNT" = "0" ] || [ -z "$CNT" ]; then
    echo "    数据库为空，正在导入 SQL ..."
    # 注意：sql/01_schema.sql 内部固定建库 zhikang_cloud，改 DB_NAME 需同步改 SQL
    mysql_run < "$ROOT/sql/01_schema.sql"
    mysql_run < "$ROOT/sql/02_data.sql"
    echo "    SQL 导入完成"
  else
    echo "    已有 $CNT 名员工数据，跳过导入"
  fi
else
  echo "    [错误] 连不上 MySQL（${DB_USER}@${DB_HOST}:${DB_PORT}）" >&2
  echo "           请先启动 MySQL，再核对 .env 里的 DB_HOST/DB_PORT/DB_USER/DB_PASSWORD" >&2
  exit 1
fi

# ---------- 2. 启动 AI 微服务 ----------
echo "==> [2/4] 启动 Python AI 微服务 (${AI_PORT}) ..."
if lsof -ti:"$AI_PORT" >/dev/null 2>&1; then
  echo "    ${AI_PORT} 端口已被占用，跳过（如需重启请先执行 stop-all.sh）"
else
  cd "$ROOT/ai-service" || exit 1
  # 依赖没装就先装（用国内镜像，不加镜像在国内基本连不上，见指南坑 11）
  if ! "$PY_BIN" -c "import fastapi, uvicorn" >/dev/null 2>&1; then
    echo "    缺少 fastapi/uvicorn，先安装依赖（阿里云镜像）..."
    "$PY_BIN" -m pip install -q --no-cache-dir \
      -i https://mirrors.aliyun.com/pypi/simple/ \
      --trusted-host mirrors.aliyun.com \
      -r requirements.txt \
      || echo "    [警告] 依赖安装失败。若报 pydantic 编译错误，说明你的 Python 太新，请用 3.9~3.12"
  fi
  nohup "$PY_BIN" -m uvicorn main:app --host 0.0.0.0 --port "$AI_PORT" > "$LOGS/ai-service.log" 2>&1 &
  echo $! > "$LOGS/ai-service.pid"
  echo "    已启动，PID=$(cat "$LOGS/ai-service.pid")，日志 logs/ai-service.log"
fi

# ---------- 3. 启动 Java 后端 ----------
echo "==> [3/4] 启动 Java 后端 (${SERVER_PORT}) ..."
if lsof -ti:"$SERVER_PORT" >/dev/null 2>&1; then
  echo "    ${SERVER_PORT} 端口已被占用，跳过"
else
  cd "$ROOT/backend" || exit 1
  if [ ! -f target/zhikang-backend-1.0.0.jar ]; then
    echo "    未找到 jar，开始 Maven 打包（首次需要几分钟）..."
    "$MVN_BIN" -B -q -o -DskipTests package || "$MVN_BIN" -B -DskipTests package
  fi
  # DB_* / AI_BASE_URL / SERVER_PORT 已导出到环境，Spring 的 ${VAR:default} 会直接读取
  nohup java -jar target/zhikang-backend-1.0.0.jar --server.port="$SERVER_PORT" > "$LOGS/backend.log" 2>&1 &
  echo $! > "$LOGS/backend.pid"
  echo "    已启动，PID=$(cat "$LOGS/backend.pid")，日志 logs/backend.log"
fi

# ---------- 4. 启动前端 ----------
echo "==> [4/4] 启动前端 (${FRONTEND_PORT}) ..."
if lsof -ti:"$FRONTEND_PORT" >/dev/null 2>&1; then
  echo "    ${FRONTEND_PORT} 端口已被占用，跳过"
else
  cd "$ROOT/frontend" || exit 1
  if [ ! -d node_modules ]; then
    echo "    未安装依赖，正在 npm install ..."
    npm install
  fi
  # vite.config.js 读取这两个变量：端口与后端代理地址
  export FRONTEND_PORT
  export VITE_API_TARGET="http://localhost:${SERVER_PORT}"
  nohup npm run dev > "$LOGS/frontend.log" 2>&1 &
  echo $! > "$LOGS/frontend.pid"
  echo "    已启动，PID=$(cat "$LOGS/frontend.pid")，日志 logs/frontend.log"
fi

# ---------- 等待健康检查 ----------
echo "==> 等待服务就绪 ..."
for i in $(seq 1 40); do
  AI_OK=$(curl -s -m 1 "http://localhost:${AI_PORT}/ai/health" >/dev/null 2>&1 && echo 1 || echo 0)
  BE_OK=$(curl -s -m 1 "http://localhost:${SERVER_PORT}/api/common/health" >/dev/null 2>&1 && echo 1 || echo 0)
  FE_OK=$(curl -s -m 1 "http://localhost:${FRONTEND_PORT}/" >/dev/null 2>&1 && echo 1 || echo 0)
  if [ "$AI_OK" = "1" ] && [ "$BE_OK" = "1" ] && [ "$FE_OK" = "1" ]; then
    break
  fi
  sleep 1
done

echo ""
echo "============================================================"
echo " 智康云启动完成"
echo "   前端界面   http://localhost:${FRONTEND_PORT}"
echo "   后端接口   http://localhost:${SERVER_PORT}"
echo "   AI 微服务  http://localhost:${AI_PORT}/docs"
echo ""
echo "   演示账号   admin / doctor / employee   密码均为 123456"
echo "============================================================"
echo ""
echo "  健康检查："
echo -n "   AI 微服务 : "; curl -s -m 2 "http://localhost:${AI_PORT}/ai/health" || echo "(未就绪)"
echo ""
echo -n "   后端      : "; curl -s -m 2 "http://localhost:${SERVER_PORT}/api/common/health" || echo "(未就绪)"
echo ""
