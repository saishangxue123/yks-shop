#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
JAVA_HOME="${JAVA_HOME_OVERRIDE:-/opt/homebrew/opt/openjdk}"
if [[ ! -x "$JAVA_HOME/bin/java" ]]; then
  echo "需要 JDK 17 或更高版本。当前机器可以用: brew install openjdk"
  exit 1
fi
export JAVA_HOME
export PATH="$JAVA_HOME/bin:$PATH"

cd "$ROOT/backend"
mvn -q spring-boot:run &
BACK_PID=$!

cd "$ROOT/admin-web"
if [[ ! -d node_modules ]]; then npm install; fi
npm run dev &
ADMIN_PID=$!

cd "$ROOT/mall-web"
if [[ ! -d node_modules ]]; then npm install; fi
npm run dev &
MALL_PID=$!

cleanup() {
  kill "$BACK_PID" "$ADMIN_PID" "$MALL_PID" 2>/dev/null || true
}
trap cleanup EXIT INT TERM

echo "运营平台 http://localhost:5173"
echo "商城     http://localhost:5174"
echo "接口     http://localhost:8080"
wait
