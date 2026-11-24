package org.voror.datasteward.endpoints;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.ItemDeleter;
import org.voror.datasteward.dal.MappingWriter;
import org.voror.datasteward.dal.Tx;
import org.voror.datasteward.json.JsonDocumentation;
import org.voror.datasteward.json.JsonPurpose;

import java.util.List;
import java.util.Optional;

/**
 * The write patterns shared by the DSM item endpoints, each followed by an audit record ({@link Audit}):
 * create-or-update of an item's own fields, a relationship update, and delete.
 */
final class Writes {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @FunctionalInterface
    interface Loader {
        Optional<?> load(String uuid) throws Exception;
    }

    @FunctionalInterface
    interface Creator {
        String create() throws Exception;
    }

    @FunctionalInterface
    interface Updater {
        boolean update() throws Exception;
    }

    @FunctionalInterface
    interface MappingWork {
        void write(MappingWriter writer) throws Exception;
    }

    private Writes() {
    }

    /** No uuid: create (201 + uuid). Otherwise update (200 + uuid, or 404). Audited with the item's fields. */
    static Response save(SecurityContext sc, Audit.ItemType type, String uuid, Loader loader, Creator creator,
                         Updater updater) throws Exception {
        if (uuid == null || uuid.isBlank()) {
            String created = creator.create();
            Optional<?> after = loader.load(created);
            ObjectNode audit = Audit.start(Audit.Action.ADD, type, created, nameOf(after));
            Audit.snapshot(audit, after.orElse(null));
            Audit.record(sc, Audit.Action.ADD, type, audit);
            return Response.status(Response.Status.CREATED).entity(created).build();
        }
        Optional<?> before = loader.load(uuid);
        if (before.isEmpty() || !updater.update()) {
            return Response.status(Response.Status.NOT_FOUND).entity("No " + type.label.toLowerCase() + " " + uuid).build();
        }
        Optional<?> after = loader.load(uuid);
        ObjectNode audit = Audit.start(Audit.Action.EDIT, type, uuid, nameOf(after));
        Audit.changes(audit, before.get(), after.orElse(null));
        if (Audit.hasDetail(audit)) {
            Audit.record(sc, Audit.Action.EDIT, type, audit);
        }
        return Response.ok(uuid).build();
    }

    /** Relationship update in one transaction (400 without a uuid, 404 for an unknown item). Audited if anything changed. */
    static Response mappings(SecurityContext sc, Audit.ItemType type, String uuid, Loader loader, MappingWork work)
            throws Exception {
        if (uuid == null || uuid.isBlank()) {
            return Response.status(Response.Status.BAD_REQUEST).entity(type.label + " uuid is required").build();
        }
        Optional<?> item = loader.load(uuid);
        if (item.isEmpty()) {
            return Response.status(Response.Status.NOT_FOUND).entity("No " + type.label.toLowerCase() + " " + uuid).build();
        }
        ObjectNode audit = Audit.start(Audit.Action.EDIT, type, uuid, nameOf(item));
        Tx.run(sql -> {
            try {
                work.write(new MappingWriter(sql, audit));
            } catch (java.sql.SQLException | RuntimeException e) {
                throw e;
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
            return null;
        });
        if (Audit.hasDetail(audit)) {
            Audit.record(sc, Audit.Action.EDIT, type, audit);
        }
        return Response.ok(uuid).build();
    }

    /** Delete each item and its links (400 with no uuids, 404 if none existed, else 200 + the number deleted). */
    static Response delete(SecurityContext sc, Audit.ItemType type, String table, List<String> uuids, Loader loader)
            throws Exception {
        if (uuids == null || uuids.isEmpty() || uuids.stream().anyMatch(u -> u == null || u.isBlank())) {
            return Response.status(Response.Status.BAD_REQUEST).entity("uuids parameter is required").build();
        }
        int deleted = 0;
        for (String uuid : uuids) {
            Optional<?> before = loader.load(uuid);
            List<String> links = Tx.run(sql -> ItemDeleter.delete(sql, table, uuid));
            if (links == null) {
                continue;
            }
            deleted++;
            ObjectNode audit = Audit.start(Audit.Action.DELETE, type, uuid, nameOf(before));
            Audit.snapshot(audit, before.orElse(null));
            Audit.list(audit, "Links removed", links);
            Audit.record(sc, Audit.Action.DELETE, type, audit);
        }
        if (deleted == 0) {
            return Response.status(Response.Status.NOT_FOUND).entity("None of those " + type.label.toLowerCase() + "s exist").build();
        }
        return Response.ok(deleted).build();
    }

    /** Max sizes from the legacy DSM schema (purpose.title varchar(50); documentation varchar(200) / mediumtext). */
    static final int PURPOSE_TITLE_MAX = 50;
    static final int PURPOSE_DETAIL_MAX = 10000;
    static final int DOCUMENT_NAME_MAX = 200;
    static final int DOCUMENT_DATA_MAX = 16_777_215;

    /** Null if the purposes/benefits can be saved; a null detail becomes "" (the column is NOT NULL). */
    static String checkPurposes(String label, List<JsonPurpose> purposes) {
        if (purposes == null) {
            return null;
        }
        for (JsonPurpose p : purposes) {
            if (p == null || p.getTitle() == null || p.getTitle().isBlank()) {
                return label + ": every entry needs a title";
            }
            p.setTitle(p.getTitle().trim());
            if (p.getTitle().length() > PURPOSE_TITLE_MAX) {
                return label + ": a title can be at most " + PURPOSE_TITLE_MAX + " characters";
            }
            if (p.getDetail() == null) {
                p.setDetail("");
            }
            if (p.getDetail().length() > PURPOSE_DETAIL_MAX) {
                return label + ": a detail can be at most " + PURPOSE_DETAIL_MAX + " characters";
            }
        }
        return null;
    }

    /** Null if the documents can be saved (new ones, without a uuid, need a filename and the file data). */
    static String checkDocuments(List<JsonDocumentation> documents) {
        if (documents == null) {
            return null;
        }
        for (JsonDocumentation d : documents) {
            if (d == null) {
                return "Documents: empty entry";
            }
            if (d.getUuid() != null && !d.getUuid().isBlank()) {
                continue;
            }
            String error = checkDocument(d);
            if (error != null) {
                return error;
            }
        }
        return null;
    }

    static String checkDocument(JsonDocumentation d) {
        if (d == null || d.getFilename() == null || d.getFilename().isBlank()) {
            return "A document needs a filename";
        }
        if (d.getFileData() == null || d.getFileData().isBlank()) {
            return "Document " + d.getFilename() + " has no file data";
        }
        if (d.getFilename().length() > DOCUMENT_NAME_MAX || (d.getTitle() != null && d.getTitle().length() > DOCUMENT_NAME_MAX)) {
            return "A document's filename and title can be at most " + DOCUMENT_NAME_MAX + " characters";
        }
        if (d.getFileData().length() > DOCUMENT_DATA_MAX) {
            return "Document " + d.getFilename() + " is too large (about 12 MB at most)";
        }
        return null;
    }

    static String nameOf(Optional<?> item) {
        if (item.isEmpty()) {
            return null;
        }
        JsonNode name = MAPPER.valueToTree(item.get()).get("name");
        return name == null || name.isNull() ? null : name.asText();
    }

    static Response badRequest(String message) {
        return Response.status(Response.Status.BAD_REQUEST).entity(message).build();
    }
}
