package org.voror.datasteward.endpoints;

import com.codahale.metrics.annotation.Timed;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.auth.RequiresAdmin;
import org.voror.common.web.AbstractEndpoint;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.DelegationDal;
import org.voror.datasteward.dal.Tx;
import org.voror.datasteward.dal.UserManagerDal;
import org.voror.datasteward.json.JsonUmUser;
import org.voror.datasteward.json.JsonUserProject;
import org.voror.datasteward.um.CasdoorUsers;
import org.voror.datasteward.um.UserDirectory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * User administration ({@code /api/user}): the Users page. Port of the legacy User Manager {@code UserEndpoint} /
 * {@code UserLogic}, with Casdoor in place of Keycloak: accounts are created, edited, disabled and given a new
 * password in Casdoor (as the Casdoor application, {@link CasdoorUsers}); project / region / application-policy
 * assignments are DataSteward's own tables, keyed by the Casdoor user id ({@link UserDirectory}). Everything except
 * the policy list and the user labels is admin-only, and every change is audited (item type User).
 *
 * <p>Not ported: hard delete (disable instead, which is reversible), machine users (a separate Keycloak realm in
 * legacy), and the "update password" e-mail (Casdoor has no admin-triggered reset mail; set a new password instead).</p>
 */
@Path("/user")
public final class UserEndpoint extends AbstractEndpoint {

    private static final Logger LOG = LoggerFactory.getLogger(UserEndpoint.class);
    /** Casdoor user names: letters, digits and {@code _ . @ -}. */
    static final Pattern NAME = Pattern.compile("[A-Za-z0-9_.@-]{1,100}");
    static final int MIN_PASSWORD = 8;

    /** Body of {@code POST /user/assignments}. A null list or id leaves that assignment alone; "" clears it. */
    public record Assignments(String name, List<JsonUserProject> projects, String regionId, String applicationPolicyId) {
    }

