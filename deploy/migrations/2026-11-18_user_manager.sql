-- 2026-11-18: User Manager tables used by DataSteward (users page, role selector, project "Authority to share",
-- project application policy).
--
-- Run against the DataSteward database. Safe to run more than once: every table is CREATE TABLE IF NOT EXISTS, with the
-- definitions of the merged DataSteward schema (database/mysql/datasteward/02_um_schema.sql and project_application_policy
-- from 01_dsm_schema.sql). A database built from that schema already has them and is left unchanged.
--
-- user_id columns (and project.lead_user / technical_lead_user) hold the Casdoor user's own `id` field. To carry over a
-- Keycloak-era User Manager, copy its user_project, user_region, user_application_policy, application* and
-- project_application_policy rows, then change each user_id (and project lead) from the old Keycloak UUID to that
-- user's Casdoor id.

CREATE TABLE IF NOT EXISTS job_category (
    id          CHAR(36)      NOT NULL,
    code        VARCHAR(5)    NOT NULL,
    name        VARCHAR(100)  NOT NULL,
    is_deleted  TINYINT(1),
    CONSTRAINT job_category_pk PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='NHS national job-category list';

CREATE TABLE IF NOT EXISTS application (
    id                CHAR(36)      NOT NULL,
    name              VARCHAR(100)  NOT NULL,
    description       VARCHAR(500)  NOT NULL,
    application_tree  TEXT          NOT NULL,
    is_deleted        TINYINT(1),
    CONSTRAINT application_pk PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Applications with their full module/options tree';

CREATE TABLE IF NOT EXISTS application_access_profile (
    id              CHAR(36)      NOT NULL,
    name            VARCHAR(100)  NOT NULL,
    description     VARCHAR(500)  NOT NULL,
    application_id  CHAR(36)      NOT NULL,
    is_deleted      TINYINT(1),
    super_user      TINYINT(1)    NOT NULL DEFAULT 0,
    CONSTRAINT application_access_profile_pk PRIMARY KEY (id),
    CONSTRAINT application_access_profile_application_id_fk FOREIGN KEY (application_id) REFERENCES application (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Access profiles for a particular application';

CREATE TABLE IF NOT EXISTS application_policy (
    id               CHAR(36)      NOT NULL,
    name             VARCHAR(100)  NOT NULL,
    description      VARCHAR(1000) NOT NULL,
    job_category_id  CHAR(36)      NOT NULL,
    is_deleted       TINYINT(1),
    CONSTRAINT application_policy_pk PRIMARY KEY (id),
    CONSTRAINT application_policy_job_category_id_fk FOREIGN KEY (job_category_id) REFERENCES job_category (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Groupings of application access attributes';

CREATE TABLE IF NOT EXISTS application_policy_attribute (
    id                             CHAR(36)   NOT NULL,
    application_policy_id          CHAR(36)   NOT NULL,
    application_access_profile_id  CHAR(36)   NOT NULL,
    is_deleted                     TINYINT(1),
    CONSTRAINT application_policy_attribute_pk PRIMARY KEY (id),
    CONSTRAINT application_policy_attribute_policy_id_fk FOREIGN KEY (application_policy_id) REFERENCES application_policy (id),
    CONSTRAINT application_policy_attribute_access_profile_id_fk
        FOREIGN KEY (application_access_profile_id) REFERENCES application_access_profile (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='Mapping between application policy and attributes';

CREATE TABLE IF NOT EXISTS user_project (
    id               CHAR(36)      NOT NULL,
    user_id          VARCHAR(255)  NOT NULL,
    organisation_id  CHAR(36)      NOT NULL,
    project_id       CHAR(36),
    is_default       TINYINT(1)    DEFAULT 0,
    is_deleted       TINYINT(1),
    CONSTRAINT user_project_pk PRIMARY KEY (id),
    INDEX user_project_user_id_idx (user_id),
    INDEX user_project_organisation_id_idx (organisation_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='A project assigned to a user, linked to an organisation';

CREATE TABLE IF NOT EXISTS user_region (
    user_id    VARCHAR(255)  NOT NULL,
    region_id  CHAR(36)      NOT NULL,
    CONSTRAINT user_region_pk PRIMARY KEY (user_id),
    INDEX user_region_region_id_idx (region_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='A region assigned to a user';

CREATE TABLE IF NOT EXISTS user_application_policy (
    user_id                VARCHAR(255)  NOT NULL,
    application_policy_id  CHAR(36)      NOT NULL,
    CONSTRAINT user_application_policy_pk PRIMARY KEY (user_id),
    CONSTRAINT user_application_policy_policy_id_fk FOREIGN KEY (application_policy_id) REFERENCES application_policy (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='An application policy assigned to a user';

CREATE TABLE IF NOT EXISTS project_application_policy (
    project_uuid           CHAR(36) NOT NULL,
    application_policy_id  CHAR(36) NOT NULL,
    CONSTRAINT project_application_policy_pk PRIMARY KEY (project_uuid)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='An application policy assigned to a project to determine access to applications';


-- Casdoor ids are not always 36-character UUIDs: let the project leads and the audit item columns hold any id.
ALTER TABLE project MODIFY lead_user VARCHAR(255);
ALTER TABLE project MODIFY technical_lead_user VARCHAR(255);
ALTER TABLE audit MODIFY item_before VARCHAR(255);
ALTER TABLE audit MODIFY item_after VARCHAR(255);
