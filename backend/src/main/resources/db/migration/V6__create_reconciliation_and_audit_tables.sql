CREATE TABLE reconciliation_reports (
    id                          BIGSERIAL PRIMARY KEY,
    run_date                    DATE NOT NULL,
    total_accounts_checked      INTEGER NOT NULL,
    discrepancy_count           INTEGER NOT NULL,
    discrepancy_details         TEXT,
    status                      VARCHAR(30) NOT NULL,
    created_at                  TIMESTAMP NOT NULL DEFAULT now()
);

CREATE TABLE audit_logs (
    id              BIGSERIAL PRIMARY KEY,
    actor_id        BIGINT,
    action          VARCHAR(100) NOT NULL,
    entity_type     VARCHAR(100) NOT NULL,
    entity_id       BIGINT NOT NULL,
    metadata        TEXT,
    created_at      TIMESTAMP NOT NULL DEFAULT now()
);

CREATE INDEX idx_audit_logs_entity ON audit_logs(entity_type, entity_id);
