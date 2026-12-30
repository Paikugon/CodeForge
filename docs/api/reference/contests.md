# Kỳ thi ICPC cá nhân

[Mục lục và quy ước](../README.md)

Tất cả endpoint yêu cầu đăng nhập. Dùng tiền tố `/api/contests`. ID đề là ID trong kho Practice, không phải chữ cái trên bảng điểm.

| HTTP | Đường dẫn sau tiền tố | Quyền | Thành công |
|---|---|---|---|
| GET | `?page=0` | Mọi tài khoản | 200, trang 20 kỳ thi theo giờ bắt đầu giảm dần |
| POST | Đường dẫn gốc | ADMIN | 201, thông tin kỳ thi |
| GET | `/{id}` | Mọi tài khoản | 200, chi tiết, giờ server, đăng ký của tôi, đề và bảng điểm |
| POST | `/{id}/register` | Mọi tài khoản trước giờ kết thúc | 204, đăng ký lại không tạo bản ghi trùng |
| POST | `/{id}/problems/{problem}/submissions` | Thí sinh đã đăng ký, trong giờ thi | 201, `SubmissionResponse` |
| GET | `/{id}/problems/{problem}/submissions?page=0` | Chính người nộp | 200, trang 15 bài mới nhất trước |
| GET | `/{id}/submissions/{submission}` | Chính người nộp | 200, `SubmissionResponse` |
| POST | `/{id}/problems/{problem}/rejudge` | ADMIN | 200, `queued`, `deferred`, `pending` trong phạm vi kỳ thi |

## Tạo kỳ thi

`POST /api/contests`

```json
{
  "title": "Round 1",
  "startsAt": "2027-01-12T09:00:00+07:00",
  "endsAt": "2027-01-12T12:00:00+07:00",
  "problemIds": [42, 17]
}
```

Tên tối đa 160 ký tự. Chọn 1–26 đề công khai đã có bộ test, không trùng ID. Thứ tự trong mảng tương ứng A–Z. Giờ kết thúc phải sau giờ bắt đầu và sau thời điểm tạo. Kỳ thi hiển thị ngay sau khi tạo.

## Nộp bài

`POST /api/contests/1/problems/42/submissions`

```json
{"language":"python","sourceCode":"print(sum(map(int, input().split())))"}
```

Dùng `cpp`, `java` hoặc `python`, tối đa 100.000 ký tự. Server nhận bài từ giờ bắt đầu đến trước giờ kết thúc. Trả 403 nếu chưa đăng ký, 409 nếu ngoài giờ thi, 404 nếu đề không thuộc kỳ thi. Áp dụng [giới hạn tần suất](submissions.md#giới-hạn-tần-suất) chung. Chạy thử dùng endpoint Practice của đề. Bài thi có lịch sử riêng và không tính vào thống kê Practice. Chi tiết không trả dữ liệu test sai hay lỗi nội bộ Judge.

## Bảng điểm và cập nhật đề

Chi tiết trả `contest`, `serverTime`, `registered`, `problems`, `standings`. Dùng `?standings=false` để bỏ qua tính điểm khi đang giải bài. Các trạng thái là `UPCOMING`, `RUNNING`, `ENDED`. Trước giờ mở, danh sách đề rỗng. Các đề gốc vẫn công khai trong Practice, nên dùng bản này cho thi luyện tập.

Mỗi dòng có `userId`, `username`, `solved`, `penalty` và `cells` theo ID đề. Mỗi ô ghi số lần sai, phút AC đầu tiên và cờ chờ chấm. Xếp theo số bài giải giảm dần, sau đó tổng phạt tăng dần. Mỗi bài giải được cộng số phút tròn từ giờ bắt đầu đến khi nộp bài AC đầu tiên và 20 phút mỗi lần sai trước đó. Bỏ qua CE, SE, lỗi hệ thống và các lượt sau AC. Người bằng điểm và phạt đồng hạng.

Nội dung và cấu hình chấm dùng chung với đề gốc. Sau khi sửa test, SPJ hoặc giới hạn, ADMIN chủ động chấm lại từng đề trong từng kỳ thi bị ảnh hưởng. Kết quả cũ bị xóa khi xếp hàng lại. Bảng điểm tính lại theo kết quả hiện có, kể cả sau khi hết giờ.
