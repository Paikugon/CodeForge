# Nộp bài và lịch sử trong lớp

[Mục lục và quy ước](../README.md)

Dùng `assignmentId` và `problemId` từ [bài tập](assignments.md). Học viên chỉ xem lượt nộp của mình. OWNER, TEACHER và ASSISTANT có thể lọc theo `userId`. ID cuối của đường dẫn chi tiết là ID lượt nộp.

| HTTP | Mã lỗi | Cách xử lý |
|---|---|---|
| 400 | CODE_ASSIGNMENT_LANGUAGE_NOT_ALLOWED | Chọn ngôn ngữ được giao |
| 403 | CODE_ASSIGNMENT_STUDENT_REQUIRED | Dùng tài khoản học viên được giao |
| 409 | CODE_ASSIGNMENT_NOT_OPEN | Kiểm tra giờ mở, hạn và trạng thái |
| 409 | CODE_ASSIGNMENT_ATTEMPTS_EXHAUSTED | Đã dùng hết lượt cho đề này |

| Phạm vi | Đề riêng | Đề PUBLISHED từ kho chung |
|---|---|---|
| Lịch sử lớp | Có | Có |
| Lịch sử cá nhân /api/submissions/me | Không | Có |
| Lịch sử chung và bài nộp gần đây công khai | Không | Không |
| Thống kê công khai của đề và hồ sơ | Không | Có |

Thống kê công khai gồm tổng lượt nộp, tỷ lệ chấp nhận của đề, số bài đã giải, số lượt AC, tổng lượt nộp và phân bố độ khó trên hồ sơ. [Điểm trong lớp](grades.md) chỉ dùng lượt nộp gắn với bài tập tương ứng.

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Chạy thử | `POST /api/assignments/{assignmentId}/problems/{problemId}/run` | STUDENT được giao | — | 200 `RunCodeResponse` |
| Nộp lời giải trong bài tập | `POST /api/assignments/{assignmentId}/problems/{problemId}/submissions` | STUDENT được giao | — | 201 `SubmissionResponse` |
| Lịch sử theo lớp | `GET /api/classrooms/{classroomId}/submissions` | Thành viên lớp | `assignmentId`, `userId`, `problemId`, `page`, `size` | 200 `Page<ClassSubmissionSummary>` |
| Chi tiết lượt nộp trong lớp | `GET /api/classrooms/{classroomId}/submissions/{id}` | Thành viên lớp | — | 200 `SubmissionResponse` |
| Chấm lại một bài | `POST /api/classrooms/{classroomId}/submissions/{id}/rejudge` | OWNER hoặc TEACHER của lớp đang hoạt động | — | 204 |

Không gửi body. Giữ nguyên số thứ tự, trạng thái nộp muộn và việc lượt nộp ban đầu có tính vào hạn mức hay không. Chỉ chấm lại bài `COMPLETED` hoặc `FAILED`. Nếu bài đang chờ hoặc đang chấm, API trả 409 `CODE_SUBMISSION_ALREADY_QUEUED`.

HTTP 204 xác nhận bài đã vào hàng đợi. Đọc lại chi tiết theo ID cũ. Kết quả trước bị xóa ngay, kể cả khi lần chấm mới thất bại. Worker dùng bộ test đang hoạt động khi bắt đầu chấm.

## Ví dụ request

### Chạy thử

`POST /api/assignments/{assignmentId}/problems/{problemId}/run`

Lớp phải đang hoạt động và bài tập ở trạng thái `OPEN` hoặc `LATE`. Học viên dùng ngôn ngữ được giao để chạy với dữ liệu tự nhập. Chạy thử không tạo lượt nộp và vẫn dùng được khi hết lượt.

```json
{
  "language": "python",
  "sourceCode": "print(sum(map(int, input().split())))",
  "input": "2 3"
}
```

### Nộp lời giải trong bài tập

`POST /api/assignments/{assignmentId}/problems/{problemId}/submissions`

```json
{
  "language": "python",
  "sourceCode": "a, b = map(int, input().split())\nprint(a + b)\n"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `language*` (String), `sourceCode*` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `SubmissionResponse` | `id`, `userId`, `username`, `problemId`, `language`, `sourceCode`, `status`, `verdict`, `executionTimeMs`, `memoryUsedKb`, `passedTestCases`, `totalTestCases`, `compileOutput`, `errorMessage`, `failedOutput`, `failedTestCase`, `createdAt`, `updatedAt`, `assignmentProblemId`, `late`, `attemptNumber` |
| `ClassSubmissionSummary` | `id`, `assignmentId`, `assignmentProblemId`, `problemId`, `userId`, `username`, `language`, `status`, `verdict`, `late`, `attemptNumber`, `createdAt` |
| `FailedTestCaseResponse` | `testCase`, `input`, `expectedOutput`, `actualOutput` |
