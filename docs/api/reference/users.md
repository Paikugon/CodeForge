# Hồ sơ và quản trị người dùng

[Mục lục và quy ước](../README.md)

`displayName` tối đa 100 ký tự, `bio` tối đa 300. Mật khẩu mới dài 8–72 ký tự. Bộ lọc `role` nhận USER, PROBLEM_MANAGER hoặc ADMIN. Dùng `enabled=false` để tìm tài khoản bị khóa. Vai trò hệ thống độc lập với [vai trò trong lớp](members.md).

Hồ sơ công khai có thể lược bỏ trường riêng tư. Số liệu bài nộp có thể khác số dòng lịch sử công khai vì cách tính [bài nộp trong lớp](class-submissions.md).

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Xem hồ sơ của tôi | `GET /api/users/profile/me` | Đã đăng nhập | — | 200 `UserProfileResponse` |
| Xem hồ sơ công khai | `GET /api/users/profile/{userId}` | Công khai | — | 200 `UserProfileResponse` |
| Sửa hồ sơ cá nhân | `PATCH /api/users/profile/me` | Đã đăng nhập | — | 204 |
| Cập nhật quyền hoặc trạng thái tài khoản | `PATCH /api/users/{userId}` | ADMIN | — | 204 |
| Đặt lại mật khẩu người dùng | `PUT /api/users/{userId}/password` | ADMIN | — | 204 |
| Đổi mật khẩu cá nhân | `PUT /api/users/me/password` | Đã đăng nhập | — | 204 |
| Lọc tài khoản | `GET /api/users` | ADMIN | `role`, `enabled`, `page`, `size`, `sort` | 200 `Page<UserListResponse>` |

## Ví dụ request

### Sửa hồ sơ cá nhân

`PATCH /api/users/profile/me`

```json
{
  "displayName": "Demo",
  "bio": "CodeForge"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `displayName` (String), `bio` (String).

### Cập nhật quyền hoặc trạng thái tài khoản

`PATCH /api/users/{userId}`

```json
{
  "role": "USER",
  "enabled": true
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `role` (UserRole), `enabled` (Boolean).

### Đặt lại mật khẩu người dùng

`PUT /api/users/{userId}/password`

```json
{
  "newPassword": "<mat-khau-moi>"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `newPassword*` (String).

### Đổi mật khẩu cá nhân

`PUT /api/users/me/password`

```json
{
  "currentPassword": "<mat-khau>",
  "newPassword": "<mat-khau-moi>"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `currentPassword*` (String), `newPassword*` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `UserProfileResponse` | `id`, `username`, `displayName`, `bio`, `email`, `role`, `solvedCount`, `acceptedSubmissionCount`, `submissionCount`, `unsolvedCount`, `createdAt`, `updatedAt`, `mustChangePassword` |
| `UserListResponse` | `id`, `username`, `email`, `role`, `enabled`, `createdAt`, `updatedAt` |
