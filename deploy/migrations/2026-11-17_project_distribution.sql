-- DataSteward: distribution-project columns on `project` (2026-11-17)
--
-- The Queue Reader's protocol step (RunDataDistributionProtocols) works out where a publisher's data goes from
-- the publisher's valid distribution projects and each project's subscriber config name. The legacy DSM kept
-- these in data_sharing_manager.project (DSMDB_Patch8 / Patch9); the merged datasteward schema did not have them.
-- DataSteward's GET /organisation/distributionProjects needs them, and every project read now selects them,
-- so run this before deploying a DataSteward build from 2026-11-17 or later.
--
-- Run against the DataSteward data DB as a user that may ALTER it (not vhp_datasteward_app). Safe to re-run.

USE datasteward;

DROP PROCEDURE IF EXISTS vhp_add_project_distribution_columns;

DELIMITER $$
CREATE PROCEDURE vhp_add_project_distribution_columns()
BEGIN
    IF NOT EXISTS (SELECT * FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'project' AND COLUMN_NAME = 'config_name') THEN
        ALTER TABLE project
            ADD COLUMN config_name VARCHAR(200) NULL COMMENT 'Subscriber config record this (distribution) project feeds';
    END IF;

    IF NOT EXISTS (SELECT * FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'project' AND COLUMN_NAME = 'authorised_by') THEN
        ALTER TABLE project
            ADD COLUMN authorised_by VARCHAR(36) NULL COMMENT 'User that authorised the project';
    END IF;

    IF NOT EXISTS (SELECT * FROM information_schema.COLUMNS
                   WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'project' AND COLUMN_NAME = 'authorised_date') THEN
        ALTER TABLE project
            ADD COLUMN authorised_date DATETIME NULL COMMENT 'When the project was authorised';
    END IF;
END$$
DELIMITER ;

CALL vhp_add_project_distribution_columns();
DROP PROCEDURE vhp_add_project_distribution_columns;

-- project_type: the merged reference data only had 0 (Extract) and 1 (Query). Add the legacy DSM rows
-- (DSMDB_Patch8 / Patch11), including 4 = Distribution, which the protocol step looks for.
INSERT IGNORE INTO project_type (id, project_type) VALUES
    (2, 'API'),
    (3, 'Data Assurance'),
    (4, 'Distribution'),
    (5, 'Query - view down to practice level'),
    (6, 'Query - view down to CCG/Borough level'),
    (7, 'Query - view down to STP level');

-- Example: make project <uuid> a distribution project (type 4), active (status 0), feeding subscriber config
-- 'subscriber_x', for publisher organisation <org uuid> (master_mapping PUBLISHER=8 -> PROJECT=14):
--
-- UPDATE project
--    SET project_type_id = 4, project_status_id = 0, start_date = CURDATE(),
--        config_name = 'subscriber_x', authorised_by = '<user>', authorised_date = NOW()
--  WHERE uuid = '<uuid>';
-- INSERT INTO master_mapping (child_uuid, child_map_type_id, parent_uuid, parent_map_type_id, is_default)
--      VALUES ('<org uuid>', 8, '<uuid>', 14, 0);
