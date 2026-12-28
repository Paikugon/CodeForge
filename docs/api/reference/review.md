# Duyệt và sửa đề đã công bố

[Mục lục và quy ước](../README.md)

Gửi duyệt đề kho chung ở DRAFT hoặc REJECTED. Lấy `reviewToken` từ API authoring. Truyền UUID này qua `expectedReviewToken` khi xử lý để tránh thao tác lên lượt duyệt đã thay đổi. Khi từ chối, `reviewNote` bắt buộc và tối đa 2.000 ký tự. PROBLEM_MANAGER không được tự duyệt đề của mình.
ADMIN có thể duyệt hoặc từ chối đề do chính mình gửi duyệt. Hệ thống lưu người xử lý trong `reviewedBy`. ADMIN cũng có thể xuất bản trực tiếp bản nháp gốc của mình.

Với đề PUBLISHED, dùng ID bản chỉnh sửa cho các lần sửa và gửi duyệt. Khi được duyệt, đề công khai giữ ID gốc. Xem [quy trình chi tiết](../../problem-review.md).

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Tạo hoặc lấy bản chỉnh sửa | `POST /api/problems/{id}/revisions` | Tác giả | — | 201 `ProblemResponse` |
| Gửi duyệt | `POST /api/problems/{id}/submit-review` | Tác giả | — | 204 |
| Rút yêu cầu | `POST /api/problems/{id}/withdraw-review` | Tác giả | `expectedReviewToken` | 204 |
| Phê duyệt | `POST /api/problems/{id}/approve` | ADMIN hoặc PROBLEM_MANAGER | `expectedReviewToken` | 204 |
| Từ chối và gửi lý do | `POST /api/problems/{id}/reject` | ADMIN hoặc PROBLEM_MANAGER | `expectedReviewToken` | 204 |

## Ví dụ request

### Từ chối và gửi lý do

`POST /api/problems/{id}/reject`

```json
{
  "reviewNote": "Bổ sung ví dụ"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `reviewNote*` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `ProblemResponse` | `id`, `revisionOf`, `title`, `createdBy`, `slug`, `difficulty`, `description`, `timeLimitMs`, `memoryLimitMb`, `spjEnabled`, `spjSource`, `status`, `classroomId`, `reviewNote`, `reviewToken`, `createdAt`, `updatedAt`, `tags`, `testCases`, `acceptedSubmissionCount`, `judgedSubmissionCount`, `acceptanceRate` |
| `TagResponse` | `id`, `name` |
| `TestCaseResponse` | `id`, `problemId`, `input`, `expectedOutput`, `isSample`, `orderIndex`, `createdAt`, `updatedAt` |
