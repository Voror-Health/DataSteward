-- ============================================================
-- DataSteward config-table seed
-- ============================================================
-- Run this against the CONFIG database (the one CONFIG_JDBC_URL in setenv points
-- at) — NOT the datasteward data database. DataSteward reads ALL of its config from
-- here, keyed by app_id='datasteward':
--   * 'database' — the datasteward MySQL data DB connection (opened by StartupConfig)
--   * 'auth'     — the Casdoor config (read by CasdoorAuthenticatorValve, and by the Users page)
--   * 'user-manager' — optional User Manager settings (see below)
-- Only the config DB connection itself lives in setenv (CONFIG_JDBC_URL,
-- CONFIG_JDBC_USERNAME, CONFIG_JDBC_PASSWORD); everything else is a row below.
--
-- Config table shape (matches the platform): (app_id, config_id, config_data JSON).
-- Customise every CHANGE_ME before running.
-- ============================================================

INSERT INTO config (app_id, config_id, config_data) VALUES
  ('datasteward', 'database',
   '{"url":"jdbc:mysql://localhost:3306/datasteward?cachePrepStmts=true&prepStmtCacheSize=250&prepStmtCacheSqlLimit=2048","username":"vhp_datasteward_app","password":"CHANGE_ME","pool":{"min-idle":2,"max-pool-size":20}}'),

  ('datasteward', 'auth',
   '{"casdoor-endpoint":"https://CHANGE_ME_casdoor:8444","org-name":"voror","app-name":"datasteward","client-id":"CHANGE_ME","client-secret":"CHANGE_ME"}'),

  -- Optional (2026-11-18 User Manager): every value shown is the default, so the row can be left out.
  -- application-name: the UM application whose access profiles the role selector reads.
  -- admin-client-id / admin-client-secret: Casdoor application used for user administration if not the auth row's.
  ('datasteward', 'user-manager',
   '{"application-name":"eds-dsa-manager","cache-seconds":300}')

ON DUPLICATE KEY UPDATE config_data = VALUES(config_data);
