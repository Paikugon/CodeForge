package com.codeforge.backend.assignment;

import com.codeforge.backend.assignment.dto.AssignmentRequest;
import com.codeforge.backend.assignment.model.Assignment;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

import static com.codeforge.backend.assignment.enums.AssignmentStatus.*;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AssignmentStatusTests {
    @Test
    void changesAtExactBoundariesWithoutScheduledTasks() {
        var start = OffsetDateTime.parse("2026-12-15T08:00:00+07:00");
        var due = start.plusHours(1);
        var end = due.plusMinutes(10);
        var a = new Assignment(1, 2, new AssignmentRequest("Exam", null, null, null,
                start, due, end, true, null, null, null));
        assertEquals(DRAFT, a.statusAt(start));
        a.publish(start.minusDays(1));
        assertEquals(SCHEDULED, a.statusAt(start.minusSeconds(1)));
        assertEquals(OPEN, a.statusAt(start));
        assertEquals(LATE, a.statusAt(due));
        assertEquals(CLOSED, a.statusAt(end));
    }
}
