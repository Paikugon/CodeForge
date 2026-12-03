ALTER TABLE problems
    ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT 'PUBLISHED',
    ADD COLUMN reviewed_by BIGINT,
    ADD COLUMN reviewed_at TIMESTAMPTZ,
    ADD COLUMN review_note TEXT;

UPDATE problems
SET status = CASE
    WHEN enabled THEN 'PUBLISHED'
    ELSE 'DISABLED'
END;

ALTER TABLE problems
    DROP COLUMN enabled;

ALTER TABLE problems
    ADD CONSTRAINT fk_problems_reviewed_by
        FOREIGN KEY (reviewed_by) REFERENCES users(id) ON DELETE SET NULL,
    ADD CONSTRAINT ck_problems_status
        CHECK (status IN (
            'DRAFT',
            'PENDING_REVIEW',
            'PUBLISHED',
            'REJECTED',
            'DISABLED'
        ));

CREATE INDEX idx_problems_status ON problems(status);