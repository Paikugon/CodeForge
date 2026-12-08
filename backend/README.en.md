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

If PostgreSQL is installed on Windows, use this setup for a backend running in WSL2. In `backend/.env`, set `DB_NAME`, `DB_USERNAME`, and `DB_PASSWORD` for the Windows database. Set `DB_PORT=5432` if PostgreSQL uses the default port. Set `JWT_SECRET` and point `JUDGE_STORAGE_PATH` to the host directory mounted at `/test_case`.

Run this from `backend/` in WSL2.

```bash
./start-dev.sh
```

The script uses the WSL default gateway as `DB_HOST` and reads `JUDGE_SERVER_TOKEN` from `~/projects/OnlineJudgeDeploy/.env`. If running Maven directly returns `Connection to localhost:5432 refused`, check the `DB_HOST` passed to the backend. If it uses `localhost`, run the script to use the WSL gateway. This error occurs during connection, before Flyway validates migrations.

For the bundled Compose database on the same host as the backend, keep `DB_HOST=127.0.0.1` and `DB_PORT=5433` and use the Maven command above.
