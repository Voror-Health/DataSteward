package org.voror.datasteward.endpoints;

import com.codahale.metrics.annotation.Timed;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.voror.common.auth.RequiresAdmin;
import org.voror.common.web.AbstractEndpoint;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.DelegationDal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.voror.datasteward.endpoints.ApplicationEndpoint.blank;
import static org.voror.datasteward.endpoints.ApplicationEndpoint.checkText;
import static org.voror.datasteward.endpoints.ApplicationEndpoint.notFound;
import static org.voror.datasteward.endpoints.ApplicationEndpoint.trim;

/**
 * User Manager delegations ({@code /api/delegation}): which organisations' users an organisation may administer.
 * A delegation is a tree of organisations under a root; each child carries "create users" / "create super users"
 * flags. Port of the legacy User Manager {@code DelegationEndpoint} and {@code DelegationRelationshipEndpoint}
 * ({@code get}, {@code getd3}, {@code saveDelegation}, {@code deleteDelegation}, {@code saveRelationship},
 * {@code getDelegatedOrganisations}, {@code getGodModeOrganisations}). Reads are open to any signed-in user; writes are
 * admin-only and audited.
 *
 * <p>As in legacy, delegations are used by the Users page to choose which organisations an admin sees users of (their
 * own and those delegated to it; super users see every organisation in a delegation). Neither legacy nor DataSteward
 * enforces them on the server, and the two flags are recorded and shown but not checked anywhere.</p>
 */
@Path("/delegation")
public final class DelegationEndpoint extends AbstractEndpoint {

    static final int NAME_MAX = 100;

    public record DelegationBody(String uuid, String name, String rootOrganisation) {
    }

    public record RelationshipBody(String uuid, String delegation, String parentUuid, String childUuid, Boolean createUsers,
                                   Boolean createSuperUsers) {
    }

