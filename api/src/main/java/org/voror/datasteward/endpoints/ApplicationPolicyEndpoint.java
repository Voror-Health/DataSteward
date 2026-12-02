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

import static org.voror.datasteward.endpoints.ApplicationEndpoint.blank;
import static org.voror.datasteward.endpoints.ApplicationEndpoint.checkText;
import static org.voror.datasteward.endpoints.ApplicationEndpoint.conflict;
import static org.voror.datasteward.endpoints.ApplicationEndpoint.notFound;
import static org.voror.datasteward.endpoints.ApplicationEndpoint.trim;

/**
 * Application policies ({@code /api/applicationPolicy}): named sets of access profiles, given to users (Users page)
 * and to projects (Project page). A user's project assignment grants the profiles that both policies contain. Port of
 * the legacy User Manager {@code ApplicationPolicyEndpoint} and {@code RoleTypeAccessProfileEndpoint} (the policy's
 * "role type access profiles", i.e. {@code application_policy_attribute} rows). Reads are open to any signed-in user;
 * writes are admin-only and audited (a change of profiles is one "edited" row on the policy, listing what was added
 * and removed; legacy wrote one row per attribute).
 *
 * <p>Unlike legacy, a policy that a user or a project still has can't be deleted (409 with the counts): deleting it
 * would silently take access away from them.</p>
 */
@Path("/applicationPolicy")
public final class ApplicationPolicyEndpoint extends AbstractEndpoint {

    static final int NAME_MAX = 100;
    static final int DESCRIPTION_MAX = 1000;

    public record PolicyBody(String id, String name, String description, String jobCategoryId) {
    }

    public record ProfilesBody(String policyId, List<String> profileIds) {
    }

    private final ApplicationDal dal = new ApplicationDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationPolicyEndpoint.List")
    @Operation(summary = "Live policies with their job category and how many profiles, users and projects each has")
    public Response list(@Context SecurityContext sc) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dal.getPolicies()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationPolicyEndpoint.Detail")
    @Path("/detail")
    @Operation(summary = "One policy with the access profiles it grants; 404 if unknown or deleted")
    public Response detail(@Context SecurityContext sc, @QueryParam("id") String id) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            Optional<ApplicationDal.Policy> policy = blank(id) ? Optional.empty() : dal.getPolicy(id);
            if (policy.isEmpty()) {
                return notFound("application policy", id);
            }
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("policy", policy.get());
            body.put("profiles", dal.getPolicyProfiles(id));
            return Response.ok(body).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationPolicyEndpoint.JobCategories")
    @Path("/jobCategories")
    @Operation(summary = "Job categories (every policy has one)")
    public Response jobCategories(@Context SecurityContext sc) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dal.getJobCategories()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationPolicyEndpoint.Save")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "No id: create a policy (201 + id). With id: replace its name, description and job category "
            + "(200 + id; 404 if unknown). 409 if another policy has the name")
    public Response save(@Context SecurityContext sc, PolicyBody body) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (body == null) {
                return Writes.badRequest("An application policy is required");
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
            if (blank(body.jobCategoryId()) || !dal.jobCategoryExists(body.jobCategoryId())) {
                return Writes.badRequest("A job category is required");
            }
            if (dal.policyNamed(name, body.id()).isPresent()) {
                return conflict("There is already an application policy called " + name);
            }
            return Writes.save(sc, Audit.ItemType.APPLICATION_POLICY, body.id(), dal::getPolicy,
                    () -> dal.createPolicy(name, description, body.jobCategoryId()),
                    () -> dal.updatePolicy(body.id(), name, description, body.jobCategoryId()));
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationPolicyEndpoint.Profiles")
    @Path("/profiles")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Set the access profiles a policy grants (the whole list). 200 + the profiles; 404 for an "
            + "unknown policy, 400 for an unknown profile")
    public Response profiles(@Context SecurityContext sc, ProfilesBody body) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (body == null || blank(body.policyId()) || body.profileIds() == null
                    || body.profileIds().stream().anyMatch(ApplicationEndpoint::blank)) {
                return Writes.badRequest("policyId and profileIds are required");
            }
            Optional<ApplicationDal.Policy> policy = dal.getPolicy(body.policyId());
            if (policy.isEmpty()) {
                return notFound("application policy", body.policyId());
            }
            List<String> changes;
            try {
                changes = dal.replacePolicyProfiles(body.policyId(), body.profileIds());
            } catch (IllegalArgumentException e) {
                return Writes.badRequest(e.getMessage());
            }
            if (!changes.isEmpty()) {
                ObjectNode audit = Audit.start(Audit.Action.EDIT, Audit.ItemType.APPLICATION_POLICY, body.policyId(),
                        policy.get().name());
                Audit.list(audit, "Access profiles", changes);
                Audit.record(sc, Audit.Action.EDIT, Audit.ItemType.APPLICATION_POLICY, audit);
            }
            return Response.ok(dal.getPolicyProfiles(body.policyId())).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ApplicationPolicyEndpoint.Delete")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete a policy (soft). 409 while any user or project has it; 404 if unknown")
    public Response delete(@Context SecurityContext sc, @QueryParam("id") String id) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (blank(id)) {
                return Writes.badRequest("id parameter is required");
            }
            Optional<ApplicationDal.Policy> before = dal.getPolicy(id);
            if (before.isEmpty()) {
                return notFound("application policy", id);
            }
            ApplicationDal.Policy p = before.get();
            if (p.userCount() > 0 || p.projectCount() > 0) {
                return conflict(p.name() + " is still the policy of " + p.userCount() + " user(s) and "
                        + p.projectCount() + " project(s). Give them another policy first.");
            }
            List<ApplicationDal.Profile> profiles = dal.getPolicyProfiles(id);
            if (!dal.deletePolicy(id)) {
                return notFound("application policy", id);
            }
            ObjectNode audit = Audit.start(Audit.Action.DELETE, Audit.ItemType.APPLICATION_POLICY, id, p.name());
            Audit.snapshot(audit, p);
            Audit.list(audit, "Access profiles", profiles.stream().map(pr -> pr.applicationName() + " / " + pr.name()).toList());
            Audit.record(sc, Audit.Action.DELETE, Audit.ItemType.APPLICATION_POLICY, audit);
            return Response.ok().build();
        } finally {
            clearLogbackMarkers();
        }
    }
}
