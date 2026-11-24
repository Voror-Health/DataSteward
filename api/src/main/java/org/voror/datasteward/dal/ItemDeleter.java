package org.voror.datasteward.dal;

import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.enums.MapType;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Deletes a DSM item (DPA, DSA, project, cohort, data set or region) with its links. Legacy {@code deleteDPA} etc.
 * removed only the entity row and left its {@code master_mapping} rows behind; here every link to or from the item goes
 * too (as DataSteward's organisation delete already did), along with the purposes, benefits and documents that were
 * attached only to it.
 */
public final class ItemDeleter {

    private static final Set<String> TABLES = Set.of("data_processing_agreement", "data_sharing_agreement", "project",
            "cohort", "dataset", "region");

    private ItemDeleter() {
    }

    /** Returns the links that were removed ("PUBLISHER name (uuid)"), or null if there was no such item. */
    public static List<String> delete(SqlExecutor sql, String table, String uuid) throws SQLException {
        if (!TABLES.contains(table)) {
            throw new IllegalArgumentException("Not a deletable table: " + table);
        }
        if (sql.queryOne("SELECT uuid FROM " + table + " WHERE uuid = ?", rs -> rs.getString(1), uuid).isEmpty()) {
            return null;
        }
        record Link(String other, short otherType, boolean owned) {
        }
        short purpose = MapType.PURPOSE.getMapType();
        short benefit = MapType.BENEFIT.getMapType();
        short document = MapType.DOCUMENT.getMapType();
        List<Link> links = new ArrayList<>(sql.query(
                "SELECT child_uuid, child_map_type_id FROM master_mapping WHERE parent_uuid = ?",
                rs -> new Link(rs.getString(1), rs.getShort(2),
                        rs.getShort(2) == purpose || rs.getShort(2) == benefit || rs.getShort(2) == document), uuid));
        links.addAll(sql.query("SELECT parent_uuid, parent_map_type_id FROM master_mapping WHERE child_uuid = ?",
                rs -> new Link(rs.getString(1), rs.getShort(2), false), uuid));

        List<String> described = new ArrayList<>();
        for (Link l : links) {
            described.add(MapType.valueOfTypeId(l.otherType()) + " "
                    + NameLookup.describe(sql, l.otherType(), List.of(l.other())).get(0));
        }
        sql.update("DELETE FROM master_mapping WHERE child_uuid = ? OR parent_uuid = ?", uuid, uuid);
        for (Link l : links) {
            if (l.owned() && sql.queryOne("SELECT child_uuid FROM master_mapping WHERE child_uuid = ? LIMIT 1",
                    rs -> rs.getString(1), l.other()).isEmpty()) {
                sql.update("DELETE FROM " + (l.otherType() == document ? "documentation" : "purpose") + " WHERE uuid = ?", l.other());
            }
        }
        sql.update("DELETE FROM " + table + " WHERE uuid = ?", uuid);
        return described;
    }
}
