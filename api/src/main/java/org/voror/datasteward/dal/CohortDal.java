package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonCohort;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for the {@code cohort} table. Port of {@code RdbmsCoreCohortDal}. Relationship
 * maps (dpas/dsas/projects/regions) are served via sub-resource endpoints.
 */
public class CohortDal {

    private static final String COLS = "uuid, name, consent_model_id, description, technical_definition";

    static final RowMapper<JsonCohort> CORE = rs -> {
        JsonCohort c = new JsonCohort();
        c.setUuid(rs.getString("uuid"));
        c.setName(rs.getString("name"));
        c.setConsentModelId(rs.getObject("consent_model_id") == null ? null : rs.getShort("consent_model_id"));
        c.setDescription(rs.getString("description"));
        c.setTechnicalDefinition(rs.getString("technical_definition"));
        return c;
    };

    public Optional<JsonCohort> getCohort(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM cohort WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    public List<JsonCohort> getCohortsFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM cohort WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }

    public List<JsonCohort> getAllCohorts() throws SQLException {
        String sql = "SELECT " + COLS + " FROM cohort ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE);
        }
    }

    public List<JsonCohort> search(String expression) throws SQLException {
        String like = "%" + (expression == null ? "" : expression) + "%";
        String sql = "SELECT " + COLS + " FROM cohort WHERE name LIKE ? OR description LIKE ? ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, like, like);
        }
    }

    /** Insert a new row (legacy post with no uuid). Returns the new uuid. */
    public String saveCohort(JsonCohort c) throws SQLException {
        String uuid = java.util.UUID.randomUUID().toString();
        c.setUuid(uuid);
        try (Connection conn = DataStewardDb.getConnection()) {
            new SqlExecutor(conn).update("INSERT INTO cohort (uuid, name, consent_model_id, description, technical_definition) VALUES (?, ?, ?, ?, ?)", uuid, c.getName(), c.getConsentModelId(), c.getDescription(), c.getTechnicalDefinition());
        }
        return uuid;
    }

    /** Replace an existing row's own columns. Returns false if there is no row with that uuid. */
    public boolean updateCohort(JsonCohort c) throws SQLException {
        try (Connection conn = DataStewardDb.getConnection()) {
            return new SqlExecutor(conn).update("UPDATE cohort SET name = ?, consent_model_id = ?, description = ?, technical_definition = ? WHERE uuid = ?", c.getName(), c.getConsentModelId(), c.getDescription(), c.getTechnicalDefinition(), c.getUuid()) > 0;
        }
    }
}
