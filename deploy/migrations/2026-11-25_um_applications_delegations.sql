-- 2026-11-25: User Manager second pass - Applications page (applications, access profiles, application policies) and
-- Delegations page.
--
-- Run against the DataSteward database, after 2026-11-18_user_manager.sql and 2026-11-18_audit.sql. Safe to run more
-- than once. A database built from the merged schema (database/mysql/datasteward/02_um_schema.sql) already has the
-- delegation tables and is left unchanged; this only adds them where 2026-11-18_user_manager.sql was used instead (it
-- did not create them).
--
-- The application / profile / policy tables need no change: they were created by 2026-11-18_user_manager.sql.
--
-- To carry over a Keycloak-era User Manager's delegations, copy its delegation and delegation_relationship rows as they
-- are: they are keyed by organisation uuids, not user ids, so nothing needs re-keying.

CREATE TABLE IF NOT EXISTS delegation (
    uuid               CHAR(36)      NOT NULL,
    name               VARCHAR(100)  NOT NULL,
    root_organisation  CHAR(36),
    is_deleted         TINYINT(1),
    CONSTRAINT delegation_pk PRIMARY KEY (uuid),
    INDEX delegation_name_idx (name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Delegation of user creation between organisations';

CREATE TABLE IF NOT EXISTS delegation_relationship (
    uuid                  CHAR(36)   NOT NULL,
    delegation            CHAR(36)   NOT NULL,
    parent_uuid           CHAR(36)   NOT NULL,
    parent_type           SMALLINT   NOT NULL,
    child_uuid            CHAR(36)   NOT NULL,
    child_type            SMALLINT   NOT NULL,
    include_all_children  TINYINT(1) NOT NULL,
    create_super_users    TINYINT(1) NOT NULL,
    create_users          TINYINT(1) NOT NULL,
    is_deleted            TINYINT(1),
    CONSTRAINT delegation_relationship_pk PRIMARY KEY (uuid),
    CONSTRAINT delegation_relationship_delegation_fk FOREIGN KEY (delegation) REFERENCES delegation (uuid),
    INDEX delegation_relationship_delegation_child_parent_idx (delegation, child_uuid, child_type, parent_uuid, parent_type)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Parent/child relationships within a delegation';

-- getDelegatedOrganisations looks relationships up by parent.
SET @has := (SELECT COUNT(*) FROM information_schema.statistics
             WHERE table_schema = DATABASE() AND table_name = 'delegation_relationship'
               AND index_name = 'delegation_relationship_parent_idx');
SET @ddl := IF(@has = 0, 'CREATE INDEX delegation_relationship_parent_idx ON delegation_relationship (parent_uuid)', 'SELECT 1');
PREPARE s FROM @ddl; EXECUTE s; DEALLOCATE PREPARE s;

-- The User Manager item types of the audit trail (UI-AuditTrail ItemType ids). 2026-11-18_audit.sql only added the DSM ones.
INSERT IGNORE INTO item_type (id, item_type)
VALUES (0, 'User project'), (1, 'User'), (2, 'Delegation'), (3, 'Delegation relationship'), (4, 'Default role change'),
       (5, 'Application'), (6, 'Application profile'), (7, 'Application policy attribute'), (8, 'User region'),
       (9, 'User application policy'), (10, 'Application policy'), (11, 'User Password Email');
