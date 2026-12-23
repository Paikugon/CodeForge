# Điểm, thống kê và xếp hạng

[Mục lục và quy ước](../README.md)

Mỗi đề được trọn điểm một lần khi có kết quả COMPLETED và AC trong đúng bài tập. Nộp sai sau khi đã AC không làm mất điểm. Lượt luyện tập bên ngoài không cộng điểm. Xem [cách tính điểm](../../assignments.md).

`leaderboard` của lớp có các lựa chọn DISABLED, AFTER_DEADLINE, ALWAYS. CSV dùng UTF-8, không phân trang và có cột `problem_<id>` cho từng đề. Trong đường dẫn `/classrooms/{id}`, ID là ID lớp.

## Endpoint

| Thao tác | HTTP và đường dẫn | Quyền | Query | Thành công |
|---|---|---|---|---|
| Tiến độ của tôi | `GET /api/assignments/{id}/progress/me` | STUDENT được giao | — | 200 `AssignmentGrade` |
| Bảng điểm bài tập | `GET /api/assignments/{id}/grades` | OWNER, TEACHER hoặc ASSISTANT | `page`, `size` | 200 `Page<AssignmentGrade>` |
| Thống kê bài tập | `GET /api/assignments/{id}/statistics` | OWNER, TEACHER hoặc ASSISTANT | — | 200 `AssignmentStatistics` |
| Xếp hạng theo chính sách lớp | `GET /api/assignments/{id}/leaderboard` | Người được xem bài | `page`, `size` | 200 `Page<LeaderboardEntry>` |
| Bảng điểm lớp | `GET /api/classrooms/{id}/grades` | OWNER, TEACHER hoặc ASSISTANT | `page`, `size` | 200 `Page<ClassroomGrade>` |
| Thống kê lớp | `GET /api/classrooms/{id}/statistics` | OWNER, TEACHER hoặc ASSISTANT | — | 200 `ClassroomStatistics` |
| Tải toàn bộ bảng điểm bài tập | `GET /api/assignments/{id}/grades.csv` | OWNER, TEACHER hoặc ASSISTANT | — | 200 `CSV UTF-8` |

## Dữ liệu trả về

| Kiểu | Các trường |
|---|---|
| `AssignmentGrade` | `rank` (chỉ có giá trị ở bảng điểm bài tập), `assignmentId`, `userId`, `username`, `points`, `maxPoints`, `solved`, `problemCount`, `submissions`, `completed`, `problems` |
| `AssignmentStatistics` | `assignmentId`, `students`, `completed`, `notSubmitted`, `submissions`, `maxPoints`, `averagePoints`, `problems` |
| `LeaderboardEntry` | `rank`, `userId`, `username`, `points`, `maxPoints`, `solved` |
| `ClassroomGrade` | `userId`, `username`, `points`, `maxPoints`, `completed`, `assigned`, `submissions`, `assignments` |
| `ClassroomStatistics` | `classroomId`, `students`, `assignments`, `assigned`, `completed`, `notSubmitted`, `submissions`, `completionRate` |
| `ProblemGrade` | `assignmentProblemId`, `problemId`, `title`, `maxPoints`, `points`, `status`, `submissions`, `usedAttempts`, `pending`, `systemErrors`, `accepted`, `lateSubmissions`, `acceptedLate` |
| `ProblemStatistics` | `problemId`, `title`, `maxPoints`, `solved`, `notSubmitted`, `submissions`, `lateSubmissions`, `pending`, `systemErrors`, `judged`, `accepted`, `acceptanceRate` |
| `AssignmentScore` | `assignmentId`, `title`, `points`, `maxPoints`, `completed`, `submissions` |

Bảng điểm bài tập và bảng xếp hạng sắp theo tổng điểm giảm dần trước khi phân trang. Học viên bằng điểm đồng hạng, sắp theo ID tăng dần.
