# Thành viên, lời mời và xét duyệt

[Mục lục và quy ước](../README.md)

`target` là ID người dùng, `key` là ID lời mời, `request` là ID yêu cầu. Mời trực tiếp bằng `targetEmail` của tài khoản đang hoạt động hoặc `targetUserId`, chỉ dùng một trong hai. Lời mời xuất hiện trong CodeForge, chỉ tài khoản đó dùng được một lần. Hệ thống không gửi thư điện tử. Bỏ cả hai trường để tạo mã chung với `maxUses` và `expiresAt` tùy chọn. Dùng giá trị `code` trong phản hồi để xem trước và tham gia.

OPEN trả ACTIVE, APPROVAL_REQUIRED trả PENDING. PRIVATE hoặc INVITE_ONLY cần mã mời. Người mới vào lớp có vai trò STUDENT. Chỉ OWNER được đổi vai trò sang STUDENT, ASSISTANT hoặc TEACHER. Chuyển OWNER qua API riêng. TEACHER chỉ xử lý học viên khi loại, cấm hoặc gỡ cấm. Gỡ cấm chuyển về REMOVED, người dùng cần tham gia lại.

Khi xem trước hoặc dùng mã, HTTP 403 kèm `CODE_CLASSROOM_INVITE_EXPIRED`, `CODE_CLASSROOM_INVITE_REVOKED` hoặc `CODE_CLASSROOM_INVITE_EXHAUSTED` cho biết mã hết hạn, bị thu hồi hoặc hết lượt. Tài khoản không đúng người nhận chỉ nhận lỗi từ chối truy cập chung.

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Danh sách thành viên | `GET /api/classrooms/{id}/members` | Thành viên lớp | `page`, `size` | 200 `Page<ClassroomMemberResponse>` |
| Chuyển quyền sở hữu | `POST /api/classrooms/{id}/transfer-ownership` | OWNER | — | 204 |
| Đổi vai trò thành viên | `PATCH /api/classrooms/{id}/members/{target}/role` | OWNER | — | 204 |
| Rời lớp | `POST /api/classrooms/{id}/leave` | Thành viên trừ OWNER | — | 204 |
| Loại khỏi lớp | `DELETE /api/classrooms/{id}/members/{target}` | OWNER hoặc TEACHER | — | 204 |
| Cấm tham gia | `POST /api/classrooms/{id}/members/{target}/ban` | OWNER hoặc TEACHER | — | 204 |
| Gỡ cấm | `POST /api/classrooms/{id}/members/{target}/unban` | OWNER hoặc TEACHER | — | 204 |
| Tạo mã mời | `POST /api/classrooms/{id}/invites` | OWNER hoặc TEACHER | — | 201 `ClassroomInvite` |
| Liệt kê mã mời của lớp | `GET /api/classrooms/{id}/invites` | OWNER hoặc TEACHER | `page`, `size` | 200 `Page<ClassroomInvite>` |
| Lời mời gửi tới tôi | `GET /api/classrooms/me/invites` | Đã đăng nhập | `page`, `size` | 200 `Page<ClassroomInvite>` |
| Thu hồi mã mời | `DELETE /api/classrooms/{id}/invites/{key}` | OWNER hoặc TEACHER | — | 204 |
| Xem trước lớp qua mã | `POST /api/classrooms/preview-by-code` | Đã đăng nhập | — | 200 `Classroom` |
| Tham gia bằng mã | `POST /api/classrooms/join-by-code` | Đã đăng nhập | — | 200 `AdmissionResponse` |
| Xin tham gia trực tiếp | `POST /api/classrooms/{id}/join` | Đã đăng nhập | — | 200 `AdmissionResponse` |
| Danh sách yêu cầu | `GET /api/classrooms/{id}/join-requests` | OWNER hoặc TEACHER | `page`, `size` | 200 `Page<JoinRequestResponse>` |
| Duyệt yêu cầu | `POST /api/classrooms/{id}/join-requests/{request}/approve` | OWNER hoặc TEACHER | — | 204 |
| Từ chối yêu cầu | `POST /api/classrooms/{id}/join-requests/{request}/reject` | OWNER hoặc TEACHER | — | 204 |

## Ví dụ request

### Chuyển quyền sở hữu

`POST /api/classrooms/{id}/transfer-ownership`

```json
{
  "userId": 23
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `userId*` (long).

### Đổi vai trò thành viên

`PATCH /api/classrooms/{id}/members/{target}/role`

```json
{
  "role": "ASSISTANT"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `role*` (ClassroomRole).

### Tạo mã mời

`POST /api/classrooms/{id}/invites`

```json
{
  "targetEmail": "student@example.com"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `targetEmail` (String), `targetUserId` (Long), `expiresAt` (OffsetDateTime), `maxUses` (Integer).

### Xem trước lớp qua mã

`POST /api/classrooms/preview-by-code`

```json
{
  "code": "ABC123"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `code*` (String).

### Tham gia bằng mã

`POST /api/classrooms/join-by-code`

```json
{
  "code": "ABC123"
}
```

Trường dữ liệu (\* bắt buộc theo DTO) — `code*` (String).

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `ClassroomMemberResponse` | `userId`, `username`, `role`, `state` |
| `ClassroomInvite` | `id`, `classroomId`, `code`, `targetUserId`, `expiresAt`, `maxUses`, `uses`, `revoked` |
| `Classroom` | `id`, `name`, `description`, `coverUrl`, `visibility`, `joinPolicy`, `capacity`, `leaderboard`, `status`, `createdAt` |
| `AdmissionResponse` | `classroomId`, `state` |
| `JoinRequestResponse` | `id`, `userId`, `username`, `createdAt` |
