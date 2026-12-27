# SheltNet Node

A Kotlin-based node agent for managing Xray instances
within the SheltNet infrastructure.

## Features

- Xray lifecycle management
- Configuration validation, deployment and rollback
- Configuration version history
- Traffic statistics
- Health monitoring and uptime tracking
- Bearer token authentication

## Requirements

- Docker
- JDK 21 (for local development)

## Getting started

```bash
cp .env.example .env
```

Set `NODE_AGENT_TOKEN` in `.env`.

```bash
docker compose pull
docker compose up -d --wait
```

Check the agent health:

```bash
curl -fsS http://localhost:8081/api/v1/health
```

## Building locally

```bash
docker build -t shelt-node:local .
IMAGE=shelt-node:local docker compose up -d --wait
```

Check the agent health:

```bash
curl -fsS http://localhost:8081/api/v1/health
```

The agent can start without an Xray configuration.
Xray startup is skipped until a configuration is provided.

## Configuration

See [.env.example](.env.example) for available settings.

The node agent API must not be exposed directly
to the public Internet.

## Development

```bash
./gradlew build
./gradlew buildFatJar
```

## License

[SheltNet Personal Use License 1.0](LICENSE).
