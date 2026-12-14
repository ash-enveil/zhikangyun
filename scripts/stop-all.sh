#!/bin/bash
# ============================================================
# 智康云 - 一键停止脚本（Mac / Linux）
# 按 PID 文件停止；PID 失效时按端口兜底 kill
# ============================================================
set -u

ROOT="$(cd "$(dirname "$0")/.." && pwd)"
LOGS="$ROOT/scripts/logs"

# 端口与 .env 保持一致，否则会停错进程
# shellcheck source=lib/config.sh
source "$ROOT/scripts/lib/config.sh"
if ! zhikang_load_config "$ROOT"; then
  exit 1
fi

stop_by_pidfile() {
  local name="$1" pidfile="$2" port="$3"
  if [ -f "$pidfile" ]; then
    local pid
    pid=$(cat "$pidfile" 2>/dev/null)
    if [ -n "${pid:-}" ] && kill -0 "$pid" 2>/dev/null; then
      echo "==> 停止 $name (PID=$pid)"
      kill "$pid" 2>/dev/null
      sleep 1
      kill -9 "$pid" 2>/dev/null
      rm -f "$pidfile"
      return 0
    fi
    rm -f "$pidfile"
  fi
  # 兜底：按端口找进程
  if lsof -ti:"$port" >/dev/null 2>&1; then
    echo "==> 按端口 $port 停止 $name"
    lsof -ti:"$port" | xargs kill -9 2>/dev/null
    return 0
  fi
  echo "==> $name 未在运行"
}

stop_by_pidfile "前端(${FRONTEND_PORT})"   "$LOGS/frontend.pid"   "$FRONTEND_PORT"
stop_by_pidfile "后端(${SERVER_PORT})"     "$LOGS/backend.pid"    "$SERVER_PORT"
stop_by_pidfile "AI(${AI_PORT})"           "$LOGS/ai-service.pid" "$AI_PORT"

echo ""
echo "=== 端口状态复查 ==="
for p in "$FRONTEND_PORT" "$SERVER_PORT" "$AI_PORT"; do
  if lsof -ti:$p >/dev/null 2>&1; then echo "  $p 仍被占用"; else echo "  $p 已释放"; fi
done
