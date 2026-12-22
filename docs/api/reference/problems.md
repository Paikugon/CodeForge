# Kho đề và soạn đề

[Mục lục và quy ước](../README.md)

Khi tạo cần `title`, `slug` duy nhất và `description`. Slug dùng chữ thường ASCII và chữ số, phân cách bằng dấu gạch ngang. Độ khó EASY, MEDIUM hoặc HARD. Nếu bật `spjEnabled`, gửi `spjSource`. Chỉ POST tạo đề nhận `testCases`. Sau đó dùng [API testcase](test-cases.md).

Không truyền `classroomId` để tạo nháp kho chung. Khi truyền ID lớp, người tạo phải là OWNER hoặc TEACHER. Không đổi lớp bằng PUT. Quản lý đề kho chung là ADMIN hoặc PROBLEM_MANAGER. Quản lý đề lớp là OWNER hoặc TEACHER của lớp đó.

Danh sách công khai chỉ hiển thị đề PUBLISHED cho người dùng thông thường. `me/authored` mặc định lấy đề kho chung của tác giả, thêm `classroomId` để lấy đề của mình trong lớp. Có thể lọc nhiều thẻ bằng `?tagIds=1&tagIds=2`. Chạy thử không tạo lượt nộp. Xem [đề lớp](class-problems.md) và [duyệt đề](review.md).

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Tạo đề kho chung hoặc đề lớp | `POST /api/problems` | Đã đăng nhập | — | 201 `ProblemResponse` |
| Xóa đề | `DELETE /api/problems/{id}` | Quản lý đề | — | 204 |
| Sửa nội dung | `PUT /api/problems/{id}` | Quản lý đề hoặc tác giả có quyền sửa | — | 200 `ProblemResponse` |
| Danh sách đề | `GET /api/problems` | Công khai | `page`, `size`, `status`, `tagIds`, `difficulty`, `sort` | 200 `Page<ProblemListResponse>` |
| Xem đề công khai | `GET /api/problems/{id}` | Công khai | — | 200 `ProblemResponse` |
| Đề do tôi tạo | `GET /api/problems/me/authored` | Đã đăng nhập | `classroomId`, `page`, `size`, `status`, `tagIds`, `difficulty`, `sort` | 200 `Page<ProblemListResponse>` |
| Đề tôi đã giải | `GET /api/problems/me/solved` | Đã đăng nhập | `page`, `size`, `tagIds`, `difficulty`, `sort` | 200 `Page<ProblemListResponse>` |
| Đề tôi chưa giải | `GET /api/problems/me/unsolved` | Đã đăng nhập | `page`, `size`, `tagIds`, `difficulty`, `sort` | 200 `Page<ProblemListResponse>` |
| Đề người dùng đã giải | `GET /api/problems/{userId}/solved` | Công khai | `page`, `size`, `tagIds`, `difficulty`, `sort` | 200 `Page<ProblemListResponse>` |
| Đề người dùng chưa giải | `GET /api/problems/{userId}/unsolved` | Công khai | `page`, `size`, `tagIds`, `difficulty`, `sort` | 200 `Page<ProblemListResponse>` |
| Xem bản soạn thảo | `GET /api/problems/{id}/authoring` | Tác giả hoặc quản lý đề | — | 200 `ProblemResponse` |
| Chạy thử với input | `POST /api/problems/{id}/run` | Theo quyền xem đề | — | 200 `RunCodeResponse` |

## Ví dụ request

### Tạo đề kho chung hoặc đề lớp

`POST /api/problems`

Đề trong lớp

```json
{
  "title": "Tổng hai số",
  "slug": "class-sum-2026",
  "description": "Nhập hai số nguyên a, b. In ra a + b.",
  "difficulty": "EASY",
  "timeLimitMs": 1000,
  "memoryLimitMb": 256,
  "spjEnabled": false,
  "tagIds": [],
  "classroomId": 12,
  "testCases": [
    {
      "input": "2 3\n",
      "expectedOutput": "5\n",
      "isSample": true
    },
    {
      "input": "-10 7\n",
      "expectedOutput": "-3\n",
      "isSample": false
    }
  ]
}
```

Đề kho chung

```json
{
  "title": "Tổng hai số",
  "slug": "sum-2026",
  "description": "Nhập hai số nguyên a, b. In ra a + b.",
  "difficulty": "EASY",
  "timeLimitMs": 1000,
  "memoryLimitMb": 256,
  "spjEnabled": false,
  "tagIds": [],
  "testCases": [
    {
      "input": "2 3\n",
      "expectedOutput": "5\n",
      "isSample": true
    },
    {
      "input": "-10 7\n",
      "expectedOutput": "-3\n",
      "isSample": false
    }
  ]
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `title*` (String), `slug*` (String), `description*` (String), `difficulty` (ProblemDifficulty), `timeLimitMs` (Integer), `memoryLimitMb` (Integer), `spjEnabled` (Boolean), `spjSource` (String), `tagIds` (array [Long]), `testCases` (array [TestCaseRequest]), `classroomId` (Long).

### Sửa nội dung

`PUT /api/problems/{id}`

```json
{
  "title": "Tổng hai số",
  "slug": "sum-2026",
  "description": "Nhập hai số nguyên a, b. In ra a + b.",
  "difficulty": "EASY",
  "timeLimitMs": 1000,
  "memoryLimitMb": 256,
  "spjEnabled": false,
  "tagIds": []
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `title*` (String), `slug*` (String), `description*` (String), `difficulty` (ProblemDifficulty), `timeLimitMs` (Integer), `memoryLimitMb` (Integer), `spjEnabled` (Boolean), `spjSource` (String), `tagIds` (array [Long]).

### Chạy thử với input

`POST /api/problems/{id}/run`

```json
{
  "language": "python",
  "sourceCode": "a, b = map(int, input().split())\nprint(a + b)\n",
  "input": "2 3\n"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `language*` (String), `sourceCode*` (String), `input` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `ProblemResponse` | `id`, `revisionOf`, `title`, `createdBy`, `slug`, `difficulty`, `description`, `timeLimitMs`, `memoryLimitMb`, `spjEnabled`, `spjSource`, `status`, `classroomId`, `reviewNote`, `reviewToken`, `createdAt`, `updatedAt`, `tags`, `testCases`, `acceptedSubmissionCount`, `judgedSubmissionCount`, `acceptanceRate` |
| `ProblemListResponse` | `id`, `title`, `createdById`, `createdBy`, `slug`, `timeLimitMs`, `memoryLimitMb`, `difficulty`, `status`, `classroomId`, `createdAt`, `updatedAt`, `tags`, `acceptedSubmissionCount`, `judgedSubmissionCount`, `acceptanceRate` |
| `RunCodeResponse` | `resultCode`, `stdout`, `exitCode`, `executionTimeMs`, `memoryUsedKb`, `compileOutput` |
| `TagResponse` | `id`, `name` |
| `TestCaseResponse` | `id`, `problemId`, `input`, `expectedOutput`, `isSample`, `orderIndex`, `createdAt`, `updatedAt` |
