# Giao bài và làm bài

[Mục lục và quy ước](../README.md)

Tạo nháp với `title`. Lấy `id` từ phản hồi làm ID bài tập. Khi công bố cần ít nhất một đề READY của chính lớp hoặc PUBLISHED của kho chung. Mỗi `problemId` chỉ xuất hiện một lần và có `points` nguyên dương. ID đề trên đường dẫn là ID gốc của đề.

- ALL_MEMBERS giao cho cả lớp. SELECTED_MEMBERS cần `recipientIds` là danh sách ID học viên.
- `opensAt`, `dueAt`, `closesAt` dùng thời gian kèm múi giờ. `allowLate` cho phép nộp muộn. `maxAttempts` áp dụng cho từng học viên trên từng đề.
- `serverTime` là thời điểm máy chủ tính trạng thái. Từ đúng `dueAt`, trạng thái là LATE nếu cho phép nộp muộn, nếu không là CLOSED. Từ đúng `closesAt` không nhận bài. Công bố khi đã đóng trả 409 với `CODE_ASSIGNMENT_ALREADY_EXPIRED` và giữ nguyên nháp.
- Trợ giảng được xem nháp. Học viên chỉ xem bài đã công bố dành cho mình. SCHEDULED chưa mở nội dung đề. Sau khi có bài nộp, không thể đổi đề, điểm hoặc người nhận.
- POST tạo bài bằng token STUDENT phải trả 403. Kiểm tra `createdBy` khi nhận 201. Quản lý bài tập cần lớp ACTIVE. Xem [lịch và giới hạn chỉnh sửa](../../assignments.md).

Sau khi công bố, dùng [API nộp trong lớp](class-submissions.md) rồi [xem điểm](grades.md).

### Mở lại bài tập

Gọi `POST /api/assignments/{id}/reopen` không kèm body nếu giáo viên đóng bài thủ công và lịch vẫn còn hiệu lực. Nếu đã hết hạn, gửi thời điểm mới trong tương lai.

```json
{"deadline": "2030-01-15T20:00:00+07:00"}
```

Với bài cho nộp muộn, chỉ gia hạn `closesAt` và bài chuyển sang `LATE`. Với bài không cho nộp muộn, gia hạn các mốc kết thúc đã đặt và bài chuyển sang `OPEN`. Số lượt đã dùng không thay đổi.

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Danh sách bài tập trong lớp | `GET /api/classrooms/{classroomId}/assignments` | Thành viên lớp | `page`, `size` | 200 `Page<AssignmentListResponse>` |
| Tạo bản nháp | `POST /api/classrooms/{classroomId}/assignments` | OWNER hoặc TEACHER | — | 201 `AssignmentResponse` |
| Xem chi tiết | `GET /api/assignments/{id}` | Người được xem bài | — | 200 `AssignmentResponse` |
| Xem đề và ví dụ | `GET /api/assignments/{id}/problems/{problemId}` | Người được xem bài | — | 200 `ProblemResponse` |
| Cập nhật bài tập | `PUT /api/assignments/{id}` | OWNER hoặc TEACHER | — | 200 `AssignmentResponse` |
| Công bố | `POST /api/assignments/{id}/publish` | OWNER hoặc TEACHER | — | 204 |
| Đóng nhận bài | `POST /api/assignments/{id}/close` | OWNER hoặc TEACHER | — | 204 |
| Mở lại | `POST /api/assignments/{id}/reopen` | OWNER hoặc TEACHER | — | 204 |
| Lưu trữ | `POST /api/assignments/{id}/archive` | OWNER hoặc TEACHER | — | 204 |
| Xóa bài tập | `DELETE /api/assignments/{id}` | OWNER hoặc TEACHER | — | 204 |

## Ví dụ request

### Tạo bản nháp

`POST /api/classrooms/{classroomId}/assignments`

```json
{
  "title": "Tuần 1 – Tổng hai số",
  "description": "Nộp lời giải bằng Python, Java hoặc C++.",
  "audience": "ALL_MEMBERS",
  "allowLate": false,
  "maxAttempts": 5,
  "languages": [
    "CPP",
    "JAVA",
    "PYTHON"
  ],
  "problems": [
    {
      "problemId": 45,
      "points": 100
    }
  ]
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `title*` (String), `description` (String), `audience` (AssignmentAudience), `recipientIds` (array [Long]), `opensAt` (OffsetDateTime), `dueAt` (OffsetDateTime), `closesAt` (OffsetDateTime), `allowLate` (Boolean), `maxAttempts` (Integer), `languages` (array [SubmissionLanguage]), `problems` (array [AssignmentProblemRequest]).

### Cập nhật bài tập

`PUT /api/assignments/{id}`

```json
{
  "title": "Tuần 1 – Tổng hai số",
  "description": "Nộp lời giải bằng Python, Java hoặc C++.",
  "audience": "ALL_MEMBERS",
  "allowLate": false,
  "maxAttempts": 5,
  "languages": [
    "CPP",
    "JAVA",
    "PYTHON"
  ],
  "problems": [
    {
      "problemId": 45,
      "points": 100
    }
  ]
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `title*` (String), `description` (String), `audience` (AssignmentAudience), `recipientIds` (array [Long]), `opensAt` (OffsetDateTime), `dueAt` (OffsetDateTime), `closesAt` (OffsetDateTime), `allowLate` (Boolean), `maxAttempts` (Integer), `languages` (array [SubmissionLanguage]), `problems` (array [AssignmentProblemRequest]).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `AssignmentListResponse` | `id`, `classroomId`, `title`, `status`, `opensAt`, `dueAt`, `closesAt`, `allowLate` |
| `AssignmentResponse` | `id`, `classroomId`, `createdBy`, `title`, `status`, `opensAt`, `dueAt`, `closesAt`, `allowLate`, `maxAttempts`, `languages`, `audience`, `recipientIds`, `description`, `problems`, `totalPoints`, `serverTime` |
| `ProblemResponse` | `id`, `revisionOf`, `title`, `createdBy`, `slug`, `difficulty`, `description`, `timeLimitMs`, `memoryLimitMb`, `spjEnabled`, `spjSource`, `status`, `classroomId`, `reviewNote`, `reviewToken`, `createdAt`, `updatedAt`, `tags`, `testCases`, `acceptedSubmissionCount`, `judgedSubmissionCount`, `acceptanceRate` |
| `AssignmentProblemResponse` | `id`, `problemId`, `title`, `orderIndex`, `points` |
| `TagResponse` | `id`, `name` |
| `TestCaseResponse` | `id`, `problemId`, `input`, `expectedOutput`, `isSample`, `orderIndex`, `createdAt`, `updatedAt` |
