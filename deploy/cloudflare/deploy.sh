#!/usr/bin/env bash
# 一键发布：构建前端(可选) -> 确保本地后端隧道 -> 更新 Worker 的 API_ORIGIN -> 部署到 fanghu.775491549x.workers.dev
# 用法：./deploy.sh          只刷新隧道地址并部署
#       ./deploy.sh --build  重新构建前端后部署
set -euo pipefail
cd "$(dirname "$0")"

LOG=/tmp/fanghu-tunnel.log
PATTERN='https://[a-z0-9-]+\.trycloudflare\.com'

if [[ "${1:-}" == "--build" ]]; then
  echo "==> 构建前端"
  (cd ../../frontend && pnpm run build:antd)
fi

URL=""
if pgrep -f "cloudflared tunnel --url" >/dev/null 2>&1; then
  URL=$(grep -Eo "$PATTERN" "$LOG" 2>/dev/null | head -1 || true)
fi

if [[ -z "$URL" ]]; then
  echo "==> 启动 cloudflared 隧道 -> localhost:8080"
  nohup cloudflared tunnel --url http://127.0.0.1:8080 --no-autoupdate > "$LOG" 2>&1 &
  for _ in $(seq 1 30); do
    sleep 1
    URL=$(grep -Eo "$PATTERN" "$LOG" 2>/dev/null | head -1 || true)
    [[ -n "$URL" ]] && break
  done
fi

if [[ -z "$URL" ]]; then
  echo "隧道启动失败，请查看 $LOG" >&2
  exit 1
fi
echo "==> 隧道地址：$URL"

python3 - "$URL" <<'PY'
import re, sys
path = 'wrangler.jsonc'
url = sys.argv[1]
src = open(path).read()
new = re.sub(r'"API_ORIGIN":\s*"[^"]*"', f'"API_ORIGIN": "{url}"', src)
open(path, 'w').write(new)
PY

echo "==> 部署 Worker"
npx -y wrangler@4 deploy

echo "==> 完成：https://fanghu.775491549x.workers.dev"
