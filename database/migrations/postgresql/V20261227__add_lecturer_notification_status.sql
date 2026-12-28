-- Back up first. Existing payments are marked LEGACY because notifications may already have been sent.
BEGIN;
ALTER TABLE payments ADD COLUMN Lecturer_Notification_Status varchar(20) NOT NULL DEFAULT 'LEGACY';
ALTER TABLE payments ALTER COLUMN Lecturer_Notification_Status SET DEFAULT 'PENDING';
COMMIT;
