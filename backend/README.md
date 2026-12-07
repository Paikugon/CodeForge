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

Nếu dùng PostgreSQL cài trên Windows, điền host, port và thông tin đăng nhập thực tế trong `.env` rồi dùng các lệnh trên. Script `start-dev.sh` phục vụ riêng cấu hình WSL2 dùng gateway mặc định và đọc token từ `~/projects/OnlineJudgeDeploy/.env`. Với PostgreSQL từ Compose, dùng lệnh Maven ở trên để giữ `DB_HOST=127.0.0.1`.
