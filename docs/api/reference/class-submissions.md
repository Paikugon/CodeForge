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
| Chấm lại hàng loạt | `POST /api/classrooms/{classroomId}/submissions/rejudge` | OWNER hoặc TEACHER của lớp đang hoạt động | — | 200 `BulkRejudgeResult` |
| Chấm lại một bài | `POST /api/classrooms/{classroomId}/submissions/{id}/rejudge` | OWNER hoặc TEACHER của lớp đang hoạt động | — | 204 |

## Chấm lại một bài

Không gửi body. Giữ nguyên số thứ tự, trạng thái nộp muộn và việc lượt nộp ban đầu có tính vào hạn mức hay không. Chỉ chấm lại bài `COMPLETED` hoặc `FAILED`. Nếu bài đang chờ hoặc đang chấm, API trả 409 `CODE_SUBMISSION_ALREADY_QUEUED`.

HTTP 204 xác nhận bài đã vào hàng đợi. Đọc lại chi tiết theo ID cũ. Kết quả trước bị xóa ngay, kể cả khi lần chấm mới thất bại. Worker dùng bộ test đang hoạt động khi bắt đầu chấm.

## Chấm lại hàng loạt

Chỉ áp dụng trong lớp trên đường dẫn. Gửi ít nhất một trong ba trường `assignmentId`, `problemId`, `ids`. Gửi `problemId` riêng sẽ chọn đề đó trong **mọi bài giao của lớp**. Ví dụ `{"assignmentId":7,"problemId":42}` giới hạn phạm vi ở đề 42 của bài giao 7. Hạn mức lượt nộp vẫn được giữ nguyên.

Các bộ lọc kết hợp theo phép giao, bao gồm mọi trang. ID phải dương. Nếu gửi `ids`, danh sách phải có từ 1 đến 100 ID khác nhau. Nếu có ID lượt nộp không tồn tại hoặc nằm ngoài phạm vi, toàn bộ yêu cầu bị hủy với HTTP 404. Không gửi bộ lọc nào sẽ nhận HTTP 400.

HTTP 200 trả về ví dụ `{"queued":12,"deferred":1,"pending":2}`. Hệ thống xóa kết quả cũ của 12 bài và xếp hàng chấm lại, bỏ kết quả của 1 bài đang chấm khi lượt hiện tại kết thúc rồi chấm lại, giữ nguyên 2 bài đã chờ sẵn. Kết quả cũ không được khôi phục nếu chấm lỗi. Việc sửa đề hoặc đồng bộ test không tự kích hoạt chấm lại.

## Giới hạn tần suất

Mặc định mỗi tài khoản được gửi bài cách nhau 5 giây và chạy thử cách nhau 2 giây. Hai hạn mức độc lập, dùng chung giữa Practice và Assignment trên từng backend. Chạy thử ẩn danh dùng IP kết nối. Yêu cầu POST được tính trước khi kiểm tra nội dung. Khi nhận HTTP 429 `CODE_JUDGE_COOLDOWN`, đợi số giây trong header `Retry-After`. Cấu hình bằng `JUDGE_SUBMIT_COOLDOWN_SECONDS` và `JUDGE_RUN_COOLDOWN_SECONDS`, đặt 0 để tắt từng hạn mức.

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
