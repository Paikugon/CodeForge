# Lớp học và nhóm học tập

API dùng tiền tố `/api/classrooms`. Chỉ danh sách công khai và thông tin cơ bản của lớp công khai hoặc không niêm yết cho phép truy cập ẩn danh. Các thao tác khác cần JWT. Quyền trong lớp lấy từ bảng `classroom_members`.

## Phân trang

Các API GET liệt kê lớp công khai, lớp của tôi, thành viên, yêu cầu tham gia, mã mời của lớp, lời mời trực tiếp và nhật ký đều nhận `page` (từ 0, mặc định 0) và `size` (1–100, mặc định 20). Tham số không hợp lệ trả HTTP 400.

Phản hồi là một đối tượng. Client đọc danh sách từ `content` thay cho mảng ở cấp gốc. Các trường `number`, `size`, `totalElements` và `totalPages` cho biết trang hiện tại, kích thước trang, tổng số kết quả và tổng số trang sau khi lọc.

## Tạo và tìm lớp

Gửi `POST /api/classrooms` với nội dung tối thiểu `{"name":"C++ cơ bản"}`. Lớp mới mặc định dùng `PRIVATE`, `INVITE_ONLY`, bảng xếp hạng `DISABLED` và không giới hạn số thành viên. Người tạo là `OWNER`.

Ví dụ lớp công khai có xét duyệt

```json
{
  "name": "C++ cơ bản",
  "description": "Luyện tập theo tuần",
  "visibility": "PUBLIC",
  "joinPolicy": "APPROVAL_REQUIRED",
  "capacity": 31,
  "leaderboard": "AFTER_DEADLINE"
}
```

- `GET /api/classrooms?search=C&page=0&size=20` tìm lớp công khai đang hoạt động theo tên.
- `GET /me` trả các lớp đang tham gia, gồm lớp đã lưu trữ.
- `GET /{id}` trả thông tin lớp và `myRole` của người xem (null nếu chưa là thành viên). Lớp `UNLISTED` truy cập được qua đường dẫn.
- `PUT /{id}` cập nhật thông tin. Giáo viên được sửa tên, mô tả và `coverUrl`. Chỉ chủ lớp được đổi chính sách. Khi chủ lớp gửi PUT, bỏ trống `capacity` sẽ bỏ giới hạn. Sức chứa tính cả chủ lớp và giáo viên.

## Tham gia

- `POST /{id}/join` trả `ACTIVE` cho lớp mở hoặc `PENDING` khi cần duyệt. Lớp `PRIVATE` hoặc `INVITE_ONLY` yêu cầu mã.
- Chủ lớp và giáo viên dùng `GET /{id}/join-requests`, sau đó `POST /{id}/join-requests/{requestId}/approve` hoặc `/reject`. Nếu lớp đầy, yêu cầu vẫn chờ duyệt.
- `POST /{id}/invites` nhận `{}` để tạo mã dùng chung. Có thể truyền `expiresAt` theo ISO 8601 kèm múi giờ và `maxUses`. Có `targetUserId` thì mã dành riêng cho tài khoản đó và dùng một lần.
- `GET /{id}/invites` liệt kê mã. `DELETE /{id}/invites/{inviteId}` thu hồi mã. Tạo mã mới không tự thu hồi mã cũ.
- `GET /me/invites` trả lời mời trực tiếp còn hiệu lực. Gửi `{"code":"..."}` đến `POST /preview-by-code` để xem trước và `POST /join-by-code` để tham gia. Mã hợp lệ cho phép tham gia ngay cả khi lớp có xét duyệt.

## Quản trị

- `GET /{id}/members` trả thành viên. Chủ lớp và giáo viên thấy cả người bị cấm.
- Chủ lớp dùng `PATCH /{id}/members/{userId}/role` với `{"role":"TEACHER"}`, `ASSISTANT` hoặc `STUDENT`. Dùng `POST /{id}/transfer-ownership` với `{"userId":42}` để chuyển quyền cho thành viên đang hoạt động. Chủ cũ trở thành giáo viên.
- `POST /{id}/leave` để rời lớp. Chủ lớp phải chuyển quyền trước.
- `DELETE /{id}/members/{userId}` xóa thành viên. `POST /{id}/members/{userId}/ban` cấm và `/unban` gỡ cấm. Giáo viên chỉ quản lý học viên. Người được gỡ cấm phải tham gia lại.
- Chủ lớp dùng `POST /{id}/archive` để lưu trữ, `POST /{id}/restore` để mở lại và `DELETE /{id}` để xóa mềm. `GET /{id}/audit-logs` trả các sự kiện theo thứ tự mới nhất trước.
- ADMIN dùng `POST /{id}/suspend` để đình chỉ lớp đang hoạt động và `POST /{id}/unsuspend` để mở lại. Vai trò hệ thống không tự cấp quyền xem danh sách thành viên.
