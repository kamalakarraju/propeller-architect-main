ALTER TABLE employee_learning_profiles
    ADD COLUMN score_trend_decline_pct DECIMAL(5,2);

ALTER TABLE employee_learning_profiles
    ADD COLUMN attendance_trend_decline_pct DECIMAL(5,2);

ALTER TABLE interventions
    ADD COLUMN pre_attendance_pct DECIMAL(5,2);

ALTER TABLE interventions
    ADD COLUMN pre_assessment_pct DECIMAL(5,2);

ALTER TABLE at_risk_classifications
    ADD COLUMN recommended_actions_json TEXT;
