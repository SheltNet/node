FROM gradle:8.9-jdk21-alpine AS build
WORKDIR /src
COPY . .
RUN gradle installDist --no-daemon

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache bash curl jq
WORKDIR /app
COPY --from=build /src/build/install/node-agent /app/node-agent
EXPOSE 8081
ENTRYPOINT ["/app/node-agent/bin/node-agent"]
