package org.voror.datasteward.endpoints;

import com.codahale.metrics.annotation.Timed;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.voror.common.auth.RequiresAdmin;
import org.voror.common.web.AbstractEndpoint;
import org.voror.datasteward.dal.AuditDal;
import org.voror.datasteward.json.JsonAuditEntry;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The audit trail ({@code /api/audit}), admin-only. Replaces the legacy DSM Audit page, which read the same
 * {@code audit} table through UI-AuditTrail's {@code uiaudit/getUIAudit*} endpoints.
 */
@Path("/audit")
public final class AuditEndpoint extends AbstractEndpoint {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final int MAX_PAGE_SIZE = 200;

    private final AuditDal auditDal = new AuditDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.AuditEndpoint.List")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Audit entries, newest first: {count, entries}. Filters: itemType (12-19), user (contains), itemUuid.")
    public Response list(@Context SecurityContext sc,
                         @QueryParam("page") Integer page,
                         @QueryParam("pageSize") Integer pageSize,
                         @QueryParam("itemType") Integer itemType,
                         @QueryParam("user") String user,
                         @QueryParam("itemUuid") String itemUuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            int size = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, MAX_PAGE_SIZE);
            int p = page == null || page < 1 ? 1 : page;
            List<JsonAuditEntry> entries = auditDal.list(itemType, user, itemUuid, (p - 1) * size, size);
            for (JsonAuditEntry e : entries) {
                e.setTitle(field(e.getAuditJson(), "title"));
                e.setAuditJson(null);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("count", auditDal.count(itemType, user, itemUuid));
            body.put("entries", entries);
            return Response.ok(body).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.AuditEndpoint.Detail")
    @Path("/detail")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "One audit entry with its audit_json")
    public Response detail(@Context SecurityContext sc, @QueryParam("id") String id) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (id == null || id.isBlank()) {
                return Writes.badRequest("id is required");
            }
            return auditDal.get(id)
                    .map(e -> {
                        e.setTitle(field(e.getAuditJson(), "title"));
                        return Response.ok(e).build();
                    })
                    .orElse(Response.status(Response.Status.NOT_FOUND).build());
        } finally {
            clearLogbackMarkers();
        }
    }

    /** A top-level text field of the audit JSON (legacy rows have a different shape, so this may be null). */
    private static String field(String json, String name) {
        if (json == null) {
            return null;
        }
        try {
            JsonNode n = MAPPER.readTree(json).get(name);
            if (n == null) {
                n = MAPPER.readTree(json).get("Title");
            }
            return n == null || n.isNull() ? null : n.asText();
        } catch (Exception e) {
            return null;
        }
    }
}
