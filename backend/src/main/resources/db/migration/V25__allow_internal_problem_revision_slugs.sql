ALTER TABLE problems
    DROP CONSTRAINT chk_problem_slug_format,
    ADD CONSTRAINT chk_problem_slug_format CHECK (
        (revision_of IS NULL AND slug ~ '^[a-z0-9]+(-[a-z0-9]+)*$')
        OR (revision_of IS NOT NULL AND slug = '~revision-' || revision_of::text)
    );