    private final UserManagerDal umDal = new UserManagerDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserEndpoint.Users")
    @Path("/users")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Casdoor users of the organisation, filtered by name / display name / e-mail; with "
            + "organisationId, only users with a project assignment at that DataSteward organisation")
    public Response users(@Context SecurityContext sc, @QueryParam("search") String search,
                          @QueryParam("organisationId") String organisationId) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<JsonUmUser> found = UserDirectory.get().search(search);
            if (!blank(organisationId)) {
                java.util.Set<String> ids = new java.util.HashSet<>(new DelegationDal().userIdsAtOrganisation(organisationId));
                found = found.stream().filter(u -> u.getUserId() != null && ids.contains(u.getUserId())).toList();
            }
            return Response.ok(found).build();
        } catch (CasdoorUsers.CasdoorException e) {
            return casdoorError(e);
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserEndpoint.User")
    @Path("/user")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "One user with their project, region and application policy assignments")
    public Response user(@Context SecurityContext sc, @QueryParam("name") String name) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            UserDirectory dir = UserDirectory.get();
            Optional<ObjectNode> u = dir.byName(name);
            if (u.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND).entity("No user " + name).build();
            }
            JsonUmUser user = dir.toJson(u.get());
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("user", user);
            String id = user.getUserId();
            body.put("projects", id == null ? List.of() : umDal.getUserProjects(id));
            body.put("regionId", id == null ? null : umDal.getUserRegion(id).orElse(null));
            body.put("applicationPolicyId", id == null ? null : umDal.getUserApplicationPolicy(id).orElse(null));
            return Response.ok(body).build();
        } catch (CasdoorUsers.CasdoorException e) {
            return casdoorError(e);
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserEndpoint.Create")
    @Path("/create")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Create a Casdoor user (name and password required); Casdoor gives it its id. 201 + the user; "
            + "409 if the name is taken")
    public Response create(@Context SecurityContext sc, JsonUmUser user) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (user == null || user.getName() == null || !NAME.matcher(user.getName().trim()).matches()) {
                return Writes.badRequest("A user name of letters, digits and _ . @ - (at most 100) is required");
            }
            String error = checkPassword(user.getPassword(), true);
            if (error == null) {
                error = checkFields(user);
            }
            if (error != null) {
                return Writes.badRequest(error);
            }
            String name = user.getName().trim();
            UserDirectory dir = UserDirectory.get();
            dir.invalidate();
            if (dir.byName(name).isPresent()) {
                return Response.status(Response.Status.CONFLICT).entity("There is already a user called " + name).build();
            }
            ObjectNode u = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
            u.put("name", name);
            u.put("type", "normal-user");
            u.put("password", user.getPassword());
            if (user.getEnabled() == null) {
                user.setEnabled(true);
            }
            dir.apply(user, u);
            dir.casdoor().add(u);
            dir.invalidate();
            // Casdoor gives the new user its id; read the user back to get it (it keys the UM tables).
            JsonUmUser created = dir.byName(name).map(dir::toJson).orElse(null);
            if (created == null || created.getUserId() == null) {
                return Response.status(Response.Status.BAD_GATEWAY)
                        .entity("Casdoor created " + name + " but did not return its id").build();
            }
            String userId = created.getUserId();
            ObjectNode audit = Audit.start(Audit.Action.ADD, Audit.ItemType.USER, userId, name);
            Audit.snapshot(audit, created);
            Audit.record(sc, Audit.Action.ADD, Audit.ItemType.USER, audit);
            return Response.status(Response.Status.CREATED).entity(created).build();
        } catch (CasdoorUsers.CasdoorException e) {
            return casdoorError(e);
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserEndpoint.Update")
    @Path("/update")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Update a Casdoor user's names, e-mail, phone and enabled flag (the user name can't change); "
            + "a password sets a new one. 404 if unknown")
    public Response update(@Context SecurityContext sc, JsonUmUser user) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (user == null || user.getName() == null || user.getName().isBlank()) {
                return Writes.badRequest("User name is required");
            }
            boolean reset = user.getPassword() != null && !user.getPassword().isEmpty();
            String error = reset ? checkPassword(user.getPassword(), true) : null;
            if (error == null) {
                error = checkFields(user);
            }
            if (error != null) {
                return Writes.badRequest(error);
            }
            UserDirectory dir = UserDirectory.get();
            dir.invalidate();
            Optional<ObjectNode> existing = dir.casdoor().get(user.getName());
            if (existing.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND).entity("No user " + user.getName()).build();
            }
            JsonUmUser before = dir.toJson(existing.get());
            ObjectNode u = existing.get().deepCopy();
            dir.apply(user, u);
            String userId = dir.userId(u);
            dir.casdoor().update(user.getName(), u);
            if (reset) {
                dir.casdoor().setPassword(user.getName(), user.getPassword());
            }
            dir.invalidate();
            JsonUmUser after = dir.toJson(u);
            ObjectNode audit = Audit.start(Audit.Action.EDIT, Audit.ItemType.USER, userId, user.getName());
            Audit.changes(audit, before, after);
            if (reset) {
                Audit.list(audit, "Password", List.of("reset by an administrator"));
            }
            if (Audit.hasDetail(audit)) {
                Audit.record(sc, Audit.Action.EDIT, Audit.ItemType.USER, audit);
            }
            return Response.ok(after).build();
        } catch (CasdoorUsers.CasdoorException e) {
            return casdoorError(e);
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserEndpoint.Assignments")
    @Path("/assignments")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Set a user's organisation/project assignments (whole list), region and application policy. "
            + "Keyed by the Casdoor user id. 404 for an unknown user")
    public Response assignments(@Context SecurityContext sc, Assignments body) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (body == null || body.name() == null || body.name().isBlank()) {
                return Writes.badRequest("User name is required");
            }
            if (body.projects() != null) {
                for (JsonUserProject p : body.projects()) {
                    if (p == null || blank(p.getOrganisationId()) || blank(p.getProjectId())) {
                        return Writes.badRequest("Every assignment needs an organisation and a project");
                    }
                }
            }
            if (!blank(body.applicationPolicyId()) && !umDal.applicationPolicyExists(body.applicationPolicyId())) {
                return Writes.badRequest("Unknown application policy " + body.applicationPolicyId());
            }
            UserDirectory dir = UserDirectory.get();
            Optional<ObjectNode> casdoorUser = dir.byName(body.name());
            if (casdoorUser.isEmpty()) {
                dir.invalidate();
                casdoorUser = dir.byName(body.name());
            }
            if (casdoorUser.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND).entity("No user " + body.name()).build();
            }
            String id = dir.userId(casdoorUser.get());
            if (id == null) {
                return Response.status(Response.Status.BAD_GATEWAY).entity("Casdoor has no id for " + body.name()).build();
            }
            ObjectNode audit = Audit.start(Audit.Action.EDIT, Audit.ItemType.USER, id, body.name());
            Tx.run(sql -> {
                if (body.projects() != null) {
                    Audit.list(audit, "Projects", umDal.replaceUserProjects(sql, id, body.projects()));
                }
                if (body.regionId() != null && umDal.setUserRegion(sql, id, body.regionId())) {
                    Audit.list(audit, "Region", List.of(body.regionId().isBlank() ? "cleared" : "set to " + body.regionId()));
                }
                if (body.applicationPolicyId() != null && umDal.setUserApplicationPolicy(sql, id, body.applicationPolicyId())) {
                    Audit.list(audit, "Application policy", List.of(body.applicationPolicyId().isBlank()
                            ? "cleared" : "set to " + body.applicationPolicyId()));
                }
                return null;
            });
            if (Audit.hasDetail(audit)) {
                Audit.record(sc, Audit.Action.EDIT, Audit.ItemType.USER, audit);
            }
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("userId", id);
            out.put("projects", umDal.getUserProjects(id));
            out.put("regionId", umDal.getUserRegion(id).orElse(null));
            out.put("applicationPolicyId", umDal.getUserApplicationPolicy(id).orElse(null));
            return Response.ok(out).build();
        } catch (CasdoorUsers.CasdoorException e) {
            return casdoorError(e);
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserEndpoint.ApplicationPolicies")
    @Path("/applicationPolicies")
    @Operation(summary = "Application policies (for the user and project pickers)")
    public Response applicationPolicies(@Context SecurityContext sc) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(umDal.getApplicationPolicies()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserEndpoint.Labels")
    @Path("/labels")
    @Operation(summary = "Display names for Casdoor user ids (project leads); unknown ids are left out")
    public Response labels(@Context SecurityContext sc, @QueryParam("ids") List<String> ids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (ids == null || ids.isEmpty()) {
                return Response.ok(Map.of()).build();
            }
            return Response.ok(UserDirectory.get().labels(new ArrayList<>(ids))).build();
        } catch (CasdoorUsers.CasdoorException e) {
            return casdoorError(e);
        } finally {
            clearLogbackMarkers();
        }
    }

    static Response casdoorError(CasdoorUsers.CasdoorException e) {
        LOG.warn("Casdoor user administration failed: {}", e.getMessage());
        return Response.status(Response.Status.BAD_GATEWAY).entity(e.getMessage()).build();
    }

    private static String checkPassword(String password, boolean required) {
        if (password == null || password.isEmpty()) {
            return required ? "A password is required" : null;
        }
        return password.length() < MIN_PASSWORD ? "A password must be at least " + MIN_PASSWORD + " characters" : null;
    }

    private static String checkFields(JsonUmUser u) {
        if (u.getEmail() != null && !u.getEmail().isBlank() && !u.getEmail().trim().matches("[^@\\s]+@[^@\\s]+")) {
            return "That is not an e-mail address";
        }
        for (String v : new String[]{u.getDisplayName(), u.getFirstName(), u.getLastName(), u.getEmail(), u.getPhone()}) {
            if (v != null && v.length() > 100) {
                return "Names, e-mail and phone can be at most 100 characters";
            }
        }
        return null;
    }

    private static boolean blank(String s) {
        return s == null || s.isBlank();
    }
}
