package org.voror.datasteward.dal;

import org.voror.common.db.DataSourceManager;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Central handle for the DataSteward MySQL pool.
 *
 * <p>DataSteward runs on the platform's standard MySQL 8.4 stack, in a single merged
 * {@code datasteward} database (DSM + UM tables). Its named HikariCP pool is
 * registered by {@link org.voror.datasteward.web.DataStewardStartupConfig} from the
 * config DB {@code database} row (app_id=datasteward), connecting as the {@code vhp_datasteward_app} user
 * (see {@code database/mysql/datasteward/04_roles.sql}). DAL classes acquire
 * connections via {@link #getConnection()} and run raw SQL with the {@code voror-common}
 * helpers ({@code SqlExecutor}, {@code RowMapper}, {@code TransactionTemplate}) —
 * unqualified table names resolve against the pool's default {@code datasteward}
 * database (new_plan.md §7; no ORM/JPA).</p>
 */
public final class DataStewardDb {

    /** Pool name initialised by {@code DataStewardStartupConfig} from the config DB {@code database} row. */
    public static final String POOL = "datasteward";

    private DataStewardDb() {
    }

    /** Borrow a connection from the DataSteward pool. Caller must close it. */
    public static Connection getConnection() throws SQLException {
        return DataSourceManager.getConnection(POOL);
    }

    /** True once the pool has been initialised (used by the readiness check). */
    public static boolean isReady() {
        return DataSourceManager.hasPool(POOL);
    }
}
