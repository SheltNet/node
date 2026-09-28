#!/bin/sh
set -eu

: "${JAVA_OPTS:=}"
APP_JAR="/app/app.jar"

JAVA_OPTS="${JAVA_OPTS:-} -XX:MaxRAMPercentage=95 -XX:InitialRAMPercentage=10 -XX:+UseContainerSupport"

exec java $JAVA_OPTS -jar "$APP_JAR"
