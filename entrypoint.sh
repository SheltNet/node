#!/usr/bin/env bash
set -Eeuo pipefail
trap 'echo "[entrypoint] FAIL line $LINENO code $?" >&2' ERR
set -x

: "${CONF_DIR:=/data/xray}"
: "${XRAY_BIN:=/usr/local/bin/xray}"
: "${HTTP_PORT:=8081}"
: "${NODE_AGENT_TOKEN:?NODE_AGENT_TOKEN is required}"
: "${NODE_ID:=node-unknown}"
: "${LISTEN_HOST:=0.0.0.0}"

mkdir -p "$CONF_DIR/config.d"

if [ ! -e "$CONF_DIR/config.json" ]; then
  echo '{ "inbounds":[], "outbounds":[{"protocol":"freedom"}] }' > "$CONF_DIR/config.d/bootstrap.json"
  cp "$CONF_DIR/config.d/bootstrap.json" "$CONF_DIR/config.json"
fi

# Запускаем Xray в фоне
"$XRAY_BIN" -config "$CONF_DIR/config.json" >/dev/stdout 2>&1 &
echo $! > /tmp/xray.pid

export XRAY_CONFIG_PATH="$CONF_DIR/config.json"

#AGENT_JAR=$(ls /app/*-all.jar 2>/dev/null | head -n1 || ls /app/*.jar 2>/dev/null | head -n1)
AGENT_JAR=/app/app.jar
[ -n "$AGENT_JAR" ] || { echo "[entrypoint] ERROR: no agent jar in /app"; exit 1; }

exec /usr/bin/dumb-init -- java -jar "$AGENT_JAR"
