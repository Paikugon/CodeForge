# Run the CodeForge backend

[Tiếng Việt](README.md) | English

You need Java 21, Docker Compose, and a [running Judge Server](../docs/judge-server.en.md).

Start PostgreSQL from the repository root and check that the container becomes healthy.

```bash
docker compose -f infra/compose.yml up -d
docker compose -f infra/compose.yml ps
cd backend
cp .env.example .env
openssl rand -base64 32
```

Paste the OpenSSL output into `JWT_SECRET` in `.env`. Set `JUDGE_SERVER_TOKEN` to the original Judge Server token and `JUDGE_STORAGE_PATH` to the absolute host directory mounted at `/test_case`. The backend needs write access and the Judge Server needs read access.

```bash
set -a
source ./.env
set +a
./mvnw spring-boot:run
```

The API listens on port `8081`. Flyway applies migrations at startup. Continue with the [frontend](../frontend/README.en.md) and the [problem review smoke test](../docs/problem-review.en.md).

### PostgreSQL on Windows with the backend in WSL2

For PostgreSQL installed on Windows, set your database host, port, and credentials in `.env` and follow the commands above. The `start-dev.sh` script targets a WSL2 setup that uses the default gateway and loads the judge token from `~/projects/OnlineJudgeDeploy/.env`. For the bundled Compose database, use the Maven command above to keep `DB_HOST=127.0.0.1`.
