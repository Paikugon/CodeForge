package com.codeforge.backend.submission;

import java.sql.DriverManager;
import java.sql.SQLIntegrityConstraintViolationException;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ScriptUtils;

import static org.junit.jupiter.api.Assertions.*;

class SubmissionContextMigrationTests {
    @Test
    void migratesExistingPracticeAndAssignmentRows() throws Exception {
        try (var db = DriverManager.getConnection("jdbc:h2:mem:context_migration;MODE=PostgreSQL");
             var sql = db.createStatement()) {
            sql.execute("create table assignment_problems(id bigint primary key)");
            sql.execute("create table submissions(id bigint primary key, user_id bigint)");
            sql.execute("insert into assignment_problems values (3)");
            sql.execute("insert into submissions values (1, 1)");
            ScriptUtils.executeSqlScript(db, new ClassPathResource("db/migration/V30__assignment_submissions.sql"));
            sql.execute("insert into submissions values (2, 1, 3, false, 1)");
            ScriptUtils.executeSqlScript(db, new ClassPathResource("db/migration/V31__submission_context.sql"));

            try (var rows = sql.executeQuery("select submission_context from submissions order by id")) {
                assertTrue(rows.next());
                assertEquals("PRACTICE", rows.getString(1));
                assertTrue(rows.next());
                assertEquals("ASSIGNMENT", rows.getString(1));
            }
            assertThrows(SQLIntegrityConstraintViolationException.class, () ->
                    sql.execute("update submissions set submission_context='ASSIGNMENT' where id=1"));
        }
    }
}
