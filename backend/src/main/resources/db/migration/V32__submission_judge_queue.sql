ALTER TABLE submissions
    ADD COLUMN judge_attempts INTEGER NOT NULL DEFAULT 0 CHECK (judge_attempts >= 0),
    ADD COLUMN next_judge_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN judge_started_at TIMESTAMPTZ,
    ADD COLUMN judge_lease_until TIMESTAMPTZ,
    ADD COLUMN judge_token UUID;

-- Stop legacy workers before migrating. Their in-flight requests have no lease.
UPDATE submissions SET status = 'PENDING', next_judge_at = created_at
WHERE status IN ('JUDGING', 'PENDING');

ALTER TABLE submissions ADD CONSTRAINT ck_submission_lease CHECK (
    (status = 'JUDGING' AND judge_token IS NOT NULL AND judge_lease_until IS NOT NULL)
    OR (status <> 'JUDGING' AND judge_token IS NULL AND judge_lease_until IS NULL)
);
CREATE INDEX idx_submission_queue ON submissions (next_judge_at, id) WHERE status = 'PENDING';
CREATE INDEX idx_submission_lease ON submissions (judge_lease_until) WHERE status = 'JUDGING';
