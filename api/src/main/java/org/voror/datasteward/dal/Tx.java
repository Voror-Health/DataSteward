package org.voror.datasteward.dal;

import org.voror.common.db.SqlExecutor;

import java.sql.Connection;
import java.sql.SQLException;

/** Runs a unit of work on one DataSteward connection in a single transaction (rolled back on any exception). */
public final class Tx {

    private Tx() {
    }

    @FunctionalInterface
    public interface Work<T> {
        T run(SqlExecutor sql) throws SQLException;
    }

    public static <T> T run(Work<T> work) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            boolean autoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                T result = work.run(new SqlExecutor(c));
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(autoCommit);
            }
        }
    }
}
