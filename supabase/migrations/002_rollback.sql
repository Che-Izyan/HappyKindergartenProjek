-- Rollback for 002: remove the unique constraints
ALTER TABLE "Report" DROP CONSTRAINT IF EXISTS report_child_unique;
ALTER TABLE "Attendance" DROP CONSTRAINT IF EXISTS attendance_child_date_unique;
