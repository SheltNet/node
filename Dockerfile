# ---------- build ----------
FROM gradle:8.14-jdk21-alpine AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.gradle ./gradlew --no-daemon buildFatJar
RUN mkdir -p /src/out && cp build/libs/*-all.jar /src/out/app.jar

# ---------- runtime ----------
FROM eclipse-temurin:21-jre-alpine AS runtime

ENV XRAY_VER=26.6.27 \
    CONF_DIR=/data/xray \
    XRAY_BIN=/usr/local/bin/xray \
    PORT=8081

RUN apk add --no-cache ca-certificates curl unzip dumb-init nginx nginx-mod-stream gettext openssl certbot

RUN set -eux; \
    curl -fsSL -o /tmp/xray.zip "https://github.com/XTLS/Xray-core/releases/download/v${XRAY_VER}/Xray-linux-64.zip"; \
    unzip /tmp/xray.zip -d /tmp/xray; \
    install -m 0755 /tmp/xray/xray /usr/local/bin/xray; \
    rm -rf /tmp/xray /tmp/xray.zip; \
    mkdir -p /var/log/xray /etc/letsencrypt /var/www/certbot

WORKDIR /app
COPY --from=build /src/out/app.jar /app/app.jar
COPY entrypoint.sh /entrypoint.sh
COPY deploy/nginx.conf.template /opt/shelt-node/deploy/nginx.conf.template
COPY deploy/framevault /usr/share/nginx/html/framevault
COPY deploy/nginx-entrypoint.sh /nginx-entrypoint.sh

RUN chmod +x /entrypoint.sh /nginx-entrypoint.sh && mkdir -p /data/xray

EXPOSE 8081 443 80 7654 45021
ENTRYPOINT ["/usr/bin/dumb-init","--","/entrypoint.sh"]
