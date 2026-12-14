CREATE TABLE agent_memory (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    scope VARCHAR(32) NOT NULL,
    agent_code VARCHAR(64),
    domain_code VARCHAR(64),
    project_id VARCHAR(64),
    task_id BIGINT,
    content TEXT NOT NULL,
    source VARCHAR(64) NOT NULL,
    confidence VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    approved_by VARCHAR(128) NOT NULL,
    approved_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_agent_memory_scope_status
    ON agent_memory (scope, status);

CREATE INDEX idx_agent_memory_agent_code
    ON agent_memory (agent_code);

CREATE INDEX idx_agent_memory_domain_code
    ON agent_memory (domain_code);

CREATE INDEX idx_agent_memory_project_id
    ON agent_memory (project_id);

CREATE INDEX idx_agent_memory_task_id
    ON agent_memory (task_id);

CREATE TABLE memory_candidate (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    scope VARCHAR(32) NOT NULL,
    agent_code VARCHAR(64),
    domain_code VARCHAR(64),
    project_id VARCHAR(64),
    task_id BIGINT,
    content TEXT NOT NULL,
    source VARCHAR(64) NOT NULL,
    confidence VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_memory_candidate_status
    ON memory_candidate (status);
