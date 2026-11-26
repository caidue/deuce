-- Lesson notices (ADR 0020) are about a lesson: exactly one of booking, tournament and lesson is set.
ALTER TABLE notification ADD COLUMN lesson_id uuid;
ALTER TABLE notification DROP CONSTRAINT notification_subject;
ALTER TABLE notification ADD CONSTRAINT notification_subject CHECK (num_nonnulls(booking_id, tournament_id, lesson_id) = 1);
