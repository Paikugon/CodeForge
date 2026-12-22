-- NULL until the first rejudge. Preserve the original quota charge independently of later verdicts.
ALTER TABLE submissions ADD COLUMN original_attempt_charged BOOLEAN;
