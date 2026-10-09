# ---------- build ----------
FROM gradle:8.14-jdk21-alpine AS build
WORKDIR /src
COPY . .
# gradle cache
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew --no-daemon buildFatJar

RUN mkdir -p /src/out && \
    cp build/libs/*-all.jar /src/out/app.jar

# ---------- runtime ----------
FROM eclipse-temurin:21-jre-alpine AS runtime

ENV XRAY_VER=26.6.27\
    CONF_DIR=/data/xray \
    XRAY_BIN=/usr/local/bin/xray \
    PORT=8081

# base utilities + dumb-init + curl/unzip for Xray installation + bash (if we have bash entrypoint)
RUN apk add --no-cache ca-certificates curl unzip dumb-init

# install Xray
RUN set -eux; \
    curl -fsSL -o /tmp/xray.zip "https://github.com/XTLS/Xray-core/releases/download/v${XRAY_VER}/Xray-linux-64.zip"; \
    unzip /tmp/xray.zip -d /tmp/xray; \
    install -m 0755 /tmp/xray/xray /usr/local/bin/xray; \
    rm -rf /tmp/xray /tmp/xray.zip; \
    mkdir -p /var/log/xray

WORKDIR /app
# copy the assembled jar from the build stage
COPY --from=build /src/out/app.jar /app/app.jar

# entrypoint
COPY entrypoint.sh /entrypoint.sh

RUN chmod +x /entrypoint.sh && mkdir -p /data/xray

EXPOSE $PORT 443

# dumb-init will be PID 1 and correctly catch signals
ENTRYPOINT ["/usr/bin/dumb-init","--","/entrypoint.sh"]
