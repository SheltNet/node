#!/usr/bin/env bash
set -euo pipefail

: "${CONF_DIR:=/data/xray}"
: "${XRAY_BIN:=/usr/local/bin/xray}"
: "${HTTP_PORT:=8081}"
: "${NODE_AGENT_TOKEN:?NODE_AGENT_TOKEN is required}"
: "${NODE_ID:=node-unknown}"

mkdir -p "$CONF_DIR/config.d"

# Бутстрап минимального конфига, если current.json отсутствует
if [ ! -e "$CONF_DIR/current.json" ]; then
  echo '{ "inbounds":[], "outbounds":[{"protocol":"freedom"}] }' > "$CONF_DIR/config.d/bootstrap.json"
  ln -sf ./config.d/bootstrap.json "$CONF_DIR/current.json" || echo "$CONF_DIR/config.d/bootstrap.json" > "$CONF_DIR/current.json"
fi

# Запускаем Xray один раз как child
"$XRAY_BIN" -config "$CONF_DIR/current.json" >/dev/stdout 2>&1 &
echo $! > /tmp/xray.pid

# Указываем агенту, где лежит конфиг
export XRAY_CONFIG_PATH="$CONF_DIR/current.json"

# Ищем jar агента
AGENT_JAR=$(ls /app/*-all.jar 2>/dev/null | head -n1 || ls /app/*.jar 2>/dev/null | head -n1)
[ -n "$AGENT_JAR" ] || { echo "[entrypoint] ERROR: no agent jar in /app"; exit 1; }

exec /usr/bin/dumb-init -- java -jar "$AGENT_JAR"
