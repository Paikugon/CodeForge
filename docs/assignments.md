# Bài tập trong lớp

Các API dưới đây yêu cầu JWT. Chủ lớp và giáo viên quản lý bài tập khi lớp đang hoạt động. Trợ giảng được xem trước, kể cả bản nháp. Học viên chỉ thấy bài tập đã công bố dành cho mình.

## Tạo bài tập

Gửi `POST /api/classrooms/{classroomId}/assignments` với nội dung như ví dụ sau. Thay các ID bằng ID học viên và đề thực tế.

```json
{
  "title": "Luyện tập tuần 1",
  "description": "Hoàn thành hai bài theo thứ tự.",
  "audience": "SELECTED_MEMBERS",
  "recipientIds": [12, 23],
  "opensAt": "2027-01-08T08:00:00+07:00",
  "dueAt": "2027-01-10T18:00:00+07:00",
  "allowLate": true,
  "closesAt": "2027-01-11T18:00:00+07:00",
  "languages": ["CPP", "PYTHON"],
  "maxAttempts": 3,
  "problems": [
    {"problemId": 42, "points": 40},
    {"problemId": 56, "points": 60}
  ]
}
```

- Mặc định `ALL_MEMBERS` áp dụng cho toàn lớp, kể cả học viên vào sau. Bỏ qua `recipientIds` trong trường hợp này. Với `SELECTED_MEMBERS`, danh sách phải gồm ít nhất một học viên đang hoạt động trong lớp.
- Bản nháp có thể chỉ có tiêu đề. Khi công bố cần ít nhất một đề. Mỗi đề xuất hiện một lần và có điểm nguyên dương. Thứ tự trong mảng quyết định thứ tự hiển thị. Tổng điểm được tính từ các đề.
- Chọn đề gốc `PUBLISHED` từ kho chung hoặc [đề nội bộ](classroom-problems.md) ở trạng thái `READY` của chính lớp đó. Bài tập tham chiếu đề hiện tại. Nếu tác giả cập nhật đề công khai qua revision, nội dung bài tập cũng thay đổi.
- Khi còn liên kết với bài tập, kể cả bản nháp hoặc lớp lưu trữ, không thể xóa đề hoặc đưa đề riêng về nháp. Liên kết trong lớp đã xóa mềm chỉ được gỡ nếu chưa có bài nộp.
- Bỏ trống `languages` để dùng mọi ngôn ngữ hỗ trợ (`CPP`, `JAVA`, `PYTHON`). Bỏ trống `maxAttempts` để không giới hạn lượt nộp mỗi đề. Các giới hạn được kiểm tra khi nộp.

## Quản lý và truy cập

| API | Cách dùng |
|---|---|
| `GET /api/classrooms/{classroomId}/assignments` | Trả trang bài tập mới nhất trước. Mặc định `page=0&size=20`, tối đa 100 mục mỗi trang. |
| `GET /api/assignments/{id}` | Xem chi tiết. Danh sách người nhận chỉ dành cho chủ lớp, giáo viên và trợ giảng. |
| `PUT /api/assignments/{id}` | Thay toàn bộ cấu hình, gồm mảng đề theo thứ tự mới và người nhận. |
| `POST /api/assignments/{id}/publish` | Kiểm tra lại người nhận và các đề rồi công bố. |
| `GET /api/assignments/{id}/problems/{problemId}` | Xem đề và testcase mẫu qua bài tập. Không cấp quyền xem đề riêng trên API kho đề. |
| `POST /api/assignments/{id}/close` | Đóng thủ công bài đang mở hoặc đang nhận bài muộn. |
| `POST /api/assignments/{id}/reopen` | Gỡ đóng thủ công khi lịch còn hiệu lực. Nếu đã hết hạn, gửi `deadline` mới trong tương lai. |
| `POST /api/assignments/{id}/archive` | Lưu trữ bài đã đóng. Không cho chỉnh sửa hoặc mở lại. |
| `DELETE /api/assignments/{id}` | Xóa bài tập và các liên kết, giữ nguyên đề gốc. |

