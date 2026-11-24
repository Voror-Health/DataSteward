package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonDataSet;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for the {@code dataset} table. Port of {@code RdbmsCoreDataSetDal}. Relationship
 * maps (dpas/dsas/projects/regions) are served via sub-resource endpoints.
 */
public class DataSetDal {

    private static final String COLS = "uuid, name, description, technical_definition";

    static final RowMapper<JsonDataSet> CORE = rs -> {
        JsonDataSet d = new JsonDataSet();
        d.setUuid(rs.getString("uuid"));
        d.setName(rs.getString("name"));
        d.setDescription(rs.getString("description"));
        d.setTechnicalDefinition(rs.getString("technical_definition"));
        return d;
    };

    public Optional<JsonDataSet> getDataSet(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM dataset WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    public List<JsonDataSet> getDataSetsFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM dataset WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }

    public List<JsonDataSet> getAllDataSets() throws SQLException {
        String sql = "SELECT " + COLS + " FROM dataset ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE);
        }
    }

    public List<JsonDataSet> search(String expression) throws SQLException {
        String like = "%" + (expression == null ? "" : expression) + "%";
        String sql = "SELECT " + COLS + " FROM dataset WHERE name LIKE ? OR description LIKE ? ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, like, like);
        }
    }

    /** Insert a new row (legacy post with no uuid). Returns the new uuid. */
    public String saveDataSet(JsonDataSet c) throws SQLException {
        String uuid = java.util.UUID.randomUUID().toString();
        c.setUuid(uuid);
        try (Connection conn = DataStewardDb.getConnection()) {
            new SqlExecutor(conn).update("INSERT INTO dataset (uuid, name, description, technical_definition) VALUES (?, ?, ?, ?)", uuid, c.getName(), c.getDescription(), c.getTechnicalDefinition());
        }
        return uuid;
    }

    /** Replace an existing row's own columns. Returns false if there is no row with that uuid. */
    public boolean updateDataSet(JsonDataSet c) throws SQLException {
        try (Connection conn = DataStewardDb.getConnection()) {
            return new SqlExecutor(conn).update("UPDATE dataset SET name = ?, description = ?, technical_definition = ? WHERE uuid = ?", c.getName(), c.getDescription(), c.getTechnicalDefinition(), c.getUuid()) > 0;
        }
    }
}
