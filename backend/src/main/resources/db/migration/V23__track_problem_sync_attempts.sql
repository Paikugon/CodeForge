ALTER TABLE problems
    ADD COLUMN sync_status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    ADD COLUMN last_sync_at TIMESTAMPTZ;

UPDATE problems SET sync_status = 'SYNCED' WHERE test_cases_synced;

ALTER TABLE problems
    ADD CONSTRAINT ck_problems_sync_status CHECK (sync_status IN ('PENDING', 'SYNCED', 'FAILED')),
    DROP COLUMN test_cases_synced;
