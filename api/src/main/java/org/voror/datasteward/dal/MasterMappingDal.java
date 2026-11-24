package org.voror.datasteward.dal;

import org.voror.common.db.SqlExecutor;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for the {@code master_mapping} table — the single table that
 * records how DSM items link to one another (region↔organisation, agreement↔region, …).
 *
 * <p>Port of {@code RdbmsCoreMasterMappingDal} (JPA Criteria) to raw SQL via the
 * {@code voror-common} helpers. UUID columns are {@code CHAR(36)}, so String params
 * bind directly.</p>
 */
public class MasterMappingDal {

    private static final String TABLE = "master_mapping";

    /** One row of {@code master_mapping} (used by the delta query). */
    public record MasterMappingRow(String childUuid, short childMapTypeId,
                                   String parentUuid, short parentMapTypeId,
                                   boolean isDefault, Timestamp insertedAt) {
    }

    /** What a replace call changed: the uuids (of the other end of each link) added and removed. */
    public record Diff(List<String> added, List<String> removed) {
        public boolean isEmpty() {
            return added.isEmpty() && removed.isEmpty();
        }
    }

    /** Parents of a single child of the given types. */
    public List<String> getParentMappings(String childUuid, short childMapTypeId, short parentMapTypeId)
            throws SQLException {
        return getParentMappings(List.of(childUuid), childMapTypeId, parentMapTypeId);
    }

