-- 2026-11-18: DataSteward audit trail.
--
-- The legacy Data Sharing Manager wrote every change to an `audit` table in its own database through UI-AuditTrail
-- (UIAuditJDBCDAL.addToAuditTrail; schema from UI-AuditTrail Database/Schema/create tables.sql). DataSteward writes to
-- the same table with the same audit_type / item_type ids, so existing history stays readable.
--
-- Run against the DataSteward (Data Sharing Manager) database. Safe to run more than once.
--
-- Changes from the legacy schema:
--   * user_id is widened to 255: DataSteward records the Casdoor user name, not a User Manager uuid.
--   * an index on timestamp and one on item_after/item_before for the Audit page.

CREATE TABLE IF NOT EXISTS audit
(
    id              varchar(36)  NOT NULL,
    user_id         varchar(255) NOT NULL,
    organisation_id varchar(36),
    project_id      varchar(36),
    timestamp       datetime     NOT NULL,
    audit_type      tinyint,
    item_before     varchar(36),
    item_after      varchar(36),
    item_type       tinyint,
    audit_json      text,
    CONSTRAINT pk_audit PRIMARY KEY (id, user_id, timestamp)
);

ALTER TABLE audit MODIFY user_id varchar(255) NOT NULL;

-- audit_json can exceed 64 KB for a large relationship change.
ALTER TABLE audit MODIFY audit_json mediumtext;

CREATE TABLE IF NOT EXISTS audit_action
(
    id          tinyint     NOT NULL,
    action_type varchar(50),
    CONSTRAINT pk_audit_action PRIMARY KEY (id)
);

INSERT IGNORE INTO audit_action (id, action_type) VALUES (0, 'Add'), (1, 'Edit'), (2, 'Delete');

CREATE TABLE IF NOT EXISTS item_type
(
    id        tinyint     NOT NULL,
    item_type varchar(50),
    CONSTRAINT pk_item_type PRIMARY KEY (id)
);

INSERT IGNORE INTO item_type (id, item_type)
VALUES (12, 'Project'), (13, 'Cohort'), (14, 'Region'), (15, 'Organisation'), (16, 'Service'),
       (17, 'Data processing agreement'), (18, 'Data sharing agreement'), (19, 'Data set');

-- MySQL has no CREATE INDEX IF NOT EXISTS: add the indexes only when missing.
SET @has := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE() AND table_name = 'audit' AND index_name = 'audit_timestamp_idx');
SET @ddl := IF(@has = 0, 'CREATE INDEX audit_timestamp_idx ON audit (timestamp)', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

SET @has := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE() AND table_name = 'audit' AND index_name = 'audit_item_idx');
SET @ddl := IF(@has = 0, 'CREATE INDEX audit_item_idx ON audit (item_after, item_before)', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;
