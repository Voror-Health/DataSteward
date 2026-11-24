package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonAuditEntry;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Raw-SQL DAL for the Data Sharing Manager database's {@code audit} table (legacy UI-AuditTrail schema; DataSteward's
 * user_id is the Casdoor user name, so migration 2026-11-18_audit.sql widens it).
 */
public class AuditDal {

    /** Width of {@code audit.user_id} after the 2026-11-18 migration. */
    public static final int USER_ID_MAX_LENGTH = 255;

    private static final RowMapper<JsonAuditEntry> ROW = rs -> {
        JsonAuditEntry e = new JsonAuditEntry();
        e.setId(rs.getString("id"));
        Timestamp ts = rs.getTimestamp("timestamp");
        e.setTimestamp(ts == null ? null : ts.toLocalDateTime().toString());
        e.setAuditType(rs.getInt("audit_type"));
        e.setItemType(rs.getInt("item_type"));
        String after = rs.getString("item_after");
        e.setItemUuid(after != null ? after : rs.getString("item_before"));
        e.setUserId(rs.getString("user_id"));
        e.setAuditJson(rs.getString("audit_json"));
        return e;
    };

    public void insert(int auditType, int itemType, String itemBefore, String itemAfter, String auditJson, String userId)
            throws SQLException {
        String user = userId == null || userId.isBlank() ? "unknown" : userId;
        if (user.length() > USER_ID_MAX_LENGTH) {
            user = user.substring(0, USER_ID_MAX_LENGTH);
        }
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update("INSERT INTO audit (id, timestamp, audit_type, item_type, item_before, item_after,"
                            + " audit_json, user_id, organisation_id, project_id) VALUES (?, ?, ?, ?, ?, ?, ?, ?, NULL, NULL)",
                    UUID.randomUUID().toString(), new Timestamp(System.currentTimeMillis()), auditType, itemType,
                    itemBefore, itemAfter, auditJson, user);
        }
    }

    /** Newest first. Any filter may be null. */
    public List<JsonAuditEntry> list(Integer itemType, String userId, String itemUuid, int offset, int limit)
            throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = where(itemType, userId, itemUuid, params);
        params.add(limit);
        params.add(offset);
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query("SELECT id, timestamp, audit_type, item_type, item_before, item_after,"
                    + " user_id, audit_json FROM audit" + where + " ORDER BY timestamp DESC, id LIMIT ? OFFSET ?",
                    ROW, params.toArray());
        }
    }

    public int count(Integer itemType, String userId, String itemUuid) throws SQLException {
        List<Object> params = new ArrayList<>();
        String where = where(itemType, userId, itemUuid, params);
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne("SELECT COUNT(*) FROM audit" + where, rs -> rs.getInt(1), params.toArray())
                    .orElse(0);
        }
    }

    public Optional<JsonAuditEntry> get(String id) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne("SELECT id, timestamp, audit_type, item_type, item_before, item_after,"
                    + " user_id, audit_json FROM audit WHERE id = ?", ROW, id);
        }
    }

    private static String where(Integer itemType, String userId, String itemUuid, List<Object> params) {
        List<String> conds = new ArrayList<>();
        if (itemType != null) {
            conds.add("item_type = ?");
            params.add(itemType);
        }
        if (userId != null && !userId.isBlank()) {
            conds.add("user_id LIKE ?");
            params.add("%" + userId.trim() + "%");
        }
        if (itemUuid != null && !itemUuid.isBlank()) {
            conds.add("(item_after = ? OR item_before = ?)");
            params.add(itemUuid.trim());
            params.add(itemUuid.trim());
        }
        return conds.isEmpty() ? "" : " WHERE " + String.join(" AND ", conds);
    }
}
