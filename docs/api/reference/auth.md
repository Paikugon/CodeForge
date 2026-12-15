# Đăng nhập và trạng thái hệ thống

[Mục lục và quy ước](../README.md)

Tên đăng nhập dài 3–50 ký tự, mật khẩu đăng ký dài 8–72 ký tự. Đăng nhập bằng email rồi gửi `Authorization: Bearer <accessToken>` ở các API cần xác thực. Nếu `mustChangePassword` là true, dùng [API đổi mật khẩu](users.md) trước khi tiếp tục. Endpoint health cũng yêu cầu JWT.

Ví dụ phản hồi đăng nhập với token minh họa

```json
{"accessToken":"<jwt>","tokenType":"Bearer","expiresIn":3600,"mustChangePassword":false}
```

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Đăng ký | `POST /api/auth/register` | Công khai | — | 201 `UserResponse` |
| Đăng nhập bằng email | `POST /api/auth/login` | Công khai | — | 200 `LoginResponse` |
| Kiểm tra backend | `GET /api/health` | Đã đăng nhập | — | 200 `Health` |

## Ví dụ request

### Đăng ký

`POST /api/auth/register`

```json
{
  "username": "example",
  "email": "example@example.org",
  "password": "<mat-khau>"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `username*` (String), `email*` (String), `password*` (String).

### Đăng nhập bằng email

`POST /api/auth/login`

```json
{
  "email": "example@example.org",
  "password": "<mat-khau>"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `email*` (String), `password*` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `UserResponse` | `id`, `username`, `email`, `role` |
| `LoginResponse` | `accessToken`, `tokenType`, `expiresIn`, `mustChangePassword` |
| `Health` | `status`, `application`, `version` |
