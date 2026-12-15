# Kho đề riêng của tác giả

## Soạn và chạy thử

Gửi `POST /api/problems` với JWT của tác giả. Ví dụ tạo đề có một testcase mẫu

```json
{
  "title": "Tổng hai số",
  "slug": "tong-hai-so-k19",
  "description": "Đọc hai số nguyên a, b và in ra tổng.",
  "visibility": "PRIVATE",
  "testCases": [
    {"input": "1 2\n", "expectedOutput": "3\n", "isSample": true}
  ]
}
```

Nếu bỏ qua `visibility`, hệ thống dùng `PUBLIC` và vẫn tạo bản nháp cần duyệt. Migration V28 giữ nguyên trạng thái các đề cũ và đặt phạm vi của chúng là `PUBLIC`. Slug phải duy nhất trên toàn hệ thống. Phạm vi được cố định khi tạo đề.

- `GET /api/problems/me/authored?visibility=PRIVATE&page=0&size=20` trả các đề riêng của người đăng nhập. Có thể lọc thêm theo `status=READY`.
- `GET /api/problems/{id}/authoring` trả thông tin soạn thảo. Dùng `PUT /api/problems/{id}` để cập nhật đề ở trạng thái `DRAFT` và các API `/api/problems/{id}/test-cases` để quản lý testcase.
- `POST /api/problems/{id}/run` chạy thử với dữ liệu nhập của tác giả. Thao tác này không tạo submission và không tính vào thống kê.

Quyền quản lý đề toàn hệ thống không cấp quyền truy cập đề riêng của người khác. Đề riêng không xuất hiện trong danh sách đề chung, kể cả với quản trị viên.

## Chuẩn bị đề và tạo bản sao công khai

| Thao tác của tác giả | Kết quả |
|---|---|
| `POST /api/problems/{id}/ready` | Yêu cầu bản nháp có ít nhất một testcase. Đồng bộ thành công trả 204 và chuyển sang `READY`. Lỗi ghi storage trả 503 và giữ `DRAFT`. |
| `POST /api/problems/{id}/reopen-draft` | Chuyển từ `READY` về `DRAFT` để chỉnh sửa. Gọi lại `/ready` khi hoàn tất. |
| `POST /api/problems/{id}/public-draft` với `{"slug":"tong-hai-so-cong-khai"}` | Sao chép đề `READY`, cấu hình SPJ, tag và toàn bộ testcase sang một bản nháp `PUBLIC` có ID mới. Bản gốc tiếp tục là `PRIVATE` và `READY`. |
| `DELETE /api/problems/{id}` | Xóa đề riêng của chính mình nếu đề chưa có bài nộp. |

Bản sao công khai nằm trong phạm vi quản lý của người duyệt ngay khi tạo. Kiểm tra lại nội dung và testcase, sau đó gửi `POST /api/problems/{id-moi}/submit-review` theo [quy trình duyệt đề](problem-review.md).

Từ Phase 2B, tác giả có thể giao đề riêng đã sẵn sàng qua [bài tập trong lớp](assignments.md). API nộp tự do `POST /api/submissions` từ chối mọi đề riêng.
