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
| Chấm lại hàng loạt | `POST /api/submissions/rejudge` | ADMIN | — | 200 `BulkRejudgeResult` |
| Chấm lại một bài | `POST /api/submissions/{id}/rejudge` | ADMIN | — | 204 |

## Chấm lại một bài

Không gửi body. Chỉ áp dụng cho bài luyện tập. Với bài nộp trong lớp, dùng API của lớp. Chỉ chấm lại bài `COMPLETED` hoặc `FAILED`. Nếu bài đang chờ hoặc đang chấm, API trả 409 `CODE_SUBMISSION_ALREADY_QUEUED`.

HTTP 204 xác nhận bài đã vào hàng đợi. Đọc lại chi tiết theo ID cũ. Kết quả trước bị xóa ngay, kể cả khi lần chấm mới thất bại. Worker dùng bộ test đang hoạt động khi bắt đầu chấm.

## Chấm lại hàng loạt

Chỉ áp dụng cho Practice. Gửi `{"problemId":42}` để chọn toàn bộ lượt nộp của đề hoặc `{"ids":[12,15]}` để chọn theo ID. Không hỗ trợ `assignmentId`.

Các bộ lọc kết hợp theo phép giao, bao gồm mọi trang. ID phải dương. Nếu gửi `ids`, danh sách phải có từ 1 đến 100 ID khác nhau. Nếu có ID lượt nộp không tồn tại hoặc nằm ngoài phạm vi, toàn bộ yêu cầu bị hủy với HTTP 404. Không gửi bộ lọc nào sẽ nhận HTTP 400.

HTTP 200 trả về ví dụ `{"queued":12,"deferred":1,"pending":2}`. Hệ thống xóa kết quả cũ của 12 bài và xếp hàng chấm lại, bỏ kết quả của 1 bài đang chấm khi lượt hiện tại kết thúc rồi chấm lại, giữ nguyên 2 bài đã chờ sẵn. Kết quả cũ không được khôi phục nếu chấm lỗi. Việc sửa đề hoặc đồng bộ test không tự kích hoạt chấm lại.

## Giới hạn tần suất

Mặc định mỗi tài khoản được gửi bài cách nhau 5 giây và chạy thử cách nhau 2 giây. Hai hạn mức độc lập, dùng chung giữa Practice và Assignment trên từng backend. Chạy thử ẩn danh dùng IP kết nối. Yêu cầu POST được tính trước khi kiểm tra nội dung. Khi nhận HTTP 429 `CODE_JUDGE_COOLDOWN`, đợi số giây trong header `Retry-After`. Cấu hình bằng `JUDGE_SUBMIT_COOLDOWN_SECONDS` và `JUDGE_RUN_COOLDOWN_SECONDS`, đặt 0 để tắt từng hạn mức.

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
