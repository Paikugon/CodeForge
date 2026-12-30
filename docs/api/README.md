# CodeForge REST API

Tài liệu gồm 114 endpoint chia theo 14 chức năng. Mỗi trang liệt kê quyền truy cập, tham số query, mã HTTP thành công, dữ liệu trả về và ví dụ cho request có body.

| Chức năng | Số endpoint |
|---|---:|
| [Đăng nhập và trạng thái hệ thống](reference/auth.md) | 3 |
| [Hồ sơ và quản trị người dùng](reference/users.md) | 7 |
| [Tạo và quản lý lớp](reference/classrooms.md) | 11 |
| [Thành viên, lời mời và xét duyệt](reference/members.md) | 17 |
| [Giao bài và làm bài](reference/assignments.md) | 10 |
| [Điểm, thống kê và xếp hạng](reference/grades.md) | 7 |
| [Kho đề và soạn đề](reference/problems.md) | 12 |
| [Đề riêng của lớp](reference/class-problems.md) | 4 |
| [Duyệt và sửa đề đã công bố](reference/review.md) | 5 |
| [Testcase và đồng bộ dữ liệu](reference/test-cases.md) | 13 |
| [Thẻ phân loại đề](reference/tags.md) | 5 |
| [Nộp bài và lịch sử kho chung](reference/submissions.md) | 6 |
| [Nộp bài và lịch sử trong lớp](reference/class-submissions.md) | 6 |
| [Kỳ thi ICPC cá nhân](reference/contests.md) | 8 |

## Gọi API lần đầu

Backend local dùng `http://localhost:8081`. Các đường dẫn trong tài liệu đã gồm tiền tố `/api`. [Đăng nhập](reference/auth.md) bằng email, lưu `accessToken` rồi kiểm tra tài khoản hiện tại bằng lệnh sau.

```bash
curl -H "Authorization: Bearer $TOKEN" http://localhost:8081/api/users/profile/me
```

Khi thử với hai tài khoản, giữ token giáo viên và học viên riêng. Kiểm tra `id` từ hồ sơ và đối chiếu với `userId` trong danh sách thành viên. Vai trò ADMIN của hệ thống không tự cấp quyền OWNER hoặc TEACHER trong lớp.

## Ví dụ giao bài và nhận bài

| Bước | Người thực hiện | Thao tác |
|---|---|---|
| 1 | Giáo viên | [Tạo lớp](reference/classrooms.md) và lưu `id` làm `classroomId` |
| 2 | Chủ lớp | [Tạo lời mời](reference/members.md) với `targetEmail` của học viên |
| 3 | Học viên | Gửi mã qua `POST /api/classrooms/join-by-code` và kiểm tra `state` là ACTIVE |
| 4 | Giáo viên | Chọn đề PUBLISHED từ [kho chung](reference/problems.md) hoặc chuẩn bị [đề riêng READY](reference/class-problems.md) |
| 5 | Giáo viên | [Tạo bài tập](reference/assignments.md) rồi gọi `POST /api/assignments/{id}/publish` |
| 6 | Học viên | Mở đề qua bài tập, [nộp lời giải](reference/class-submissions.md) và lấy kết quả bằng ID lượt nộp |
| 7 | Giáo viên | [Xem bảng điểm hoặc tải CSV](reference/grades.md) |

## Quy ước dữ liệu

- Thay các biến trong ngoặc nhọn bằng ID thực. ID trong ví dụ chỉ để minh họa. Với JSON, gửi `Content-Type: application/json`. Hai API nhập testcase dùng multipart.
- Dấu `*` bên cạnh tên trường đánh dấu trường bắt buộc theo khai báo request. Bỏ dấu này khi gửi JSON. Một số trường có điều kiện tùy trạng thái và chính sách.
- `Long` và `Integer` là số nguyên, `Boolean` nhận true hoặc false. `OffsetDateTime` có múi giờ, ví dụ `2027-01-10T18:00:00+07:00`. Các trường trả về có thể bị lược bỏ tùy quyền, trạng thái hoặc giá trị null.
- `List<T>` là mảng. `Page<T>` trả danh sách trong `content`. Trang đầu là `page=0`, thông thường `size=20`. Các API hỗ trợ `sort` dùng cú pháp như `sort=createdAt,desc` nếu có trường tương ứng.

Ví dụ rút gọn cho một trang trống

```json
{"content":[],"number":0,"size":20,"totalElements":0,"totalPages":0}
```

## Mã HTTP thường gặp

| HTTP | Ý nghĩa và cách xử lý |
|---|---|
| 200 / 201 | Thành công / đã tạo tài nguyên. Với bài nộp, đọc lại kết quả sau khi chấm. |
| 204 | Thành công, không đọc JSON từ body. |
| 400 | Kiểm tra tham số, body và `fieldErrors` nếu có. |
| 401 | Thiếu token, token hết hạn hoặc không hợp lệ. |
| 403 | Kiểm tra tài khoản, vai trò hệ thống và vai trò trong lớp. |
| 404 | Tài nguyên không tồn tại hoặc nằm ngoài phạm vi được xem. |
| 409 | Đọc lại trạng thái trước khi gửi lại, ví dụ khi hết lượt nộp hoặc bản duyệt đã thay đổi. |
| 503 | Kiểm tra dịch vụ phụ thuộc, ví dụ khi đồng bộ testcase thất bại. |

Khi backend trả `ApiErrorResponse`, các trường gồm `timestamp`, `status`, `error`, `message`, `path` và `fieldErrors`. Lỗi từ lớp xác thực có thể dùng cấu trúc khác.
