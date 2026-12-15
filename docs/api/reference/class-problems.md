# Đề riêng của lớp

[Mục lục và quy ước](../README.md)

Dùng [POST /api/problems](problems.md) với `classroomId`, rồi thêm ít nhất một testcase. Gọi ready trước khi [giao bài](assignments.md). Nếu đồng bộ thất bại, đề vẫn ở DRAFT. Chỉ mở lại nháp khi chưa sử dụng.

Bản sao public-draft cần slug mới, có ID riêng và phải qua [quy trình duyệt](review.md). Đề nguồn vẫn thuộc lớp. Học viên đọc đề qua bài tập được giao. Xem [vòng đời đề lớp](../../classroom-problems.md).

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Kho đề của lớp | `GET /api/classrooms/{classroomId}/problems` | OWNER hoặc TEACHER | `status`, `page`, `size`, `sort` | 200 `Page<ProblemListResponse>` |
| Đồng bộ testcase và chuyển READY | `POST /api/problems/{id}/ready` | OWNER hoặc TEACHER | — | 204 |
| Mở lại nháp | `POST /api/problems/{id}/reopen-draft` | OWNER hoặc TEACHER | — | 204 |
| Sao chép sang kho chung | `POST /api/problems/{id}/public-draft` | OWNER hoặc TEACHER | — | 201 `ProblemResponse` |

## Ví dụ request

### Sao chép sang kho chung

`POST /api/problems/{id}/public-draft`

```json
{
  "slug": "copy-2026"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `slug*` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `ProblemListResponse` | `id`, `title`, `createdById`, `createdBy`, `slug`, `timeLimitMs`, `memoryLimitMb`, `difficulty`, `status`, `classroomId`, `createdAt`, `updatedAt`, `tags`, `acceptedSubmissionCount`, `judgedSubmissionCount`, `acceptanceRate` |
| `ProblemResponse` | `id`, `revisionOf`, `title`, `createdBy`, `slug`, `difficulty`, `description`, `timeLimitMs`, `memoryLimitMb`, `spjEnabled`, `spjSource`, `status`, `classroomId`, `reviewNote`, `reviewToken`, `createdAt`, `updatedAt`, `tags`, `testCases`, `acceptedSubmissionCount`, `judgedSubmissionCount`, `acceptanceRate` |
| `TagResponse` | `id`, `name` |
| `TestCaseResponse` | `id`, `problemId`, `input`, `expectedOutput`, `isSample`, `orderIndex`, `createdAt`, `updatedAt` |
