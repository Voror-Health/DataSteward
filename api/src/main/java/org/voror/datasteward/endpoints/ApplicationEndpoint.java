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
import org.voror.datasteward.dal.ApplicationDal;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * User Manager applications and their access profiles ({@code /api/application}). Port of the legacy User Manager
 * {@code ApplicationEndpoint} ({@code getApplications}, {@code saveApplication}, {@code deleteApplication}) and
 * {@code ApplicationAccessProfileEndpoint} ({@code getApplicationProfiles}, {@code saveApplicationProfiles},
 * {@code deleteApplicationProfile}). Reads are open to any signed-in user (as legacy); writes are admin-only and audited.
 *
 * <p>An application's <em>name</em> is what the apps look up (DataSteward's role selector uses the
 * {@code application-name} of the {@code user-manager} config row, default {@code eds-dsa-manager}; the Record Viewer
 * uses {@code record-viewer}), and so is a profile's name within it. Names are therefore unique (ignoring case) among
 * live applications, and among a live application's profiles: 409 otherwise.</p>
 */
@Path("/application")
public final class ApplicationEndpoint extends AbstractEndpoint {

    static final int NAME_MAX = 100;
    static final int DESCRIPTION_MAX = 500;

    public record ApplicationBody(String id, String name, String description, String applicationTree) {
    }

    public record ProfileBody(String id, String applicationId, String name, String description, Boolean superUser) {
    }

