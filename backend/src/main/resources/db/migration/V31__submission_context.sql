ALTER TABLE submissions ADD COLUMN submission_context VARCHAR(20);

UPDATE submissions
SET submission_context = CASE WHEN assignment_problem_id IS NULL THEN 'PRACTICE' ELSE 'ASSIGNMENT' END;

ALTER TABLE submissions ALTER COLUMN submission_context SET NOT NULL;
-- V30 already validates late and attempt_number against assignment_problem_id.
ALTER TABLE submissions ADD CONSTRAINT ck_submission_context_link CHECK (
    (submission_context = 'PRACTICE' AND assignment_problem_id IS NULL)
    OR (submission_context = 'ASSIGNMENT' AND assignment_problem_id IS NOT NULL)
);
