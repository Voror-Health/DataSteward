package org.voror.datasteward.audit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.ws.rs.core.SecurityContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.auth.SecurityUtils;
import org.voror.datasteward.dal.AuditDal;

import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * The DataSteward audit trail: one row in the Data Sharing Manager database's {@code audit} table per change, as the
 * legacy DSM wrote through UI-AuditTrail's {@code UIAuditJDBCDAL.addToAuditTrail} (same table, same audit_type and
 * item_type ids). {@code audit_json} holds a title, the item's uuid and name, and what changed.
 *
 * <p>A failure to write the audit row is logged and does not undo the change (the write has already committed).</p>
 */
public final class Audit {

    private static final Logger LOG = LoggerFactory.getLogger(Audit.class);
    static final ObjectMapper MAPPER = new ObjectMapper();

    /** {@code audit_action} ids. */
    public enum Action {
        ADD(0, "added"), EDIT(1, "edited"), DELETE(2, "deleted");

        public final int id;
        final String verb;

        Action(int id, String verb) {
            this.id = id;
            this.verb = verb;
        }
    }

    /** {@code item_type} ids (UI-AuditTrail populate tables.sql). */
    public enum ItemType {
        USER(1, "User"), DELEGATION(2, "Delegation"), DELEGATION_RELATIONSHIP(3, "Delegation relationship"),
        APPLICATION(5, "Application"), APPLICATION_PROFILE(6, "Application profile"),
        APPLICATION_POLICY(10, "Application policy"), PROJECT(12, "Project"), COHORT(13, "Cohort"), REGION(14, "Region"), ORGANISATION(15, "Organisation"),
        SERVICE(16, "Service"), DPA(17, "Data processing agreement"), DSA(18, "Data sharing agreement"),
        DATASET(19, "Data set");

        public final int id;
        public final String label;

        ItemType(int id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    /** Fields that are never copied into the audit (document contents). */
    private static final Set<String> SKIPPED = Set.of("fileData");
    private static final Set<String> BASE_KEYS = Set.of("title", "uuid", "name");

    private Audit() {
    }

    /** A new audit record: {"title": "Data set edited", "uuid": …, "name": …}. */
    public static ObjectNode start(Action action, ItemType type, String uuid, String name) {
        ObjectNode n = MAPPER.createObjectNode();
        n.put("title", type.label + " " + action.verb);
        n.put("uuid", uuid);
        if (name != null) {
            n.put("name", name);
        }
        return n;
    }

    /** Copy an item's own fields (not its relationship maps or lists) under "item". */
    public static void snapshot(ObjectNode audit, Object item) {
        audit.set("item", scalars(item));
    }

    /** Record each own field whose value differs, as "changes": {field: {before, after}}. */
    public static void changes(ObjectNode audit, Object before, Object after) {
        ObjectNode b = scalars(before);
        ObjectNode a = scalars(after);
        ObjectNode changes = MAPPER.createObjectNode();
        Iterator<String> names = union(b, a);
        while (names.hasNext()) {
            String f = names.next();
            JsonNode bv = b.get(f);
            JsonNode av = a.get(f);
            if (bv == null ? av != null : !bv.equals(av)) {
                ObjectNode c = changes.putObject(f);
                c.set("before", bv);
                c.set("after", av);
            }
        }
        if (!changes.isEmpty()) {
            audit.set("changes", changes);
        }
    }

    /** Add lines under a key such as "Publishers added". */
    public static void list(ObjectNode audit, String key, Collection<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        ArrayNode arr = audit.has(key) ? (ArrayNode) audit.get(key) : audit.putArray(key);
        lines.forEach(arr::add);
    }

    /** True if anything beyond the title/uuid/name has been recorded. */
    public static boolean hasDetail(ObjectNode audit) {
        Iterator<String> it = audit.fieldNames();
        while (it.hasNext()) {
            if (!BASE_KEYS.contains(it.next())) {
                return true;
            }
        }
        return false;
    }

    /** Write the record (user from the security context). Never throws. */
    public static void record(SecurityContext sc, Action action, ItemType type, ObjectNode audit) {
        String uuid = audit.path("uuid").asText(null);
        try {
            new AuditDal().insert(action.id, type.id,
                    action == Action.ADD ? null : uuid,
                    action == Action.DELETE ? null : uuid,
                    MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(audit),
                    SecurityUtils.getCurrentUserId(sc));
        } catch (Exception e) {
            LOG.error("Could not write the audit trail for {} {} {}", type, action, uuid, e);
        }
    }

    private static ObjectNode scalars(Object item) {
        ObjectNode out = MAPPER.createObjectNode();
        if (item == null) {
            return out;
        }
        JsonNode tree = MAPPER.valueToTree(item);
        for (Iterator<Map.Entry<String, JsonNode>> it = tree.fields(); it.hasNext(); ) {
            Map.Entry<String, JsonNode> e = it.next();
            if (e.getValue().isValueNode() && !e.getValue().isNull() && !SKIPPED.contains(e.getKey())) {
                out.set(e.getKey(), e.getValue());
            }
        }
        return out;
    }

    private static Iterator<String> union(ObjectNode a, ObjectNode b) {
        java.util.LinkedHashSet<String> names = new java.util.LinkedHashSet<>();
        a.fieldNames().forEachRemaining(names::add);
        b.fieldNames().forEachRemaining(names::add);
        return names.iterator();
    }
}