    private final DelegationDal dal = new DelegationDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DelegationEndpoint.List")
    @Operation(summary = "Live delegations; with organisationId, those it is the root of or appears in")
    public Response list(@Context SecurityContext sc, @QueryParam("organisationId") String organisationId) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dal.getDelegations(blank(organisationId) ? null : organisationId)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DelegationEndpoint.Tree")
    @Path("/tree")
    @Operation(summary = "A delegation and its organisation tree from the root; 404 if unknown")
    public Response tree(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            Optional<DelegationDal.Delegation> d = blank(uuid) ? Optional.empty() : dal.getDelegation(uuid);
            if (d.isEmpty()) {
                return notFound("delegation", uuid);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("delegation", d.get());
            body.put("tree", dal.getTree(uuid).orElse(null));
            return Response.ok(body).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DelegationEndpoint.Save")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "No uuid: create a delegation rooted at an organisation (201 + uuid). With uuid: rename it, or "
            + "change its root while it has no other organisations (200 + uuid; 404 if unknown)")
    public Response save(@Context SecurityContext sc, DelegationBody body) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (body == null) {
                return Writes.badRequest("A delegation is required");
            }
            String name = trim(body.name());
            String error = checkText("name", name, NAME_MAX, true);
            if (error != null) {
                return Writes.badRequest(error);
            }
            if (blank(body.rootOrganisation()) || !dal.organisationExists(body.rootOrganisation())) {
                return Writes.badRequest("A root organisation is required");
            }
            if (!blank(body.uuid())) {
                Optional<DelegationDal.Delegation> existing = dal.getDelegation(body.uuid());
                if (existing.isPresent() && !body.rootOrganisation().equals(existing.get().rootOrganisation())
                        && !dal.getRelationships(body.uuid()).isEmpty()) {
                    return Writes.badRequest("The root organisation can't change while the delegation has other organisations");
                }
            }
            return Writes.save(sc, Audit.ItemType.DELEGATION, body.uuid(), dal::getDelegation,
                    () -> dal.createDelegation(name, body.rootOrganisation()),
                    () -> dal.updateDelegation(body.uuid(), name, body.rootOrganisation()));
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DelegationEndpoint.Delete")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete delegations (soft) with all their relationships. 200 + number deleted; 404 if none existed")
    public Response delete(@Context SecurityContext sc, @QueryParam("uuids") List<String> uuids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuids == null || uuids.isEmpty() || uuids.stream().anyMatch(ApplicationEndpoint::blank)) {
                return Writes.badRequest("uuids parameter is required");
            }
            int deleted = 0;
            for (String uuid : uuids) {
                Optional<DelegationDal.Delegation> before = dal.getDelegation(uuid);
                if (before.isEmpty()) {
                    continue;
                }
                List<DelegationDal.Relationship> rels = dal.getRelationships(uuid);
                if (!dal.deleteDelegation(uuid)) {
                    continue;
                }
                deleted++;
                ObjectNode audit = Audit.start(Audit.Action.DELETE, Audit.ItemType.DELEGATION, uuid, before.get().name());
                Audit.snapshot(audit, before.get());
                Audit.list(audit, "Organisations removed", rels.stream().map(DelegationEndpoint::childLabel).toList());
                Audit.record(sc, Audit.Action.DELETE, Audit.ItemType.DELEGATION, audit);
            }
            if (deleted == 0) {
                return Response.status(Response.Status.NOT_FOUND).entity("None of those delegations exist").build();
            }
            return Response.ok(deleted).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DelegationEndpoint.SaveRelationship")
    @Path("/relationship")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "No uuid: add a child organisation under a parent already in the delegation (201 + uuid; 400 "
            + "if the parent is not in it or the child already is). With uuid: set its two flags (200 + uuid; 404 if unknown)")
    public Response saveRelationship(@Context SecurityContext sc, RelationshipBody body) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (body == null) {
                return Writes.badRequest("A relationship is required");
            }
            boolean createUsers = Boolean.TRUE.equals(body.createUsers());
            boolean createSuperUsers = Boolean.TRUE.equals(body.createSuperUsers());
            if (!blank(body.uuid())) {
                Optional<DelegationDal.Relationship> before = dal.getRelationship(body.uuid());
                if (before.isEmpty() || !dal.updateRelationshipFlags(body.uuid(), createUsers, createSuperUsers)) {
                    return notFound("delegation relationship", body.uuid());
                }
                Optional<DelegationDal.Relationship> after = dal.getRelationship(body.uuid());
                ObjectNode audit = Audit.start(Audit.Action.EDIT, Audit.ItemType.DELEGATION_RELATIONSHIP, body.uuid(),
                        relationshipName(before.get()));
                Audit.changes(audit, before.get(), after.orElse(null));
                if (Audit.hasDetail(audit)) {
                    Audit.record(sc, Audit.Action.EDIT, Audit.ItemType.DELEGATION_RELATIONSHIP, audit);
                }
                return Response.ok(body.uuid()).build();
            }
            if (blank(body.delegation()) || blank(body.parentUuid()) || blank(body.childUuid())) {
                return Writes.badRequest("delegation, parentUuid and childUuid are required");
            }
            if (dal.getDelegation(body.delegation()).isEmpty()) {
                return notFound("delegation", body.delegation());
            }
            if (!dal.organisationExists(body.childUuid())) {
                return Writes.badRequest("Unknown organisation " + body.childUuid());
            }
            String uuid;
            try {
                uuid = dal.addRelationship(body.delegation(), body.parentUuid(), body.childUuid(), createUsers, createSuperUsers);
            } catch (IllegalArgumentException e) {
                return Writes.badRequest(e.getMessage());
            }
            Optional<DelegationDal.Relationship> added = dal.getRelationship(uuid);
            ObjectNode audit = Audit.start(Audit.Action.ADD, Audit.ItemType.DELEGATION_RELATIONSHIP, uuid,
                    added.map(this::relationshipName).orElse(null));
            Audit.snapshot(audit, added.orElse(null));
            Audit.record(sc, Audit.Action.ADD, Audit.ItemType.DELEGATION_RELATIONSHIP, audit);
            return Response.status(Response.Status.CREATED).entity(uuid).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DelegationEndpoint.DeleteRelationship")
    @Path("/relationship")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Remove an organisation from its delegation, with every organisation below it. 200 + the "
            + "number removed; 404 if unknown")
    public Response deleteRelationship(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (blank(uuid)) {
                return Writes.badRequest("uuid parameter is required");
            }
            List<DelegationDal.Relationship> removed = dal.deleteBranch(uuid);
            if (removed.isEmpty()) {
                return notFound("delegation relationship", uuid);
            }
            ObjectNode audit = Audit.start(Audit.Action.DELETE, Audit.ItemType.DELEGATION_RELATIONSHIP, uuid,
                    relationshipName(removed.get(0)));
            Audit.snapshot(audit, removed.get(0));
            if (removed.size() > 1) {
                Audit.list(audit, "Organisations below it also removed",
                        removed.subList(1, removed.size()).stream().map(DelegationEndpoint::childLabel).toList());
            }
            Audit.record(sc, Audit.Action.DELETE, Audit.ItemType.DELEGATION_RELATIONSHIP, audit);
            return Response.ok(removed.size()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DelegationEndpoint.DelegatedOrganisations")
    @Path("/delegatedOrganisations")
    @Operation(summary = "The organisation and the organisations delegated to it (direct children in any delegation)")
    public Response delegatedOrganisations(@Context SecurityContext sc, @QueryParam("organisationId") String organisationId)
            throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (blank(organisationId)) {
                return Writes.badRequest("organisationId is required");
            }
            return Response.ok(dal.getDelegatedOrganisations(organisationId)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DelegationEndpoint.AllOrganisations")
    @Path("/allOrganisations")
    @Operation(summary = "Every organisation in a delegation, by name (the super user's list)")
    public Response allOrganisations(@Context SecurityContext sc) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dal.getAllDelegatedOrganisations()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    private String relationshipName(DelegationDal.Relationship r) {
        String parent;
        try {
            parent = dal.organisationName(r.parentUuid());
        } catch (Exception e) {
            parent = r.parentUuid();
        }
        return parent + " → " + (r.childName() == null ? r.childUuid() : r.childName());
    }

    private static String childLabel(DelegationDal.Relationship r) {
        return (r.childName() == null ? r.childUuid() : r.childName()) + " (" + r.childUuid() + ")";
    }
}
