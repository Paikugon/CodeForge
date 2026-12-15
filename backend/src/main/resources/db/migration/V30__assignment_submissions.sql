ALTER TABLE submissions ADD COLUMN assignment_problem_id BIGINT REFERENCES assignment_problems(id);
ALTER TABLE submissions ADD COLUMN late BOOLEAN;
ALTER TABLE submissions ADD COLUMN attempt_number INTEGER;
ALTER TABLE submissions ADD CONSTRAINT ck_submission_context CHECK (
    (assignment_problem_id IS NULL AND late IS NULL AND attempt_number IS NULL)
    OR (assignment_problem_id IS NOT NULL AND late IS NOT NULL AND attempt_number IS NOT NULL AND attempt_number > 0)
);
CREATE UNIQUE INDEX idx_assignment_attempt ON submissions(assignment_problem_id, user_id, attempt_number);
