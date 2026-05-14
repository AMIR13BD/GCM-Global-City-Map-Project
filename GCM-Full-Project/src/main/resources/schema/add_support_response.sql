-- Allow admin to respond to support tickets; customer can see response.
-- Run once. Ignore "Duplicate column" if already run.
USE gcm_proto;

ALTER TABLE support_ticket ADD COLUMN admin_response TEXT NULL;
ALTER TABLE support_ticket ADD COLUMN responded_at DATETIME NULL;
