# ---------- build ----------
FROM gradle:8.7-jdk21-alpine AS build
WORKDIR /src
COPY . .
# кэш для gradle
RUN --mount=type=cache,target=/root/.gradle \
    ( ./gradlew --no-daemon shadowJar || ./gradlew --no-daemon build -x test )

# найдём любой собранный jar (в приоритете fat/ALL) и положим в /src/out/app.jar
RUN set -eux; \
    mkdir -p /src/out; \
    JAR="$(find . -type f \
        \( -path '*/build/libs/*-all.jar' -o -path '*/build/libs/*-shadow.jar' -o -path '*/build/libs/*-fat.jar' -o -path '*/build/libs/*.jar' \) \
        | head -n1)"; \
    [ -n "$JAR" ]; \
    cp "$JAR" /src/out/app.jar

# ---------- runtime ----------
# берём готовый JRE 21 (java уже есть)
FROM eclipse-temurin:21-jre-jammy AS runtime

ARG XRAY_VER=25.10.15

# базовые утилиты + dumb-init + curl/unzip для установки Xray + bash (если entrypoint на bash)
RUN apt-get update && \
    apt-get install -y --no-install-recommends ca-certificates curl unzip dumb-init bash && \
    rm -rf /var/lib/apt/lists/*

# Install Xray
RUN set -eux; \
    curl -fsSL -o /tmp/xray.zip "https://github.com/XTLS/Xray-core/releases/download/v${XRAY_VER}/Xray-linux-64.zip" && \
    unzip /tmp/xray.zip -d /tmp/xray && \
    install -m 0755 /tmp/xray/xray /usr/local/bin/xray && \
    rm -rf /tmp/xray /tmp/xray.zip

RUN mkdir -p /var/log/xray

WORKDIR /app

# копируем собранный jar из build-стейджа
COPY --from=build /src/out/app.jar /app/app.jar

# entrypoint
COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh && mkdir -p /data/xray

ENV CONF_DIR=/data/xray \
    XRAY_BIN=/usr/local/bin/xray \
    HTTP_PORT=8081

EXPOSE 8081 443

# dumb-init будет PID 1 и корректно ловить сигналы
ENTRYPOINT ["/usr/bin/dumb-init","--","/entrypoint.sh"]
