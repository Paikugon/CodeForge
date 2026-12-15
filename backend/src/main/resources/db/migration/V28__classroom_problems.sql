ALTER TABLE problems ADD COLUMN classroom_id BIGINT REFERENCES classrooms(id);
ALTER TABLE problems DROP CONSTRAINT ck_problems_status;
ALTER TABLE problems ADD CONSTRAINT ck_problems_status CHECK (
    (classroom_id IS NULL AND status IN ('DRAFT', 'PENDING_REVIEW', 'PUBLISHED', 'REJECTED', 'DISABLED'))
    OR (classroom_id IS NOT NULL AND revision_of IS NULL AND status IN ('DRAFT', 'READY', 'DISABLED'))
);

CREATE INDEX idx_problems_classroom ON problems(classroom_id, status, id);
