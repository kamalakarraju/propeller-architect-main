ALTER TABLE compliance_report_runs ADD COLUMN report_type VARCHAR(64) DEFAULT 'COMPLIANCE_SUMMARY';
ALTER TABLE intervention_outcomes ADD COLUMN post_risk_level VARCHAR(32);
ALTER TABLE employees ADD COLUMN manager_id BIGINT;

CREATE TABLE IF NOT EXISTS app_metadata (
    meta_key VARCHAR(64) PRIMARY KEY,
    meta_value VARCHAR(512),
    updated_at TIMESTAMP
);
