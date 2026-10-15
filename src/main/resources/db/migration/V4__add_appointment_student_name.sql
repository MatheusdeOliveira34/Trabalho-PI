ALTER TABLE appointments
    ADD COLUMN student_name VARCHAR(100);

UPDATE appointments
SET student_name = title
WHERE student_name IS NULL;

ALTER TABLE appointments
    ALTER COLUMN student_name SET NOT NULL;
