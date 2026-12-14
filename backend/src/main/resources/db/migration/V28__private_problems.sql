ALTER TABLE problems
    ADD COLUMN visibility VARCHAR(12) NOT NULL DEFAULT 'PUBLIC';
ALTER TABLE problems DROP CONSTRAINT ck_problems_status;
ALTER TABLE problems
    ADD CONSTRAINT ck_problem_visibility_status CHECK (
        (visibility = 'PUBLIC' AND status IN ('DRAFT', 'PENDING_REVIEW', 'PUBLISHED', 'REJECTED', 'DISABLED'))
        OR (visibility = 'PRIVATE' AND revision_of IS NULL AND created_by IS NOT NULL
            AND status IN ('DRAFT', 'READY', 'DISABLED'))
    );

CREATE INDEX idx_problems_author_visibility ON problems(created_by, visibility, id);
