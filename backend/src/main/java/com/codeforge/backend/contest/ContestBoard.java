package com.codeforge.backend.contest;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
class ContestBoard {
    private final JdbcTemplate jdbc;

    ContestBoard(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    record Cell(int wrong, Long minute, boolean pending) {}
    record Row(long userId, String username, int solved, long penalty, Map<Long, Cell> cells) {}

    List<Row> standings(Contest contest) {
        var rows = new ArrayList<Row>();
        // Read only scoring fields. Submission time, never worker completion time, determines order.
        jdbc.query("""
                select e.user_id, u.username, s.problem_id, s.created_at, s.status, s.verdict
                from contest_entries e join users u on u.id = e.user_id
                left join submissions s on s.contest_id = e.contest_id and s.user_id = e.user_id
                where e.contest_id = ?
                order by e.user_id, s.created_at, s.id
                """, rs -> {
            long user = rs.getLong(1);
            if (rows.isEmpty() || rows.getLast().userId() != user)
                rows.add(new Row(user, rs.getString(2), 0, 0, new HashMap<>()));
            long problem = rs.getLong(3);
            if (rs.wasNull()) return;
            var row = rows.getLast();
            var cell = row.cells().getOrDefault(problem, new Cell(0, null, false));
            if (cell.minute() != null) return;
            String status = rs.getString(5);
            String verdict = rs.getString(6);
            if ("JUDGING".equals(status) || "PENDING".equals(status)) {
                row.cells().put(problem, new Cell(cell.wrong(), null, true));
            } else if ("COMPLETED".equals(status) && verdict != null) {
                if ("AC".equals(verdict)) {
                    long minute = Duration.between(contest.startsAt, rs.getObject(4, OffsetDateTime.class)).toMinutes();
                    row.cells().put(problem, new Cell(cell.wrong(), minute, cell.pending()));
                    rows.set(rows.size() - 1, new Row(user, row.username(), row.solved() + 1,
                            row.penalty() + minute + 20L * cell.wrong(), row.cells()));
                } else if (!"CE".equals(verdict) && !"SE".equals(verdict)) {
                    row.cells().put(problem, new Cell(cell.wrong() + 1, null, cell.pending()));
                }
            }
        }, contest.id);
        rows.sort(Comparator.comparingInt(Row::solved).reversed()
                .thenComparingLong(Row::penalty).thenComparing(Row::username));
        return rows;
    }
}
