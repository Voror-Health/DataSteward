-- DataSteward: project.authorised_by holds a Casdoor user name (2026-11-17)
--
-- Legacy DSM stored the Keycloak user UUID of whoever ticked "authorised?" (VARCHAR(36)). Under Casdoor the
-- principal is the user *name* (AGENTS.md §6), and DataSteward's POST /project now records that name itself
-- (the client cannot choose it). Casdoor user names can be up to 100 characters, so widen the column.
-- Existing values (legacy UUIDs, or names set by hand) are kept; the UI shows a UUID as "legacy user id".
--
-- Run after 2026-11-17_project_distribution.sql, against the DataSteward data DB as a user that may ALTER it
-- (not vhp_datasteward_app). Safe to re-run.

USE datasteward;

ALTER TABLE project
    MODIFY COLUMN authorised_by VARCHAR(100) NULL COMMENT 'Casdoor user name of whoever authorised the project (legacy rows: Keycloak user UUID)';
