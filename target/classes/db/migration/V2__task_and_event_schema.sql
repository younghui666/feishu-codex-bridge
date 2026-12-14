CREATE TABLE task (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    parent_task_id BIGINT,
    project_repository_id BIGINT NOT NULL,
    assignee_agent_code VARCHAR(64) NOT NULL,
    title VARCHAR(256) NOT NULL,
    status VARCHAR(64) NOT NULL,
    acceptance_criteria TEXT,
    branch_name VARCHAR(256),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_task_parent_task
        FOREIGN KEY (parent_task_id) REFERENCES task (id),
    CONSTRAINT fk_task_project_repository
        FOREIGN KEY (project_repository_id) REFERENCES project_repository (id)
);

CREATE INDEX idx_task_project_repository_id
    ON task (project_repository_id);

CREATE INDEX idx_task_status
    ON task (status);

CREATE TABLE task_event (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    task_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    event_content TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_task_event_task
        FOREIGN KEY (task_id) REFERENCES task (id)
);

CREATE INDEX idx_task_event_task_id_created_at
    ON task_event (task_id, created_at);