    /** Parents of any of the given children. */
    public List<String> getParentMappings(List<String> childUuids, short childMapTypeId, short parentMapTypeId)
            throws SQLException {
        if (childUuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = childUuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT parent_uuid FROM " + TABLE
                + " WHERE child_uuid IN (" + placeholders + ")"
                + " AND child_map_type_id = ? AND parent_map_type_id = ?";

        Object[] params = new Object[childUuids.size() + 2];
        int i = 0;
        for (String u : childUuids) params[i++] = u;
        params[i++] = childMapTypeId;
        params[i] = parentMapTypeId;

        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, rs -> rs.getString(1), params);
        }
    }

    /** Children of a single parent of the given types. */
    public List<String> getChildMappings(String parentUuid, short parentMapTypeId, short childMapTypeId)
            throws SQLException {
        String sql = "SELECT child_uuid FROM " + TABLE
                + " WHERE parent_uuid = ?"
                + " AND parent_map_type_id = ? AND child_map_type_id = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, rs -> rs.getString(1), parentUuid, parentMapTypeId, childMapTypeId);
        }
    }

    /** Mappings of the given types inserted in the last {@code days}, ordered by parent. */
    public List<MasterMappingRow> getChildMappingsInLastXDays(short parentMapTypeId, short childMapTypeId, int days)
            throws SQLException {
        LocalDate reference = LocalDate.now().minusDays(days);
        String sql = "SELECT child_uuid, child_map_type_id, parent_uuid, parent_map_type_id, is_default, inserted_at"
                + " FROM " + TABLE
                + " WHERE parent_map_type_id = ? AND child_map_type_id = ? AND inserted_at >= ?"
                + " ORDER BY parent_uuid ASC";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, rs -> new MasterMappingRow(
                    rs.getString("child_uuid"),
                    rs.getShort("child_map_type_id"),
                    rs.getString("parent_uuid"),
                    rs.getShort("parent_map_type_id"),
                    rs.getBoolean("is_default"),
                    rs.getTimestamp("inserted_at")
            ), parentMapTypeId, childMapTypeId, java.sql.Date.valueOf(reference));
        }
    }

    /**
     * Insert a single mapping row.
     *
     * @param childUuid      UUID of the child entity
     * @param childMapTypeId map type id of the child
     * @param parentUuid     UUID of the parent entity
     * @param parentMapTypeId map type id of the parent
     */
    public void saveMapping(String childUuid, short childMapTypeId, String parentUuid, short parentMapTypeId)
            throws SQLException {
        String sql = "INSERT INTO " + TABLE
                + " (child_uuid, child_map_type_id, parent_uuid, parent_map_type_id, is_default, inserted_at) "
                + "VALUES (?, ?, ?, ?, 0, NOW())";
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql, childUuid, childMapTypeId, parentUuid, parentMapTypeId);
        }
    }

    /**
     * Make {@code parentUuid}'s children of {@code childMapTypeId} exactly {@code newChildUuids}, inside the
     * caller's transaction: rows no longer wanted are deleted, new ones inserted, unchanged ones left alone (so
     * their {@code inserted_at} is kept). Port of legacy {@code updateMappingsAndAddToAudit(false, …)}.
     */
    public static Diff replaceChildMappings(SqlExecutor sql, String parentUuid, short parentMapTypeId,
                                            short childMapTypeId, Collection<String> newChildUuids)
            throws SQLException {
        List<String> current = sql.query("SELECT child_uuid FROM " + TABLE
                        + " WHERE parent_uuid = ? AND parent_map_type_id = ? AND child_map_type_id = ?",
                rs -> rs.getString(1), parentUuid, parentMapTypeId, childMapTypeId);
        Set<String> wanted = new LinkedHashSet<>(newChildUuids);
        Diff diff = new Diff(new ArrayList<>(), new ArrayList<>());
        for (String child : current) {
            if (!wanted.contains(child)) {
                sql.update(DELETE_ONE, child, childMapTypeId, parentUuid, parentMapTypeId);
                diff.removed().add(child);
            }
        }
        for (String child : wanted) {
            if (!current.contains(child)) {
                sql.update(INSERT_ONE, child, childMapTypeId, parentUuid, parentMapTypeId);
                diff.added().add(child);
            }
        }
        return diff;
    }

    /**
     * Make {@code childUuid}'s parents of {@code parentMapTypeId} exactly {@code newParentUuids}, inside the
     * caller's transaction. Port of legacy {@code updateMappingsAndAddToAudit(true, …)}.
     */
    public static Diff replaceParentMappings(SqlExecutor sql, String childUuid, short childMapTypeId,
                                             short parentMapTypeId, Collection<String> newParentUuids)
            throws SQLException {
        List<String> current = sql.query("SELECT parent_uuid FROM " + TABLE
                        + " WHERE child_uuid = ? AND child_map_type_id = ? AND parent_map_type_id = ?",
                rs -> rs.getString(1), childUuid, childMapTypeId, parentMapTypeId);
        Set<String> wanted = new LinkedHashSet<>(newParentUuids);
        Diff diff = new Diff(new ArrayList<>(), new ArrayList<>());
        for (String parent : current) {
            if (!wanted.contains(parent)) {
                sql.update(DELETE_ONE, childUuid, childMapTypeId, parent, parentMapTypeId);
                diff.removed().add(parent);
            }
        }
        for (String parent : wanted) {
            if (!current.contains(parent)) {
                sql.update(INSERT_ONE, childUuid, childMapTypeId, parent, parentMapTypeId);
                diff.added().add(parent);
            }
        }
        return diff;
    }

    static final String INSERT_ONE = "INSERT INTO " + TABLE
            + " (child_uuid, child_map_type_id, parent_uuid, parent_map_type_id, is_default, inserted_at)"
            + " VALUES (?, ?, ?, ?, 0, NOW())";
    static final String DELETE_ONE = "DELETE FROM " + TABLE
            + " WHERE child_uuid = ? AND child_map_type_id = ? AND parent_uuid = ? AND parent_map_type_id = ?";

    /**
     * Delete a single mapping row.
     */
    public void deleteMapping(String childUuid, short childMapTypeId, String parentUuid, short parentMapTypeId)
            throws SQLException {
        String sql = "DELETE FROM " + TABLE
                + " WHERE child_uuid = ? AND child_map_type_id = ? "
                + "AND parent_uuid = ? AND parent_map_type_id = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql, childUuid, childMapTypeId, parentUuid, parentMapTypeId);
        }
    }
}
