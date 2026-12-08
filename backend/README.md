# Chạy backend CodeForge

Tiếng Việt | [English](README.en.md)

Cần Java 21, Docker Compose và một [Judge Server đang chạy](../docs/judge-server.md).

Từ thư mục gốc, khởi động PostgreSQL và kiểm tra container đã healthy.

```bash
docker compose -f infra/compose.yml up -d
docker compose -f infra/compose.yml ps
cd backend
cp .env.example .env
openssl rand -base64 32
```

Dán kết quả OpenSSL vào `JWT_SECRET` trong `.env`. Điền token gốc của Judge Server vào `JUDGE_SERVER_TOKEN` và đặt `JUDGE_STORAGE_PATH` thành đường dẫn tuyệt đối trên host được mount vào `/test_case`. Backend cần quyền ghi và Judge Server cần quyền đọc thư mục này.

```bash
set -a
source ./.env
set +a
./mvnw spring-boot:run
```

API lắng nghe trên cổng `8081`. Flyway áp dụng migration khi khởi động. Tiếp tục với [frontend](../frontend/README.md) và [kiểm tra luồng duyệt đề](../docs/problem-review.md).

### PostgreSQL trên Windows, backend trong WSL2

Nếu đã cài PostgreSQL trên Windows, dùng cấu hình sau cho backend chạy trong WSL2. Trong `backend/.env`, điền `DB_NAME`, `DB_USERNAME` và `DB_PASSWORD` của database Windows. Đặt `DB_PORT=5432` nếu PostgreSQL dùng cổng mặc định. Điền `JWT_SECRET` và đặt `JUDGE_STORAGE_PATH` trùng với thư mục được mount vào `/test_case`.

Chạy từ thư mục `backend/` trong WSL2.

```bash
./start-dev.sh
```

Script dùng gateway mặc định của WSL làm `DB_HOST` và đọc `JUDGE_SERVER_TOKEN` từ `~/projects/OnlineJudgeDeploy/.env`. Nếu chạy Maven trực tiếp và gặp `Connection to localhost:5432 refused`, kiểm tra `DB_HOST` mà backend nhận được. Nếu nó đang dùng `localhost`, hãy chạy qua script để dùng gateway WSL. Lỗi này xảy ra ở bước kết nối, trước khi Flyway kiểm tra migration.

Nếu dùng PostgreSQL từ Compose trên cùng máy với backend, giữ `DB_HOST=127.0.0.1`, `DB_PORT=5433` và dùng lệnh Maven ở phần trên.