Khi công bố, bài mở ngay nếu bỏ qua `opensAt`. Trước giờ mở, học viên được giao chỉ xem thông tin cơ bản. Hướng dẫn, danh sách đề và nội dung đề được ẩn. Từ đúng `dueAt`, bài chuyển sang `CLOSED` hoặc `LATE` nếu cho nộp muộn. Bật `allowLate` cần có `dueAt`. Nếu không đặt `closesAt`, thời gian nộp muộn kéo dài đến khi đóng thủ công. Khi bài đã đóng hoặc lưu trữ, học viên được giao vẫn có thể xem lại nội dung.

## Nộp bài và thống kê

Học viên nộp qua `POST /api/assignments/{assignmentId}/problems/{problemId}/submissions` với `{"language":"cpp","sourceCode":"int main(){}"}`. API lấy lớp và đề từ liên kết bài tập, kiểm tra quyền học viên, giờ mở, ngôn ngữ và số lượt nộp. `late` ghi nhận tình trạng muộn lúc gửi. `attemptNumber` là số thứ tự lần gửi. Lần gặp lỗi hệ thống vẫn có số thứ tự nhưng không tiêu hao hạn mức.

Khi đã có bài nộp, không thể xóa bài tập hoặc dùng PUT để thay đề, thứ tự, điểm, người nhận, giờ mở, ngôn ngữ, số lượt, chính sách nộp muộn (`allowLate`) hoặc thời điểm đóng (`closesAt`). Giáo viên vẫn có thể cập nhật tiêu đề, hướng dẫn và hạn nộp (`dueAt`) trong phạm vi lịch hợp lệ. Nếu bài đã đóng, gia hạn bằng PUT vẫn giữ trạng thái `CLOSED`. Giáo viên cần gọi `POST /api/assignments/{id}/reopen` để nhận bài trở lại. Chỉ thao tác mở lại sau khi hết hạn mới được gia hạn `closesAt` đã khóa. Với bài cho nộp muộn, giữ nguyên `dueAt` để lượt nộp mới được tính là muộn.

- `GET /api/classrooms/{classroomId}/submissions` hỗ trợ `assignmentId`, `problemId`, `userId`, `page` và `size`. Học viên chỉ thấy bài của mình. Chủ lớp, giáo viên và trợ giảng xem được cả lớp.
- `GET /api/classrooms/{classroomId}/submissions/{id}` trả chi tiết theo quyền trong lớp.
- `GET /api/submissions` chỉ liệt kê bài luyện tập tự do của đề đang xuất bản ở kho chung. Các danh sách submission công khai theo người dùng cũng loại bài nộp lớp.

| Dữ liệu | Nộp trong lớp cho đề kho chung đang PUBLISHED | Nộp cho đề nội bộ |
|---|---|---|
| Tổng lượt chấm và tỷ lệ AC của đề kho chung | Có, theo quy tắc verdict hiện tại | Không |
| Số đề đã giải, số lượt AC, tổng lượt nộp và phân bố độ khó trên hồ sơ | Có | Không |
| Lịch sử toàn hệ thống và bài nộp gần đây công khai | Không | Không |
| Lịch sử cá nhân ở `/api/submissions/me` | Có | Không |
| Lịch sử trong lớp | Có | Có |

Khi cùng một người giải một đề trong nhiều lớp, mỗi bài nộp được tính một lần. Số đề đã giải và phân bố độ khó chỉ tính một lần cho mỗi ID đề.

## Điểm và tiến độ

Backend tính điểm từ kết quả chấm hiện tại của từng `assignmentProblemId`. Không cần bảng điểm riêng hoặc tác vụ tính lại. Một lượt luyện tự do hay lần giải cùng đề trong bài tập khác không đóng góp điểm cho bài tập này.