    private final ApplicationDal dal = new ApplicationDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationEndpoint.List")
    @Operation(summary = "Live applications, with the number of access profiles each has")
    public Response list(@Context SecurityContext sc) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dal.getApplications()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationEndpoint.Detail")
    @Path("/detail")
    @Operation(summary = "One application with its access profiles; 404 if unknown or deleted")
    public Response detail(@Context SecurityContext sc, @QueryParam("id") String id) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            Optional<ApplicationDal.Application> app = blank(id) ? Optional.empty() : dal.getApplication(id);
            if (app.isEmpty()) {
                return notFound("application", id);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("application", app.get());
            body.put("profiles", dal.getProfiles(id));
            return Response.ok(body).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationEndpoint.Profiles")
    @Path("/profiles")
    @Operation(summary = "Live access profiles of one application, or of every application when applicationId is left out")
    public Response profiles(@Context SecurityContext sc, @QueryParam("applicationId") String applicationId) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dal.getProfiles(blank(applicationId) ? null : applicationId)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationEndpoint.Save")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "No id: create an application (201 + id). With id: replace its name, description and tree "
            + "(200 + id; 404 if unknown). 409 if another application has the name")
    public Response save(@Context SecurityContext sc, ApplicationBody body) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (body == null) {
                return Writes.badRequest("An application is required");
            }
            String name = trim(body.name());
            String description = trim(body.description());
            String error = checkText("name", name, NAME_MAX, true);
            if (error == null) {
                error = checkText("description", description, DESCRIPTION_MAX, false);
            }
            if (error != null) {
                return Writes.badRequest(error);
            }
            String tree = blank(body.applicationTree()) ? "{}" : body.applicationTree();
            if (dal.applicationNamed(name, body.id()).isPresent()) {
                return conflict("There is already an application called " + name);
            }
            return Writes.save(sc, Audit.ItemType.APPLICATION, body.id(), dal::getApplication,
                    () -> dal.createApplication(name, description, tree),
                    () -> dal.updateApplication(body.id(), name, description, tree));
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationEndpoint.Delete")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete applications (soft), with their access profiles, which are also taken out of every "
            + "policy. 200 + number deleted; 404 if none existed")
    public Response delete(@Context SecurityContext sc, @QueryParam("ids") List<String> ids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (ids == null || ids.isEmpty() || ids.stream().anyMatch(ApplicationEndpoint::blank)) {
                return Writes.badRequest("ids parameter is required");
            }
            int deleted = 0;
            for (String id : ids) {
                Optional<ApplicationDal.Application> before = dal.getApplication(id);
                if (before.isEmpty()) {
                    continue;
                }
                List<ApplicationDal.Profile> profiles = dal.getProfiles(id);
                if (!dal.deleteApplication(id)) {
                    continue;
                }
                deleted++;
                ObjectNode audit = Audit.start(Audit.Action.DELETE, Audit.ItemType.APPLICATION, id, before.get().name());
                Audit.snapshot(audit, before.get());
                Audit.list(audit, "Access profiles deleted", profiles.stream().map(p -> p.name() + " (" + p.id() + ")").toList());
                Audit.record(sc, Audit.Action.DELETE, Audit.ItemType.APPLICATION, audit);
            }
            if (deleted == 0) {
                return Response.status(Response.Status.NOT_FOUND).entity("None of those applications exist").build();
            }
            return Response.ok(deleted).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationEndpoint.SaveProfile")
    @Path("/profile")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "No id: add an access profile to an application (201 + id). With id: replace its name, "
            + "description and super-user flag (200 + id; 404 if unknown). 409 if the application has another profile "
            + "with the name")
    public Response saveProfile(@Context SecurityContext sc, ProfileBody body) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (body == null) {
                return Writes.badRequest("An access profile is required");
            }
            String name = trim(body.name());
            String description = trim(body.description());
            String error = checkText("name", name, NAME_MAX, true);
            if (error == null) {
                error = checkText("description", description, DESCRIPTION_MAX, false);
            }
            if (error != null) {
                return Writes.badRequest(error);
            }
            boolean superUser = Boolean.TRUE.equals(body.superUser());
            String applicationId;
            if (blank(body.id())) {
                if (blank(body.applicationId()) || dal.getApplication(body.applicationId()).isEmpty()) {
                    return Writes.badRequest("Unknown application " + body.applicationId());
                }
                applicationId = body.applicationId();
            } else {
                Optional<ApplicationDal.Profile> existing = dal.getProfile(body.id());
                if (existing.isEmpty()) {
                    return notFound("access profile", body.id());
                }
                applicationId = existing.get().applicationId();
                if (!blank(body.applicationId()) && !body.applicationId().equals(applicationId)) {
                    return Writes.badRequest("An access profile can't be moved to another application");
                }
            }
            if (dal.profileNamed(applicationId, name, body.id()).isPresent()) {
                return conflict("The application already has an access profile called " + name);
            }
            return Writes.save(sc, Audit.ItemType.APPLICATION_PROFILE, body.id(), dal::getProfile,
                    () -> dal.createProfile(applicationId, name, description, superUser),
                    () -> dal.updateProfile(body.id(), name, description, superUser));
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationEndpoint.DeleteProfile")
    @Path("/profile")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete an access profile (soft) and take it out of every policy. 404 if unknown")
    public Response deleteProfile(@Context SecurityContext sc, @QueryParam("id") String id) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (blank(id)) {
                return Writes.badRequest("id parameter is required");
            }
            Optional<ApplicationDal.Profile> before = dal.getProfile(id);
            if (before.isEmpty()) {
                return notFound("access profile", id);
            }
            List<String> policies = dal.policiesWithProfile(id);
            if (!dal.deleteProfile(id)) {
                return notFound("access profile", id);
            }
            ObjectNode audit = Audit.start(Audit.Action.DELETE, Audit.ItemType.APPLICATION_PROFILE, id, before.get().name());
            Audit.snapshot(audit, before.get());
            Audit.list(audit, "Removed from policies", policies);
            Audit.record(sc, Audit.Action.DELETE, Audit.ItemType.APPLICATION_PROFILE, audit);
            return Response.ok().build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationEndpoint.ProfilePolicies")
    @Path("/profile/policies")
    @Operation(summary = "Names of the policies that grant an access profile (to warn before deleting it)")
    public Response profilePolicies(@Context SecurityContext sc, @QueryParam("id") String id) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(blank(id) ? List.of() : dal.policiesWithProfile(id)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    // ------------------------------------------------------------------ helpers shared with the policy / delegation endpoints

    static String checkText(String field, String value, int max, boolean required) {
        if (required && blank(value)) {
            return "A " + field + " is required";
        }
        if (value != null && value.length() > max) {
            return "The " + field + " can be at most " + max + " characters";
        }
        return null;
    }

    /** Trimmed; null becomes "" (the description columns are NOT NULL). */
    static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    static boolean blank(String s) {
        return s == null || s.isBlank();
    }

    static Response notFound(String what, String id) {
        return Response.status(Response.Status.NOT_FOUND).entity("No " + what + " " + id).build();
    }

    static Response conflict(String message) {
        return Response.status(Response.Status.CONFLICT).entity(message).build();
    }
}
