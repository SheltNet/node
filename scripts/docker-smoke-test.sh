#!/usr/bin/env bash
set -euo pipefail

IMAGE="${SMOKE_IMAGE:-shelt-node:smoke}"
TOKEN="smoke-test-token"

CONTAINER=$(docker run -d \
    --network none \
    -e NODE_AGENT_TOKEN="$TOKEN" \
    -e NODE_ID=smoke-test \
    "$IMAGE")

cleanup() {
    docker rm -f "$CONTAINER" >/dev/null 2>&1 || true
}

trap cleanup EXIT

READY=false

for ((i = 0; i < 40; i++)); do
    if docker exec "$CONTAINER" \
        curl -fsS --max-time 2 \
        http://127.0.0.1:8081/api/v1/health
    then
        READY=true
        break
    fi

    sleep 1
done

if [ "$READY" != true ]; then
    docker logs "$CONTAINER"
    exit 1
fi

echo "Health check passed"

docker exec "$CONTAINER" curl -fsS \
    -H "Authorization: Bearer $TOKEN" \
    http://127.0.0.1:8081/api/v1/status

echo "Authenticated API check passed"

docker exec "$CONTAINER" /usr/local/bin/xray -version

echo "Xray binary check passed"
echo "Docker smoke test passed"
