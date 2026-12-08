ALTER TABLE problems
    ADD COLUMN revision_of BIGINT UNIQUE REFERENCES problems(id),
    ADD COLUMN proposed_slug VARCHAR(255),
    ADD CONSTRAINT ck_problem_revision CHECK (
        (revision_of IS NULL AND proposed_slug IS NULL)
        OR (revision_of IS NOT NULL AND proposed_slug IS NOT NULL
            AND status IN ('DRAFT', 'PENDING_REVIEW', 'REJECTED'))
    );
