FROM gradle:8.14-jdk21-alpine AS build
WORKDIR /src
COPY . .
# gradle cache
RUN --mount=type=cache,target=/root/.gradle \
    ( ./gradlew --no-daemon shadowJar || ./gradlew --no-daemon build -x test )

# search any assembled jar (prioritizing fat/ALL) and place it in /src/out/app.jar
RUN set -eux; \
    mkdir -p /src/out; \
    JAR="$(find . -type f \
        \( -path '*/build/libs/*-all.jar' -o -path '*/build/libs/*-shadow.jar' -o -path '*/build/libs/*-fat.jar' -o -path '*/build/libs/*.jar' \) \
        | head -n1)"; \
    [ -n "$JAR" ]; \
    cp "$JAR" /src/out/app.jar

FROM eclipse-temurin:21-jre-jammy AS runtime

ENV XRAY_VER=25.10.15

# base utilities + dumb-init + curl/unzip for Xray installation + bash (if we have bash entrypoint)
RUN apt-get update && \
    apt-get install -y --no-install-recommends ca-certificates curl unzip dumb-init bash && \
    rm -rf /var/lib/apt/lists/*

# install Xray
RUN set -eux; \
    curl -fsSL -o /tmp/xray.zip "https://github.com/XTLS/Xray-core/releases/download/v${XRAY_VER}/Xray-linux-64.zip" && \
    unzip /tmp/xray.zip -d /tmp/xray && \
    install -m 0755 /tmp/xray/xray /usr/local/bin/xray && \
    rm -rf /tmp/xray /tmp/xray.zip

RUN mkdir -p /var/log/xray

WORKDIR /app

# copy the assembled jar from the build stage
COPY --from=build /src/out/app.jar /app/app.jar

# entrypoint
COPY entrypoint.sh /entrypoint.sh
RUN chmod +x /entrypoint.sh && mkdir -p /data/xray

ENV CONF_DIR=/data/xray \
    XRAY_BIN=/usr/local/bin/xray \
    HTTP_PORT=8081

EXPOSE $HTTP_PORT 443

# dumb-init will be PID 1 and correctly catch signals
ENTRYPOINT ["/usr/bin/dumb-init","--","/entrypoint.sh"]
