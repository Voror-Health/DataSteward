package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonPurpose;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for the {@code purpose} table (purposes and benefits — distinguished by their
 * {@code master_mapping} link type, PURPOSE vs BENEFIT). Port of {@code RdbmsCorePurposeDal}.
 */
public class PurposeDal {

    private static final String COLS = "uuid, title, detail";

    static final RowMapper<JsonPurpose> CORE = rs -> {
        JsonPurpose p = new JsonPurpose();
        p.setUuid(rs.getString("uuid"));
        p.setTitle(rs.getString("title"));
        p.setDetail(rs.getString("detail"));
        return p;
    };

    public Optional<JsonPurpose> getPurpose(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM purpose WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    public List<JsonPurpose> getPurposesFromList(List<String> uuids) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return getPurposesFromList(new SqlExecutor(c), uuids);
        }
    }

    /** As {@link #getPurposesFromList(List)}, on the caller's connection/transaction. */
    public List<JsonPurpose> getPurposesFromList(SqlExecutor sql, List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        return sql.query("SELECT " + COLS + " FROM purpose WHERE uuid IN (" + placeholders + ")", CORE, uuids.toArray());
    }
}
