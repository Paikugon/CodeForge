# CodeForge

Tiếng Việt | [English](README.en.md)

CodeForge là đồ án xây dựng hệ thống Online Judge để luyện tập lập trình và chấm bài tự động. Dự án gồm frontend React và TypeScript, API Spring Boot trên Java 21, PostgreSQL và Judge Server/Judger của QingDaoU để chạy mã nguồn trong sandbox.

## Chạy nhanh

1. Khởi động [Judge Server](docs/judge-server.md).
2. Khởi động PostgreSQL, thiết lập biến môi trường và chạy [backend](backend/README.md) trên cổng 8081.
3. Khởi động [frontend](frontend/README.md) và mở địa chỉ Vite hiển thị, thường là `http://localhost:5173`.

Xem [kiến trúc hệ thống](docs/architecture.md) để hiểu luồng chấm bài và snapshot.

## Soạn bài tập

Đăng nhập để tạo bản nháp, thêm test case và gửi duyệt. Bài đã xuất bản sẽ xuất hiện trong danh sách luyện tập. Xem [quy trình duyệt và API](docs/problem-review.md).

## Nguồn và lời cảm ơn

CodeForge tích hợp các thành phần mã nguồn mở của **QingDaoU OnlineJudge**:

- [QingDaoU/OnlineJudge](https://github.com/QingDaoU/OnlineJudge): dự án OnlineJudge gốc và hệ sinh thái chấm bài mà CodeForge sử dụng.
- [QingDaoU/JudgeServer](https://github.com/QingDaoU/JudgeServer): dịch vụ HTTP bao bọc bộ chấm.
- [QingDaoU/Judger](https://github.com/QingDaoU/Judger): bộ thực thi và sandbox.
- [QingDaoU/OnlineJudgeDeploy](https://github.com/QingDaoU/OnlineJudgeDeploy): cấu hình Docker làm cơ sở cho repository triển khai riêng của dự án.

Cảm ơn QingDaoU đã phát triển và chia sẻ các thành phần chấm bài mã nguồn mở. Cấu hình Judge Server được điều chỉnh từ cấu hình triển khai của QingDaoU để phục vụ dự án.

Khi sử dụng hoặc phân phối lại các thành phần upstream, tham khảo giấy phép và thông báo bản quyền trong từng repository tương ứng.
