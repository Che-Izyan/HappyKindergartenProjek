-- Schema v1 -> v2 (CR-03): enforce one Report per child and
-- one Attendance record per child per date

-- Step 1: remove existing duplicates (keep the oldest row)
DELETE FROM "Report" a USING "Report" b
WHERE a."ReportID" > b."ReportID" AND a."ChildID" = b."ChildID";

DELETE FROM "Attendance" a USING "Attendance" b
WHERE a."AttendanceID" > b."AttendanceID"
  AND a."ChildID" = b."ChildID"
  AND a."AttendanceDate" = b."AttendanceDate";

-- Step 2: add the unique constraints used as upsert conflict targets
ALTER TABLE "Report"
  ADD CONSTRAINT report_child_unique UNIQUE ("ChildID");

ALTER TABLE "Attendance"
  ADD CONSTRAINT attendance_child_date_unique UNIQUE ("ChildID", "AttendanceDate");
