# Duyệt đề và kiểm tra luồng chấm

Tiếng Việt | [English](problem-review.en.md)

Khởi động [Judge Server](judge-server.md), [backend](../backend/README.md) và [frontend](../frontend/README.md). Đăng ký hai tài khoản local, một tác giả và một reviewer. Để tạo reviewer đầu tiên trên cơ sở dữ liệu Compose dùng riêng cho phát triển, đăng ký tài khoản `reviewer` rồi chạy từ thư mục gốc.

```bash
docker compose -f infra/compose.yml exec -T postgres psql -U codeforge -d codeforge -v ON_ERROR_STOP=1 -c "UPDATE users SET role = 'PROBLEM_MANAGER' WHERE username = 'reviewer';"
```

Xác nhận kết quả là `UPDATE 1`, rồi đăng nhập lại bằng tài khoản reviewer.

1. Tác giả mở mục bài đã soạn, tạo đề A + B và thêm một sample `2 3` → `5` cùng một test ẩn `10 20` → `30`. Lưu đề và gửi duyệt.
2. Reviewer lọc theo trạng thái chờ duyệt và mở đề. Chọn duyệt. Có thể thử từ chối kèm lý do trước, sau đó sửa và gửi lại bằng tài khoản tác giả.
3. Mở danh sách luyện tập bằng cửa sổ riêng tư. Xác nhận đề đã xuất bản xuất hiện và trang chi tiết chỉ hiện sample.
4. Đăng nhập bằng tài khoản tác giả. Nộp lời giải in tổng hai số và xác nhận `AC`. Nộp lời giải luôn in `5` và xác nhận `WA` ở test ẩn.

## API và xử lý lỗi

| Thao tác | Endpoint |
| --- | --- |
| Tạo bản nháp | `POST /api/problems` |
| Thêm test case | `POST /api/problems/{id}/test-cases` |
| Gửi duyệt | `POST /api/problems/{id}/submit-review` |
| Duyệt hoặc từ chối | `POST /api/problems/{id}/approve` hoặc `POST /api/problems/{id}/reject` với `reviewNote` khi từ chối |
| Trạng thái sync | `GET /api/problems/{id}/test-cases/status` |
| Thử sync lại | `POST /api/problems/{id}/test-cases/sync` |

Problem Manager cần một reviewer khác duyệt đề do mình soạn. Admin có thể duyệt trực tiếp bản nháp của mình. Nếu approve trả `503` do lỗi ghi snapshot, đề giữ trạng thái trước duyệt. Sửa cấu hình lưu trữ rồi bấm duyệt lại. Với sync thủ công, nếu API trả `429`, chờ số giây trong `Retry-After` trước lần thử tiếp theo. Xem [kiến trúc hệ thống](architecture.md) để biết snapshot nào được dùng khi chấm.
