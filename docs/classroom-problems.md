# Đề thuộc lớp và đề kho chung

`visibility` là thuộc tính của lớp. Nó điều khiển việc tìm lớp và xem thông tin cơ bản. Kể cả khi lớp là `PUBLIC`, đề nội bộ vẫn chỉ được giao trong chính lớp đó.

## Tạo và tìm đề

Chủ lớp hoặc giáo viên gửi `POST /api/problems` với JWT và ID lớp.

```json
{
  "classroomId": 12,
  "title": "Tổng hai số",
  "slug": "tong-hai-so-k19",
  "description": "Đọc hai số nguyên a, b và in ra tổng.",
  "testCases": [
    {"input": "1 2\n", "expectedOutput": "3\n", "isSample": true}
  ]
}
```

- Bỏ qua `classroomId` để tạo bản nháp cho kho chung theo [quy trình duyệt đề](problem-review.md). Slug phải duy nhất toàn hệ thống.
- `GET /api/problems/me/authored` trả đề do người dùng tạo cho kho chung. Thêm `?classroomId=12` để lọc các đề do mình tạo trong lớp 12.
- `GET /api/classrooms/12/problems?status=READY` trả danh sách đề sẵn sàng của lớp cho chủ lớp và giáo viên, bao gồm cả đề do giáo viên khác tạo.
- `GET /api/problems/{id}/authoring` trả nội dung soạn thảo. Dùng `PUT /api/problems/{id}` để chỉnh sửa bản nháp và `/api/problems/{id}/test-cases` để quản lý testcase. Không thể đổi lớp của đề.
- `POST /api/problems/{id}/ready` đồng bộ testcase trước khi chuyển từ `DRAFT` sang `READY`. Cần ít nhất một testcase. Nếu ghi storage thất bại, đề vẫn ở `DRAFT`.
- `POST /api/problems/{id}/reopen-draft` đưa đề chưa sử dụng về nháp để chỉnh sửa.
- `POST /api/problems/{id}/public-draft` với `{"slug":"tong-hai-so-cong-khai"}` tạo bản sao độc lập để gửi duyệt, gồm cả cấu hình SPJ và testcase. Đề gốc vẫn thuộc lớp.

Học viên xem đề qua [bài tập được giao](assignments.md). Việc giao đề kho chung cho lớp giữ nguyên ID và nguồn của đề.

## Migration

V27 tạo lớp, V28 thêm `problems.classroom_id`, V29 tạo bài tập và V30 thêm ngữ cảnh nộp bài. Đề và submission đã có ở V26 giữ nguyên ID, các khóa ngoại mới mặc định là NULL. Chuỗi này dành cho cơ sở dữ liệu chưa áp dụng bản V28 cũ.
