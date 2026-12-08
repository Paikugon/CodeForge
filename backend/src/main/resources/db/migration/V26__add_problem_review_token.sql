ALTER TABLE problems ADD COLUMN review_token UUID;

UPDATE problems SET review_token = gen_random_uuid()
WHERE status = 'PENDING_REVIEW';
