# Testcase và đồng bộ dữ liệu

[Mục lục và quy ước](../README.md)

Quản lý đề kho chung gồm ADMIN và PROBLEM_MANAGER. Tác giả kho chung được đọc và sửa testcase khi đề là DRAFT hoặc REJECTED, đồng thời được thêm testcase cho đề PUBLISHED. Với đề lớp, chỉ OWNER hoặc TEACHER quản lý, sửa khi đề còn DRAFT và đồng bộ qua [ready](class-problems.md).

`input` và `expectedOutput` bắt buộc. `isSample` đánh dấu ví dụ, `orderIndex` không âm. Danh sách đầy đủ mặc định 100 dòng. Gọi status để kiểm tra trước khi thử sync. Đồng bộ lại không áp dụng cho đề lớp hoặc bản chỉnh sửa.

Hai API import dùng `multipart/form-data`. Gửi nhiều phần `files` có tên tương ứng như `case1.in` và `case1.out`, hoặc một tệp ZIP. Khi nhập chính thức, thêm phần `manifest` kiểu `application/json` khớp tên đã xem trước.

```json
{"testCases":[{"name":"case1","isSample":true,"orderIndex":0}]}
```

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Thêm một testcase | `POST /api/problems/{problemId}/test-cases` | Quản lý đề hoặc tác giả có quyền thêm | — | 201 `TestCaseResponse` |
| Danh sách đầy đủ | `GET /api/problems/{problemId}/test-cases` | Quản lý đề hoặc tác giả có quyền sửa | `page`, `size`, `sort` | 200 `Page<TestCaseResponse>` |
| Thêm theo lô | `POST /api/problems/{problemId}/test-cases/batch` | Quản lý đề hoặc tác giả có quyền thêm | — | 201 `List<TestCaseResponse>` |
| Sửa một testcase | `PUT /api/problems/{problemId}/test-cases/{testCaseId}` | Quản lý đề hoặc tác giả có quyền sửa | — | 200 `TestCaseResponse` |
| Xóa một testcase | `DELETE /api/problems/{problemId}/test-cases/{testCaseId}` | Quản lý đề hoặc tác giả có quyền sửa | — | 204 |
| Trạng thái đồng bộ | `GET /api/problems/{problemId}/test-cases/status` | Quản lý đề hoặc tác giả kho chung | — | 200 `Status` |
| Danh sách tóm tắt | `GET /api/problems/{problemId}/test-cases/summaries` | Quản lý đề hoặc tác giả có quyền sửa | `page`, `size`, `sort` | 200 `Page<TestCaseSummary>` |
| Nội dung một testcase | `GET /api/problems/{problemId}/test-cases/{testCaseId}` | Quản lý đề hoặc tác giả có quyền sửa | — | 200 `TestCaseResponse` |
| Đổi cờ mẫu theo lô | `PATCH /api/problems/{problemId}/test-cases/batch` | Quản lý đề hoặc tác giả có quyền sửa | — | 204 |
| Xóa theo lô | `POST /api/problems/{problemId}/test-cases/batch-delete` | Quản lý đề hoặc tác giả có quyền sửa | — | 204 |
| Xem trước tệp | `POST /api/problems/{problemId}/test-cases/import/preview` | Quản lý đề hoặc tác giả có quyền thêm | — | 200 `Preview` |
| Nhập testcase từ tệp | `POST /api/problems/{problemId}/test-cases/import` | Quản lý đề hoặc tác giả có quyền thêm | — | 201 `Imported` |
| Thử đồng bộ lại | `POST /api/problems/{problemId}/test-cases/sync` | Quản lý kho chung hoặc tác giả đề PUBLISHED | — | 204 |

## Ví dụ request

### Thêm một testcase

`POST /api/problems/{problemId}/test-cases`

```json
{
  "input": "2 3\n",
  "expectedOutput": "5\n",
  "isSample": true
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `input*` (String), `expectedOutput*` (String), `isSample` (Boolean), `orderIndex` (Integer).

### Thêm theo lô

`POST /api/problems/{problemId}/test-cases/batch`

```json
{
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

Trường dữ liệu (\* bắt buộc theo DTO) — `testCases*` (array [TestCaseRequest]).

### Sửa một testcase

`PUT /api/problems/{problemId}/test-cases/{testCaseId}`

```json
{
  "input": "-10 7\n",
  "expectedOutput": "-3\n",
  "isSample": false
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `input*` (String), `expectedOutput*` (String), `isSample` (Boolean), `orderIndex` (Integer).

### Đổi cờ mẫu theo lô

`PATCH /api/problems/{problemId}/test-cases/batch`

```json
{
  "ids": [
    8
  ],
  "isSample": false
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `ids*` (array [Long]), `isSample*` (Boolean).

### Xóa theo lô

`POST /api/problems/{problemId}/test-cases/batch-delete`

```json
{
  "ids": [
    8
  ]
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `ids*` (array [Long]).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `TestCaseResponse` | `id`, `problemId`, `input`, `expectedOutput`, `isSample`, `orderIndex`, `createdAt`, `updatedAt` |
| `Status` | `synced`, `totalTestCases`, `syncStatus`, `lastSyncAt` |
| `TestCaseSummary` | `id`, `isSample`, `orderIndex`, `inputCharacters`, `outputCharacters`, `updatedAt` |
| `Preview` | `testCases` |
| `Imported` | `createdCount` |
| `PreviewCase` | `name`, `inputBytes`, `outputBytes`, `inputPreview`, `outputPreview` |
