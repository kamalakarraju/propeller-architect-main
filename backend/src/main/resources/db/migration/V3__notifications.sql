CREATE TABLE notifications (
    id              BIGSERIAL PRIMARY KEY,
    recipient_role  VARCHAR(50) NOT NULL,
    notification_type VARCHAR(80) NOT NULL,
    title           VARCHAR(200) NOT NULL,
    message         TEXT NOT NULL,
    entity_type     VARCHAR(50),
    entity_id       VARCHAR(100),
    read_flag       BOOLEAN NOT NULL DEFAULT FALSE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_notifications_role_read ON notifications(recipient_role, read_flag);
