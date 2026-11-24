-- 2026-11-18 (OPTIONAL starting point - review before running): DataSteward's own access profiles for the role selector.
--
-- The role selector reads, for the selected project, the access profiles of DataSteward's UM application (the
-- `application-name` in the `user-manager` config row, default 'eds-dsa-manager', the legacy DSM's client id) and
-- uses the legacy DSM rules: Viewer = may open DataSteward, Admin = may edit, Super User = may edit (super_user flag).
-- A legacy User Manager database copied in already has these and needs nothing from this file. Otherwise this seeds:
--   * the application 'eds-dsa-manager' and its Viewer / Config / Admin / Super User profiles;
--   * the reference job categories and the three reference policies (User, Super User, God Mode) if missing;
--   * policy attributes: User -> Viewer, Super User -> Viewer + Admin, God Mode -> Viewer + Admin + Super User.
-- Those attribute choices are a guess at sensible defaults, not legacy data: change them to suit. Until a second pass adds
-- application/policy screens, edit these tables with SQL.
-- Fixed ids, INSERT IGNORE: safe to re-run; it never changes rows that already exist.

INSERT IGNORE INTO application (id, name, description, application_tree, is_deleted) VALUES
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a01', 'eds-dsa-manager', 'DataSteward (Data Sharing Manager)', '{}', 0);

INSERT IGNORE INTO application_access_profile (id, name, description, application_id, is_deleted, super_user) VALUES
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a11', 'Viewer',     'May open DataSteward and view everything', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a01', 0, 0),
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a12', 'Config',     'Configuration (legacy level between Viewer and Admin)', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a01', 0, 0),
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a13', 'Admin',      'May add, edit and delete DataSteward items', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a01', 0, 0),
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a14', 'Super User', 'Admin, not limited to their own region', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a01', 0, 1);

-- Reference job categories / policies (same ids as database/mysql/datasteward/03_reference_data.sql).
INSERT IGNORE INTO job_category (id, code, name, is_deleted) VALUES
    ('f0be26ef-8f18-11e8-839e-80fa5b320513', 'USR', 'User', 0),
    ('f0bc6fc8-8f18-11e8-839e-80fa5b320513', 'SUSR', 'Super User', 0),
    ('45626549-9ecb-11e8-9245-80fa5b320513', 'GOD', 'God Mode', 0);

INSERT IGNORE INTO application_policy (id, name, description, job_category_id, is_deleted) VALUES
    ('00972413-8f50-11e8-839e-80fa5b320513', 'User',       'Ability to log on to applications only', 'f0be26ef-8f18-11e8-839e-80fa5b320513', 0),
    ('f0bc6f4a-8f18-11e8-839e-80fa5b320513', 'Super User', 'Ability to add, edit and delete users',  'f0bc6fc8-8f18-11e8-839e-80fa5b320513', 0),
    ('3517dd59-9ecb-11e8-9245-80fa5b320513', 'God Mode',   'Full access to everything',              '45626549-9ecb-11e8-9245-80fa5b320513', 0);

INSERT IGNORE INTO application_policy_attribute (id, application_policy_id, application_access_profile_id, is_deleted) VALUES
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a21', '00972413-8f50-11e8-839e-80fa5b320513', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a11', 0),
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a22', 'f0bc6f4a-8f18-11e8-839e-80fa5b320513', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a11', 0),
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a23', 'f0bc6f4a-8f18-11e8-839e-80fa5b320513', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a13', 0),
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a24', '3517dd59-9ecb-11e8-9245-80fa5b320513', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a11', 0),
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a25', '3517dd59-9ecb-11e8-9245-80fa5b320513', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a13', 0),
    ('7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a26', '3517dd59-9ecb-11e8-9245-80fa5b320513', '7d6c2a10-0c3b-4c3e-9b60-1a8e0d2f5a14', 0);
