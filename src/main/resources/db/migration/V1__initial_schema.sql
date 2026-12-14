CREATE TABLE project_repository (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    repository_id VARCHAR(64) NOT NULL,
    local_path VARCHAR(512) NOT NULL,
    remote_url VARCHAR(512),
    default_branch VARCHAR(128) NOT NULL,
    build_command VARCHAR(512),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uk_project_repository_repository_id
    ON project_repository (repository_id);

CREATE UNIQUE INDEX uk_project_repository_local_path
    ON project_repository (local_path);

CREATE TABLE agent_profile (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    agent_code VARCHAR(64) NOT NULL,
    display_name VARCHAR(128) NOT NULL,
    responsibility TEXT NOT NULL,
    allowed_repository_ids VARCHAR(1024) NOT NULL,
    model_reference VARCHAR(256),
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX uk_agent_profile_agent_code
    ON agent_profile (agent_code);

INSERT INTO project_repository (
    repository_id,
    local_path,
    default_branch
) VALUES
    ('legacy', '/Users/young/idea/ls/healthTracker', 'master'),
    ('ai-master', '/Users/young/idea/ls-ai/ls-ai-master', 'master'),
    ('operation-server', '/Users/young/idea/ls-ai/ls-ai-server', 'master'),
    ('operation-admin', '/Users/young/idea/ls-ai/ls-ai-admin', 'master');
