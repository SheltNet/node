#!/bin/sh
set -eu

: "${CONF_DIR:=/data/xray}"
: "${XRAY_BIN:=/usr/local/bin/xray}"
: "${HTTP_PORT:=8081}"
: "${JAVA_OPTS:=}"
APP_JAR="/app/app.jar"

xr_pid=""

cleanup() {
  if [ -n "$xr_pid" ] && kill -0 "$xr_pid" 2>/dev/null; then
    kill "$xr_pid"
    wait "$xr_pid" || true
  fi
}
trap cleanup INT TERM EXIT

# Launching xray if config and bin exists
if [ -x "$XRAY_BIN" ] && [ -f "$CONF_DIR/config.json" ]; then
  "$XRAY_BIN" -c "$CONF_DIR/config.json" &
  xr_pid=$!
fi

# JVM flags for containers
JAVA_OPTS="${JAVA_OPTS:-} -XX:MaxRAMPercentage=95 -XX:InitialRAMPercentage=10 -XX:+UseContainerSupport"

exec java "$JAVA_OPTS" -jar "$APP_JAR"
