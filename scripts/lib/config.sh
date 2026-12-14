#!/bin/bash
# ============================================================
# 智康云 - 配置加载（start-all.sh / stop-all.sh 共用）
# 唯一配置来源：项目根目录 .env（模板 .env.example）
# 用法：zhikang_load_config <项目根目录>
# 导入后可用：DB_HOST DB_PORT DB_NAME DB_USER DB_PASSWORD
#             SERVER_PORT AI_PORT FRONTEND_PORT AI_BASE_URL
# 规则：已存在的环境变量优先，便于临时覆盖
#       例如 SERVER_PORT=28080 bash scripts/start-all.sh
# ============================================================

zhikang_is_port() {
  case "$1" in ''|*[!0-9]*) return 1 ;; esac
  [ "$1" -ge 1 ] && [ "$1" -le 65535 ]
}

zhikang_load_config() {
  local root="${1:-.}"
  local env_file="$root/.env"
  local line key val

  if [ -f "$env_file" ]; then
    while IFS= read -r line || [ -n "$line" ]; do
      line="${line%$'\r'}"
      case "$line" in ''|\#*) continue ;; esac
      line="${line#export }"
      key="${line%%=*}"
      val="${line#*=}"
      key="$(printf '%s' "$key" | tr -d '[:space:]')"
      case "$key" in [A-Za-z_][A-Za-z0-9_]*) ;; *) continue ;; esac
      case "$val" in
        \"*\") val="${val#\"}"; val="${val%\"}" ;;
        \'*\') val="${val#\'}"; val="${val%\'}" ;;
      esac
      # 已存在的环境变量优先，不被 .env 覆盖
      if [ -z "${!key:-}" ]; then
        export "$key=$val"
      fi
    done < "$env_file"
  fi

  export DB_HOST="${DB_HOST:-localhost}"
  export DB_PORT="${DB_PORT:-3306}"
  export DB_NAME="${DB_NAME:-zhikang_cloud}"
  export DB_USER="${DB_USER:-root}"
  export SERVER_PORT="${SERVER_PORT:-8080}"
  export AI_PORT="${AI_PORT:-8000}"
  export FRONTEND_PORT="${FRONTEND_PORT:-5173}"
  export AI_BASE_URL="${AI_BASE_URL:-http://localhost:${AI_PORT}}"

  local name
  for name in DB_PORT SERVER_PORT AI_PORT FRONTEND_PORT; do
    if ! zhikang_is_port "${!name}"; then
      echo "[错误] $name=${!name} 不是合法端口（应为 1-65535 的数字）" >&2
      return 1
    fi
  done
  return 0
}
