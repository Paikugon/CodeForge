# Thẻ phân loại đề

[Mục lục và quy ước](../README.md)

Tên thẻ bắt buộc, tối đa 50 ký tự. Danh sách trả mảng trực tiếp. Dùng giá trị `id` trong `tagIds` khi [tạo hoặc lọc đề](problems.md).

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Danh sách thẻ | `GET /api/tags` | Công khai | — | 200 `List<TagResponse>` |
| Chi tiết thẻ | `GET /api/tags/{id}` | Công khai | — | 200 `TagResponse` |
| Tạo thẻ | `POST /api/tags` | ADMIN | — | 201 `TagResponse` |
| Đổi tên | `PUT /api/tags/{id}` | ADMIN | — | 200 `TagResponse` |
| Xóa thẻ | `DELETE /api/tags/{id}` | ADMIN | — | 204 |

## Ví dụ request

### Tạo thẻ

`POST /api/tags`

```json
{
  "name": "sum-2026"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `name*` (String).

### Đổi tên

`PUT /api/tags/{id}`

```json
{
  "name": "math-2026"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `name*` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `TagResponse` | `id`, `name` |
