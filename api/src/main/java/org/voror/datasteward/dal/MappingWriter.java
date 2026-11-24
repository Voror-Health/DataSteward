package org.voror.datasteward.dal;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.enums.MapType;
import org.voror.datasteward.json.JsonDocumentation;
import org.voror.datasteward.json.JsonPurpose;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Writes an item's relationships inside one transaction and notes each change in the audit record, as legacy
 * {@code MasterMappingDAL.updateMappingsAndAddToAudit} / {@code updatePurposesAndAddToAudit} /
 * {@code updateDocumentsAndAddToAudit} did. A null map or list means "leave that relationship alone"; an empty one
 * clears it.
 */
public final class MappingWriter {

    private final SqlExecutor sql;
    private final ObjectNode audit;

    public MappingWriter(SqlExecutor sql, ObjectNode audit) {
        this.sql = sql;
        this.audit = audit;
    }

    /** Make {@code parentUuid}'s children of {@code childType} exactly the keys of {@code wanted}. */
    public void children(String label, String parentUuid, MapType parentType, MapType childType, Map<UUID, String> wanted)
            throws SQLException {
        if (wanted == null) {
            return;
        }
        note(label, childType, MasterMappingDal.replaceChildMappings(sql, parentUuid, parentType.getMapType(),
                childType.getMapType(), keys(wanted)));
    }

    /** Make {@code childUuid}'s parents of {@code parentType} exactly the keys of {@code wanted}. */
    public void parents(String label, String childUuid, MapType childType, MapType parentType, Map<UUID, String> wanted)
            throws SQLException {
        if (wanted == null) {
            return;
        }
        note(label, parentType, MasterMappingDal.replaceParentMappings(sql, childUuid, childType.getMapType(),
                parentType.getMapType(), keys(wanted)));
    }

    /** Same as {@link #children} for a plain list of uuids. */
    public void childUuids(String label, String parentUuid, MapType parentType, MapType childType, List<String> wanted)
            throws SQLException {
        if (wanted == null) {
            return;
        }
        note(label, childType, MasterMappingDal.replaceChildMappings(sql, parentUuid, parentType.getMapType(),
                childType.getMapType(), wanted));
    }

    /** Same as {@link #parents} for a plain list of uuids. */
    public void parentUuids(String label, String childUuid, MapType childType, MapType parentType, List<String> wanted)
            throws SQLException {
        if (wanted == null) {
            return;
        }
        note(label, parentType, MasterMappingDal.replaceParentMappings(sql, childUuid, childType.getMapType(),
                parentType.getMapType(), wanted));
    }

    /**
     * Purposes or benefits ({@code kind} PURPOSE/BENEFIT) owned by an agreement. Entries whose uuid is one of the
     * owner's are updated in place if their title/detail changed; any other entry is a new purpose row (with a new uuid,
     * so a purpose can't be taken over from another agreement); the owner's purposes not sent are deleted.
     */
    public void purposes(String label, String ownerUuid, MapType ownerType, MapType kind, List<JsonPurpose> wanted)
            throws SQLException {
        if (wanted == null) {
            return;
        }
        List<String> current = childUuidsOf(ownerUuid, ownerType, kind);
        Map<String, JsonPurpose> stored = new HashMap<>();
        for (JsonPurpose p : new PurposeDal().getPurposesFromList(sql, current)) {
            stored.put(p.getUuid(), p);
        }
        Set<String> kept = new HashSet<>();
        List<String> added = new ArrayList<>();
        List<String> edited = new ArrayList<>();
        for (JsonPurpose p : wanted) {
            JsonPurpose old = p.getUuid() == null ? null : stored.get(p.getUuid());
            if (old != null && kept.add(old.getUuid())) {
                if (!Objects.equals(old.getTitle(), p.getTitle()) || !Objects.equals(old.getDetail(), p.getDetail())) {
                    sql.update("UPDATE purpose SET title = ?, detail = ? WHERE uuid = ?", p.getTitle(), p.getDetail(), old.getUuid());
                    edited.add(describe(old) + " -> " + describe(p));
                }
                continue;
            }
            String uuid = UUID.randomUUID().toString();
            sql.update("INSERT INTO purpose (uuid, title, detail) VALUES (?, ?, ?)", uuid, p.getTitle(), p.getDetail());
            sql.update(MasterMappingDal.INSERT_ONE, uuid, kind.getMapType(), ownerUuid, ownerType.getMapType());
            added.add(describe(p));
        }
        List<String> removed = new ArrayList<>();
        for (String uuid : current) {
            if (!kept.contains(uuid)) {
                sql.update(MasterMappingDal.DELETE_ONE, uuid, kind.getMapType(), ownerUuid, ownerType.getMapType());
                deleteIfUnlinked("purpose", uuid);
                removed.add(stored.containsKey(uuid) ? describe(stored.get(uuid)) : uuid);
            }
        }
        Audit.list(audit, label + " added", added);
        Audit.list(audit, label + " edited", edited);
        Audit.list(audit, label + " removed", removed);
    }