| API GET | Ai được xem | Kết quả |
|---|---|---|
| `/api/assignments/{id}/progress/me` | Học viên được giao, từ giờ mở | Điểm và trạng thái từng đề của chính mình |
| `/api/assignments/{id}/grades` | Chủ lớp, giáo viên, trợ giảng | Bảng điểm từng học viên và chi tiết từng đề |
| `/api/assignments/{id}/grades.csv` | Chủ lớp, giáo viên, trợ giảng | Toàn bộ bảng điểm bài tập ở định dạng CSV UTF-8 |
| `/api/assignments/{id}/statistics` | Chủ lớp, giáo viên, trợ giảng | Số người hoàn thành, chưa nộp, điểm trung bình và thống kê từng đề |
| `/api/assignments/{id}/leaderboard` | Người được xem bài, tùy cấu hình lớp | Hạng, ID, tên đăng nhập, điểm, điểm tối đa và số đề đã giải |
| `/api/classrooms/{id}/grades` | Chủ lớp, giáo viên, trợ giảng | Điểm tổng và điểm từng bài tập của mỗi học viên |
| `/api/classrooms/{id}/statistics` | Chủ lớp, giáo viên, trợ giảng | Số học viên, bài tập, lượt giao, lượt hoàn thành, lượt chưa nộp, số bài nộp và tỷ lệ hoàn thành |

Hai bảng điểm JSON và bảng xếp hạng nhận `page` từ 0 và `size` từ 1 đến 100, mặc định 20. CSV lấy tất cả học viên được giao bài. Sau các cột tổng hợp, mỗi cột `problem_<id>` ghi điểm một đề theo thứ tự trong bài tập.

### Cách tính điểm

Mỗi đề được cộng toàn bộ điểm đúng một lần nếu có ít nhất một submission `COMPLETED` với verdict `AC`. Điểm của đề chưa giải là 0. Lần nộp sai sau khi đã AC không làm mất điểm. Khi chấm lại, điểm thay đổi theo verdict hiện tại. Bài nộp muộn hợp lệ vẫn nhận đủ điểm. `acceptedLate` bằng true nếu chỉ có AC muộn. `lateSubmissions` đếm tất cả lượt gửi muộn.

Ví dụ, bài tập có hai đề 60 và 40 điểm. Học viên AC đề đầu hai lần rồi nộp sai một lần, chưa thử đề thứ hai. Kết quả là 60/100 điểm, giải 1/2 đề, có 3 lượt nộp và chưa hoàn thành bài tập.

| Trạng thái đề | Điều kiện theo thứ tự ưu tiên |
|---|---|
| `NOT_SUBMITTED` | Chưa có bài nộp |
| `ACCEPTED` | Đã có AC |
| `JUDGING` | Còn lượt chờ hoặc đang chấm |
| `ATTEMPTED` | Có kết quả chấm hợp lệ nhưng chưa AC |
| `SYSTEM_ERROR` | Các lượt nộp đều gặp lỗi hệ thống |

`submissions` đếm mọi lượt gửi. `usedAttempts` loại các lượt lỗi hệ thống. `acceptanceRate` là phần trăm số lượt AC trên số lượt đã chấm hợp lệ, không tính lượt chờ hoặc lỗi. Chưa có kết quả hợp lệ thì tỷ lệ là null. `solved` trong thống kê từng đề đếm số học viên đã giải, mỗi người một lần.

### Phạm vi thống kê và xếp hạng

- Chỉ tính học viên đang hoạt động, thuộc đối tượng nhận bài. Học viên chưa nộp vẫn có mặt với 0 điểm. Điểm trung bình là null nếu chưa có học viên được giao.
- Tổng hợp cả lớp chỉ lấy bài tập đã công bố và đến giờ mở, bao gồm bài đã đóng hoặc lưu trữ. Mỗi học viên có điểm tối đa riêng theo các bài được giao.
- Một lượt giao là một cặp học viên và bài tập. Hoàn thành khi giải hết các đề trong bài tập. `completionRate` bằng số lượt hoàn thành chia cho số lượt giao, tính theo phần trăm. Nếu chưa có lượt giao thì tỷ lệ là null.
- `DISABLED` tắt bảng xếp hạng. `ALWAYS` cho xem từ khi mở bài. `AFTER_DEADLINE` cho xem từ `dueAt`, kể cả khi còn nhận bài muộn. Nếu không có `dueAt`, bảng hiện khi bài đóng hoặc lưu trữ.
- Xếp theo tổng điểm giảm dần. Người bằng điểm đồng hạng, ví dụ 1, 1, 3. Trong cùng hạng, thứ tự hiển thị theo ID học viên tăng dần.
