ALTER TABLE ingestion_errors ADD COLUMN correlation_id VARCHAR(100);

CREATE TABLE export_audit_log (
    id          BIGSERIAL PRIMARY KEY,
    user_role   VARCHAR(50),
    report_id   BIGINT,
    format      VARCHAR(20),
    exported_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
