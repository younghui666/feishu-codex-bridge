CREATE TABLE approval_record (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    action VARCHAR(64) NOT NULL,
    operator_open_id VARCHAR(128) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_approval_record_task
        FOREIGN KEY (task_id) REFERENCES task (id)
);

CREATE UNIQUE INDEX uk_approval_record_idempotency_key
    ON approval_record (idempotency_key);

CREATE INDEX idx_approval_record_task_id_created_at
    ON approval_record (task_id, created_at);

CREATE TABLE audit_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    operator_open_id VARCHAR(128) NOT NULL,
    action VARCHAR(64) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_audit_event_task
        FOREIGN KEY (task_id) REFERENCES task (id)
);

CREATE INDEX idx_audit_event_task_id_created_at
    ON audit_event (task_id, created_at);
