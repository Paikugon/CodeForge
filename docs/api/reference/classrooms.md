# Tạo và quản lý lớp

[Mục lục và quy ước](../README.md)

Chỉ cần `name` (tối đa 120 ký tự) khi tạo. Mặc định là PRIVATE, INVITE_ONLY và DISABLED. PUBLIC cho phép tìm kiếm, UNLISTED cho phép xem qua đường dẫn, PRIVATE yêu cầu tư cách thành viên hoặc lời mời hợp lệ để xem chi tiết. Phạm vi hiển thị lớp không công khai đề nội bộ.

TEACHER được sửa tên, mô tả và `coverUrl`. OWNER có thể đổi chính sách. Khi OWNER gửi PUT, bỏ `capacity` sẽ gỡ giới hạn. Sức chứa tính cả đội ngũ giảng dạy. Xem [quy trình lớp học](../../classroom.md).

Chi tiết lớp trả thêm `myRole` và `joinPending` theo tài khoản hiện tại. Khi `joinPending` là `true`, học viên đang chờ duyệt và không cần gửi lại yêu cầu.

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Tìm lớp công khai theo tên | `GET /api/classrooms` | Công khai | `search`, `page`, `size` | 200 `Page<Classroom>` |
| Tạo lớp và trở thành OWNER | `POST /api/classrooms` | Đã đăng nhập | — | 201 `Classroom` |
| Lớp tôi tham gia | `GET /api/classrooms/me` | Đã đăng nhập | `page`, `size` | 200 `Page<Classroom>` |
| Xem lớp | `GET /api/classrooms/{id}` | Theo phạm vi lớp | — | 200 `Classroom` |
| Sửa thông tin lớp | `PUT /api/classrooms/{id}` | OWNER hoặc TEACHER | — | 200 `Classroom` |
| Xóa lớp | `DELETE /api/classrooms/{id}` | OWNER | — | 204 |
| Lưu trữ | `POST /api/classrooms/{id}/archive` | OWNER | — | 204 |
| Khôi phục | `POST /api/classrooms/{id}/restore` | OWNER | — | 204 |
| Đình chỉ | `POST /api/classrooms/{id}/suspend` | ADMIN | — | 204 |
| Gỡ đình chỉ | `POST /api/classrooms/{id}/unsuspend` | ADMIN | — | 204 |
| Xem nhật ký hoạt động | `GET /api/classrooms/{id}/audit-logs` | OWNER | `page`, `size` | 200 `Page<ClassroomAuditResponse>` |

## Ví dụ request

### Tạo lớp và trở thành OWNER

`POST /api/classrooms`

```json
{
  "name": "CodeForge 2026",
  "description": "Lớp thực hành API",
  "visibility": "PRIVATE",
  "joinPolicy": "INVITE_ONLY",
  "capacity": 30,
  "leaderboard": "ALWAYS"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `name*` (String), `description` (String), `coverUrl` (String), `visibility` (ClassroomVisibility), `joinPolicy` (ClassroomJoinPolicy), `capacity` (Integer), `leaderboard` (LeaderboardVisibility).

### Sửa thông tin lớp

`PUT /api/classrooms/{id}`

```json
{
  "name": "CodeForge 2026",
  "description": "Lớp thực hành API",
  "visibility": "PRIVATE",
  "joinPolicy": "INVITE_ONLY",
  "capacity": 30,
  "leaderboard": "ALWAYS"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `name*` (String), `description` (String), `coverUrl` (String), `visibility` (ClassroomVisibility), `joinPolicy` (ClassroomJoinPolicy), `capacity` (Integer), `leaderboard` (LeaderboardVisibility).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `Classroom` | `id`, `name`, `description`, `coverUrl`, `visibility`, `joinPolicy`, `capacity`, `leaderboard`, `status`, `createdAt` |
| `ClassroomAuditResponse` | `id`, `actorId`, `action`, `targetId`, `createdAt` |
