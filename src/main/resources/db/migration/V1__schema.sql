-- =====================================================================
-- OpsPilot schema (PostgreSQL). Owned by Flyway.
-- 14 tables: the 13 required plus classification_rules (configurable rules).
-- =====================================================================

CREATE TABLE teams (
    id             BIGSERIAL PRIMARY KEY,
    name           VARCHAR(100) NOT NULL,
    specialization VARCHAR(20)  NOT NULL,
    available      BOOLEAN      NOT NULL DEFAULT TRUE,
    max_capacity   INT          NOT NULL DEFAULT 10,
    CONSTRAINT uq_teams_name UNIQUE (name),
    CONSTRAINT ck_teams_spec CHECK (specialization IN ('DATABASE','API','NETWORK','APPLICATION','SECURITY')),
    CONSTRAINT ck_teams_capacity CHECK (max_capacity > 0)
);

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    email         VARCHAR(150) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    team_id       BIGINT REFERENCES teams (id),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_users_username UNIQUE (username),
    CONSTRAINT uq_users_email UNIQUE (email),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN','ENGINEER','VIEWER'))
);
CREATE INDEX idx_users_team ON users (team_id);

CREATE TABLE services (
    id               BIGSERIAL PRIMARY KEY,
    name             VARCHAR(120) NOT NULL,
    description      VARCHAR(500),
    category         VARCHAR(20)  NOT NULL,
    criticality      VARCHAR(20)  NOT NULL,
    health_status    VARCHAR(20)  NOT NULL DEFAULT 'HEALTHY',
    availability_pct DOUBLE PRECISION NOT NULL DEFAULT 100,
    last_check_at    TIMESTAMPTZ,
    customer_facing  BOOLEAN      NOT NULL DEFAULT FALSE,
    active           BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at       TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_services_name UNIQUE (name),
    CONSTRAINT ck_services_category CHECK (category IN ('DATABASE','API','NETWORK','APPLICATION','SECURITY')),
    CONSTRAINT ck_services_crit CHECK (criticality IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT ck_services_health CHECK (health_status IN ('HEALTHY','DEGRADED','DOWN')),
    CONSTRAINT ck_services_avail CHECK (availability_pct >= 0 AND availability_pct <= 100)
);

CREATE TABLE alerts (
    id            BIGSERIAL PRIMARY KEY,
    external_id   VARCHAR(100) NOT NULL,
    service_id    BIGINT       NOT NULL REFERENCES services (id),
    category      VARCHAR(20)  NOT NULL,
    description   VARCHAR(1000) NOT NULL,
    severity      VARCHAR(20)  NOT NULL,
    source_system VARCHAR(100) NOT NULL,
    occurred_at   TIMESTAMPTZ  NOT NULL,
    metadata      TEXT,
    fingerprint   VARCHAR(64)  NOT NULL,
    status        VARCHAR(20)  NOT NULL DEFAULT 'NEW',
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_alerts_external UNIQUE (external_id),
    CONSTRAINT ck_alerts_category CHECK (category IN ('DATABASE','API','NETWORK','APPLICATION','SECURITY')),
    CONSTRAINT ck_alerts_severity CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT ck_alerts_status CHECK (status IN ('NEW','PROCESSED'))
);
CREATE INDEX idx_alerts_fingerprint_time ON alerts (fingerprint, occurred_at);
CREATE INDEX idx_alerts_service ON alerts (service_id);
CREATE INDEX idx_alerts_occurred ON alerts (occurred_at DESC);

CREATE SEQUENCE incident_ref_seq START WITH 1001 INCREMENT BY 1;

CREATE TABLE incidents (
    id                      BIGSERIAL PRIMARY KEY,
    ref_no                  VARCHAR(20)  NOT NULL,
    title                   VARCHAR(200) NOT NULL,
    description             TEXT,
    service_id              BIGINT       NOT NULL REFERENCES services (id),
    category                VARCHAR(20)  NOT NULL,
    severity                VARCHAR(20)  NOT NULL,
    priority                VARCHAR(5)   NOT NULL,
    status                  VARCHAR(20)  NOT NULL DEFAULT 'NEW',
    fingerprint             VARCHAR(64),
    customer_impact         BOOLEAN      NOT NULL DEFAULT FALSE,
    affected_services       INT          NOT NULL DEFAULT 1,
    assigned_team_id        BIGINT REFERENCES teams (id),
    assigned_engineer_id    BIGINT REFERENCES users (id),
    created_by              BIGINT REFERENCES users (id),
    root_cause              TEXT,
    resolution_notes        TEXT,
    response_due_at         TIMESTAMPTZ,
    resolution_due_at       TIMESTAMPTZ,
    responded_at            TIMESTAMPTZ,
    resolved_at             TIMESTAMPTZ,
    closed_at               TIMESTAMPTZ,
    last_alert_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    sla_response_breached   BOOLEAN      NOT NULL DEFAULT FALSE,
    sla_resolution_breached BOOLEAN      NOT NULL DEFAULT FALSE,
    escalation_level        INT          NOT NULL DEFAULT 0,
    alert_count             INT          NOT NULL DEFAULT 0,
    created_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT uq_incidents_ref UNIQUE (ref_no),
    CONSTRAINT ck_incidents_category CHECK (category IN ('DATABASE','API','NETWORK','APPLICATION','SECURITY')),
    CONSTRAINT ck_incidents_severity CHECK (severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT ck_incidents_priority CHECK (priority IN ('P1','P2','P3','P4')),
    CONSTRAINT ck_incidents_status CHECK (status IN ('NEW','ASSIGNED','ACKNOWLEDGED','IN_PROGRESS','RESOLVED','CLOSED')),
    CONSTRAINT ck_incidents_alert_count CHECK (alert_count >= 0),
    CONSTRAINT ck_incidents_affected CHECK (affected_services >= 1)
);
CREATE INDEX idx_incidents_status ON incidents (status);
CREATE INDEX idx_incidents_priority ON incidents (priority);
CREATE INDEX idx_incidents_service ON incidents (service_id);
CREATE INDEX idx_incidents_team ON incidents (assigned_team_id);
CREATE INDEX idx_incidents_engineer ON incidents (assigned_engineer_id);
CREATE INDEX idx_incidents_created ON incidents (created_at DESC);
CREATE INDEX idx_incidents_fingerprint_time ON incidents (fingerprint, last_alert_at);

CREATE TABLE incident_alerts (
    id          BIGSERIAL PRIMARY KEY,
    incident_id BIGINT      NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    alert_id    BIGINT      NOT NULL REFERENCES alerts (id),
    linked_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uq_incident_alert UNIQUE (incident_id, alert_id),
    CONSTRAINT uq_alert_once UNIQUE (alert_id)
);
CREATE INDEX idx_incident_alerts_incident ON incident_alerts (incident_id);

CREATE TABLE assignments (
    id          BIGSERIAL PRIMARY KEY,
    incident_id BIGINT      NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    team_id     BIGINT      NOT NULL REFERENCES teams (id),
    engineer_id BIGINT REFERENCES users (id),
    assigned_by BIGINT REFERENCES users (id),
    reason      VARCHAR(500),
    assigned_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_assignments_incident ON assignments (incident_id);

CREATE TABLE sla_policies (
    id                 BIGSERIAL PRIMARY KEY,
    priority           VARCHAR(5) NOT NULL,
    response_minutes   INT        NOT NULL,
    resolution_minutes INT        NOT NULL,
    active             BOOLEAN    NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_sla_priority UNIQUE (priority),
    CONSTRAINT ck_sla_priority CHECK (priority IN ('P1','P2','P3','P4')),
    CONSTRAINT ck_sla_minutes CHECK (response_minutes > 0 AND resolution_minutes > response_minutes)
);

CREATE TABLE incident_history (
    id          BIGSERIAL PRIMARY KEY,
    incident_id BIGINT      NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    action      VARCHAR(40) NOT NULL,
    old_value   VARCHAR(500),
    new_value   VARCHAR(1000),
    actor_id    BIGINT REFERENCES users (id),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX idx_history_incident ON incident_history (incident_id, created_at DESC);
CREATE INDEX idx_history_created ON incident_history (created_at DESC);

CREATE TABLE comments (
    id          BIGSERIAL PRIMARY KEY,
    incident_id BIGINT      NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    author_id   BIGINT      NOT NULL REFERENCES users (id),
    body        TEXT        NOT NULL,
    type        VARCHAR(20) NOT NULL DEFAULT 'INVESTIGATION',
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_comments_type CHECK (type IN ('INVESTIGATION','ROOT_CAUSE','RESOLUTION','NOTE'))
);
CREATE INDEX idx_comments_incident ON comments (incident_id, created_at);

CREATE TABLE escalations (
    id                   BIGSERIAL PRIMARY KEY,
    incident_id          BIGINT       NOT NULL REFERENCES incidents (id) ON DELETE CASCADE,
    level                INT          NOT NULL,
    reason               VARCHAR(500) NOT NULL,
    escalated_to_team_id BIGINT REFERENCES teams (id),
    created_at           TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_escalation_level CHECK (level >= 1)
);
CREATE INDEX idx_escalations_incident ON escalations (incident_id, created_at DESC);

CREATE TABLE notifications (
    id          BIGSERIAL PRIMARY KEY,
    user_id     BIGINT REFERENCES users (id) ON DELETE CASCADE,
    title       VARCHAR(200)  NOT NULL,
    message     VARCHAR(1000) NOT NULL,
    type        VARCHAR(20)   NOT NULL DEFAULT 'INFO',
    is_read     BOOLEAN       NOT NULL DEFAULT FALSE,
    incident_id BIGINT,
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT ck_notifications_type CHECK (type IN ('INFO','SUCCESS','WARNING','CRITICAL'))
);
CREATE INDEX idx_notifications_user ON notifications (user_id, is_read, created_at DESC);

CREATE TABLE audit_logs (
    id             BIGSERIAL PRIMARY KEY,
    actor_id       BIGINT REFERENCES users (id),
    actor_username VARCHAR(50)  NOT NULL,
    action         VARCHAR(50)  NOT NULL,
    entity_type    VARCHAR(40)  NOT NULL,
    entity_id      BIGINT,
    details        VARCHAR(1000),
    ip             VARCHAR(64),
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_audit_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_created ON audit_logs (created_at DESC);

CREATE TABLE classification_rules (
    id                       BIGSERIAL PRIMARY KEY,
    name                     VARCHAR(150) NOT NULL,
    min_severity             VARCHAR(20),
    min_criticality          VARCHAR(20),
    customer_impact_required BOOLEAN NOT NULL DEFAULT FALSE,
    min_affected_services    INT     NOT NULL DEFAULT 1,
    resulting_priority       VARCHAR(5) NOT NULL,
    rule_order               INT     NOT NULL DEFAULT 100,
    active                   BOOLEAN NOT NULL DEFAULT TRUE,
    CONSTRAINT uq_rules_name UNIQUE (name),
    CONSTRAINT ck_rules_sev CHECK (min_severity IS NULL OR min_severity IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT ck_rules_crit CHECK (min_criticality IS NULL OR min_criticality IN ('LOW','MEDIUM','HIGH','CRITICAL')),
    CONSTRAINT ck_rules_prio CHECK (resulting_priority IN ('P1','P2','P3','P4')),
    CONSTRAINT ck_rules_affected CHECK (min_affected_services >= 1)
);
