package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonRegion;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for the {@code region} table.
 *
 * <p>Read-path port of {@code RdbmsCoreRegionDal} + the app-layer {@code RegionDAL} search,
 * from JPA/Criteria to the {@code voror-common} SQL helpers. The write paths
 * (save/update/delete + {@code master_mapping} reconciliation + the before/after audit
 * trail) are a later P2 increment — they depend on the P4 audit-compare writer.</p>
 */
public class RegionDal {

    private static final String COLS = "uuid, name, description";
    private static final String FROM = " FROM region ";

    private static final RowMapper<JsonRegion> CORE = rs -> {
        JsonRegion r = new JsonRegion();
        r.setUuid(rs.getString("uuid"));
        r.setName(rs.getString("name"));
        r.setDescription(rs.getString("description"));
        return r;
    };

    /** A single region's core fields (relationship maps are populated by the endpoint layer). */
    public Optional<JsonRegion> getSingleRegion(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + FROM + "WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    /** All regions. */
    public List<JsonRegion> getAllRegions() throws SQLException {
        String sql = "SELECT " + COLS + FROM + "ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE);
        }
    }

    /** Regions whose UUID is in the supplied list (preserves nothing about order). */
    public List<JsonRegion> getRegionsFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + FROM + "WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }

    /** Case-insensitive search on name or description (legacy {@code RegionDAL.search}). */
    public List<JsonRegion> search(String expression) throws SQLException {
        String like = "%" + (expression == null ? "" : expression.toUpperCase()) + "%";
        String sql = "SELECT " + COLS + FROM
                + "WHERE upper(name) LIKE ? OR upper(description) LIKE ? ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, like, like);
        }
    }

    /** Insert a new region row. Generates a UUID if not already set. */
    public String saveRegion(JsonRegion region) throws SQLException {
        if (region.getUuid() == null || region.getUuid().isEmpty()) {
            region.setUuid(UUID.randomUUID().toString());
        }
        String sql = "INSERT INTO region (uuid, name, description) VALUES (?, ?, ?)";
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql, region.getUuid(), region.getName(), region.getDescription());
        }
        return region.getUuid();
    }

    /** Replace an existing region's name and description. Returns false if there is no region with that uuid. */
    public boolean updateRegion(JsonRegion region) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).update("UPDATE region SET name = ?, description = ? WHERE uuid = ?",
                    region.getName(), region.getDescription(), region.getUuid()) > 0;
        }
    }
}
