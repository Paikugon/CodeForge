# Nộp bài và lịch sử kho chung

[Mục lục và quy ước](../README.md)

Gửi `problemId` của đề PUBLISHED, `language` và `sourceCode` tối đa 100.000 ký tự. HTTP 201 xác nhận đã nhận bài. Dùng `id` để đọc lại trạng thái và verdict. Với bài luyện tập, chỉ người nộp xem được mã nguồn, lỗi nội bộ và dữ liệu test sai. Trường `compileOutput` vẫn hiển thị công khai nếu có. Với bài nộp trong lớp dùng đề kho chung, endpoint chi tiết kho chung chỉ cho phép chính người nộp xem.

Lịch sử công khai loại mọi lượt nộp trong lớp. Lịch sử cá nhân có cả lượt nộp trong lớp của chính người dùng nếu đề thuộc kho chung và còn PUBLISHED. Đề riêng chỉ tra cứu trong lớp. Để xem theo lớp, dùng [API nộp bài trong lớp](class-submissions.md).

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Nộp lời giải cho đề công khai | `POST /api/submissions` | Đã đăng nhập | — | 201 `SubmissionResponse` |
| Chi tiết theo quyền xem | `GET /api/submissions/{id}` | Công khai | — | 200 `SubmissionResponse` |
| Lịch sử công khai | `GET /api/submissions` | Công khai | `problemId`, `page`, `size`, `sort` | 200 `Page<SubmissionListResponse>` |
| Lịch sử cá nhân | `GET /api/submissions/me` | Đã đăng nhập | `problemId`, `verdict`, `page`, `size`, `sort` | 200 `Page<SubmissionListResponse>` |
| Chấm lại một bài | `POST /api/submissions/{id}/rejudge` | ADMIN | — | 204 |

Không gửi body. Chỉ áp dụng cho bài luyện tập. Với bài nộp trong lớp, dùng API của lớp. Chỉ chấm lại bài `COMPLETED` hoặc `FAILED`. Nếu bài đang chờ hoặc đang chấm, API trả 409 `CODE_SUBMISSION_ALREADY_QUEUED`.

HTTP 204 xác nhận bài đã vào hàng đợi. Đọc lại chi tiết theo ID cũ. Kết quả trước bị xóa ngay, kể cả khi lần chấm mới thất bại. Worker dùng bộ test đang hoạt động khi bắt đầu chấm.

## Ví dụ request

### Nộp lời giải cho đề công khai

`POST /api/submissions`

```json
{
  "language": "python",
  "sourceCode": "a, b = map(int, input().split())\nprint(a + b)\n",
  "problemId": 42
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `problemId*` (Long), `language*` (String), `sourceCode*` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `SubmissionResponse` | `id`, `userId`, `username`, `problemId`, `language`, `sourceCode`, `status`, `verdict`, `executionTimeMs`, `memoryUsedKb`, `passedTestCases`, `totalTestCases`, `compileOutput`, `errorMessage`, `failedOutput`, `failedTestCase`, `createdAt`, `updatedAt`, `assignmentProblemId`, `late`, `attemptNumber` |
| `SubmissionListResponse` | `id`, `userId`, `username`, `problemId`, `slug`, `displaySlug`, `language`, `status`, `verdict`, `executionTimeMs`, `memoryUsedKb`, `passedTestCases`, `totalTestCases`, `createdAt`, `updatedAt` |
| `FailedTestCaseResponse` | `testCase`, `input`, `expectedOutput`, `actualOutput` |