    /**
     * Documents attached to an item. Entries without a uuid are new uploads (filename and file data required);
     * an entry with a uuid keeps (or links) that document; the item's documents not sent are unlinked, and deleted
     * once nothing else links them.
     */
    public void documents(String ownerUuid, MapType ownerType, List<JsonDocumentation> wanted) throws SQLException {
        if (wanted == null) {
            return;
        }
        List<String> current = childUuidsOf(ownerUuid, ownerType, MapType.DOCUMENT);
        Set<String> kept = new HashSet<>();
        List<String> added = new ArrayList<>();
        for (JsonDocumentation d : wanted) {
            if (d.getUuid() == null || d.getUuid().isBlank()) {
                added.add(insertDocument(ownerUuid, ownerType, d));
            } else if (current.contains(d.getUuid())) {
                kept.add(d.getUuid());
            } else if (sql.queryOne("SELECT uuid FROM documentation WHERE uuid = ?", rs -> rs.getString(1), d.getUuid()).isPresent()) {
                sql.update(MasterMappingDal.INSERT_ONE, d.getUuid(), MapType.DOCUMENT.getMapType(), ownerUuid, ownerType.getMapType());
                kept.add(d.getUuid());
                added.addAll(NameLookup.describe(sql, MapType.DOCUMENT.getMapType(), List.of(d.getUuid())));
            }
        }
        List<String> gone = current.stream().filter(u -> !kept.contains(u)).toList();
        List<String> removed = NameLookup.describe(sql, MapType.DOCUMENT.getMapType(), gone);
        for (String uuid : gone) {
            sql.update(MasterMappingDal.DELETE_ONE, uuid, MapType.DOCUMENT.getMapType(), ownerUuid, ownerType.getMapType());
            deleteIfUnlinked("documentation", uuid);
        }
        Audit.list(audit, "Documents added", added);
        Audit.list(audit, "Documents removed", removed);
    }

    /** Store one uploaded document and attach it (legacy {@code addDocument}). Returns its description for the audit. */
    public String addDocument(String ownerUuid, MapType ownerType, JsonDocumentation d) throws SQLException {
        String line = insertDocument(ownerUuid, ownerType, d);
        Audit.list(audit, "Documents added", List.of(line));
        return d.getUuid();
    }

    private String insertDocument(String ownerUuid, MapType ownerType, JsonDocumentation d) throws SQLException {
        String uuid = UUID.randomUUID().toString();
        d.setUuid(uuid);
        String title = d.getTitle() == null || d.getTitle().isBlank() ? d.getFilename() : d.getTitle();
        sql.update("INSERT INTO documentation (uuid, title, filename, filedata) VALUES (?, ?, ?, ?)",
                uuid, title, d.getFilename(), d.getFileData());
        sql.update(MasterMappingDal.INSERT_ONE, uuid, MapType.DOCUMENT.getMapType(), ownerUuid, ownerType.getMapType());
        return d.getFilename() + " (" + uuid + ")";
    }

    private List<String> childUuidsOf(String parentUuid, MapType parentType, MapType childType) throws SQLException {
        return sql.query("SELECT child_uuid FROM master_mapping WHERE parent_uuid = ? AND parent_map_type_id = ?"
                        + " AND child_map_type_id = ?", rs -> rs.getString(1),
                parentUuid, parentType.getMapType(), childType.getMapType());
    }

    private void deleteIfUnlinked(String table, String uuid) throws SQLException {
        if (sql.queryOne("SELECT child_uuid FROM master_mapping WHERE child_uuid = ? LIMIT 1", rs -> rs.getString(1), uuid).isEmpty()) {
            sql.update("DELETE FROM " + table + " WHERE uuid = ?", uuid);
        }
    }

    private void note(String label, MapType otherType, MasterMappingDal.Diff diff) throws SQLException {
        Audit.list(audit, label + " added", NameLookup.describe(sql, otherType.getMapType(), diff.added()));
        Audit.list(audit, label + " removed", NameLookup.describe(sql, otherType.getMapType(), diff.removed()));
    }

    private static String describe(JsonPurpose p) {
        return p.getDetail() == null || p.getDetail().isBlank() ? p.getTitle() : p.getTitle() + ": " + p.getDetail();
    }

    private static List<String> keys(Map<UUID, String> map) {
        return map.keySet().stream().map(UUID::toString).toList();
    }
}
