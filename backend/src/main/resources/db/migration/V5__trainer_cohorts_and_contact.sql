CREATE TABLE trainer_cohort_assignments (
    oauth_username VARCHAR(100) NOT NULL PRIMARY KEY,
    department     VARCHAR(100) NOT NULL
);

INSERT INTO trainer_cohort_assignments (oauth_username, department) VALUES ('trainer', 'Operations');

ALTER TABLE employees ADD COLUMN contact_email VARCHAR(200);
ALTER TABLE employees ADD COLUMN contact_phone VARCHAR(50);
