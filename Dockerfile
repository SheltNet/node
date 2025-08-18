# ---------- build ----------
FROM gradle:8.7-jdk21-alpine AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.gradle (./gradlew shadowJar || ./gradlew build -x test)

# ---------- runtime ----------
FROM debian:bookworm-slim
ARG XRAY_VER=1.8.23
RUN apt-get update && apt-get install -y --no-install-recommends ca-certificates curl dumb-init unzip && rm -rf /var/lib/apt/lists/*

# Install Xray
RUN curl -fsSL -o /tmp/xray.zip https://github.com/XTLS/Xray-core/releases/download/v${XRAY_VER}/Xray-linux-64.zip \
 && unzip /tmp/xray.zip -d /tmp/xray \
 && install -m 0755 /tmp/xray/xray /usr/local/bin/xray \
 && rm -rf /tmp/xray /tmp/xray.zip

WORKDIR /app
COPY --from=build /src/**/build/libs/*.jar app.jar

COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh && mkdir -p /data/xray # && useradd -m -u 10001 agent && mkdir -p /data/xray && chown -R agent:agent /data
#USER agent
#USER 1000

ENV CONF_DIR=/data/xray \
    XRAY_BIN=/usr/local/bin/xray \
    HTTP_PORT=8081

EXPOSE 8081 443
ENTRYPOINT ["/entrypoint.sh"]
