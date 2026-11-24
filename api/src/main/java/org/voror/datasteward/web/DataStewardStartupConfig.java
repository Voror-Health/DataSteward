package org.voror.datasteward.web;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.servlet.ServletContextEvent;
import jakarta.servlet.ServletContextListener;
import jakarta.servlet.annotation.WebListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.config.ConfigManager;
import org.voror.common.config.DbConfigLoader;
import org.voror.common.db.DataSourceManager;
import org.voror.datasteward.dal.DataStewardDb;

/**
 * Boot wiring for the DataSteward API: initialise {@link ConfigManager} from the config
 * database (keyed by {@code app_id=datasteward}) and open the MySQL pool
 * ({@link DataStewardDb#POOL}) from the {@code database} config row.
 *
 * <p>All configuration — including the Casdoor {@code auth} block read by the valve — lives
 * in the config DB under {@code app_id=datasteward}; only the config DB connection is passed
 * via {@code setenv} ({@code CONFIG_JDBC_URL}/{@code CONFIG_JDBC_USERNAME}/{@code CONFIG_JDBC_PASSWORD}).
 * The pool connects as configured (e.g. {@code vhp_datasteward_app}, see
 * {@code database/mysql/datasteward/04_roles.sql}); an example seed is in
 * {@code deploy/config-seed.sql}. If the {@code database} row is absent the app still boots
 * (so {@code /public/system/health} answers); DB-backed endpoints fail until it is configured.</p>
 */
@WebListener
public class DataStewardStartupConfig implements ServletContextListener {

    private static final Logger log = LoggerFactory.getLogger(DataStewardStartupConfig.class);

    // Config keys (rows in the config DB under app_id 'datasteward').
    private static final String DEFAULT_APP_ID = "datasteward";
    private static final String DB_CONFIG_ID = "database";

    // OLTP service — pool defaults if the 'database' config carries no "pool" block.
    private static final int DEFAULT_MIN_IDLE = 2;
    private static final int DEFAULT_MAX_POOL = 20;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        String appId = sce.getServletContext().getInitParameter("app_id");
        if (appId == null) appId = DEFAULT_APP_ID;

        try {
            // All config (auth, database, ...) is loaded from the config DB keyed by app_id.
            // The config DB connection itself comes from setenv: CONFIG_JDBC_URL /
            // CONFIG_JDBC_USERNAME / CONFIG_JDBC_PASSWORD (read by DbConfigLoader).
            ConfigManager.initialize(appId, "default", new DbConfigLoader(appId));
            log.info("ConfigManager initialised for app_id={}", appId);
            initDataStewardPool();
        } catch (Exception e) {
            log.error("DataSteward API startup failed", e);
            throw new RuntimeException("DataSteward API startup failed", e);
        }
    }

    private void initDataStewardPool() {
        JsonNode node = ConfigManager.getInstance().getPropertyAsJson(DB_CONFIG_ID);
        if (node == null || !node.has("url")) {
            log.error("No '{}' config found for app_id=datasteward — DataSteward MySQL pool NOT "
                    + "initialised. DB-backed endpoints will fail until it is configured "
                    + "(see deploy/config-seed.sql).", DB_CONFIG_ID);
            return;
        }
        String jdbcUrl = node.get("url").asText();
        String username = node.has("username") ? node.get("username").asText() : null;
        String password = node.has("password") ? node.get("password").asText() : null;

        // Optional indirection: credentials held under a separate config key.
        if ((username == null || password == null)
                && (node.has("credentials") || node.has("nested_config"))) {
            String credKey = node.has("credentials")
                    ? node.get("credentials").asText()
                    : node.get("nested_config").asText();
            JsonNode creds = ConfigManager.getInstance().getPropertyAsJson(credKey);
            if (creds != null) {
                username = creds.has("username") ? creds.get("username").asText() : username;
                password = creds.has("password") ? creds.get("password").asText() : password;
            }
        }

        // Optional "pool": { "min-idle": N, "max-pool-size": M } block (matches the platform seed).
        int minIdle = DEFAULT_MIN_IDLE;
        int maxPool = DEFAULT_MAX_POOL;
        JsonNode pool = node.get("pool");
        if (pool != null) {
            if (pool.has("min-idle")) minIdle = pool.get("min-idle").asInt(DEFAULT_MIN_IDLE);
            if (pool.has("max-pool-size")) maxPool = pool.get("max-pool-size").asInt(DEFAULT_MAX_POOL);
        }

        DataSourceManager.initialize(DataStewardDb.POOL, jdbcUrl, username, password, minIdle, maxPool);
        log.info("DataSteward MySQL pool '{}' initialised (minIdle={}, maxPool={})",
                DataStewardDb.POOL, minIdle, maxPool);
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        DataSourceManager.shutdown();
        log.info("DataSteward API context destroyed");
    }
}
