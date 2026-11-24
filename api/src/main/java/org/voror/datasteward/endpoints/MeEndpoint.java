package org.voror.datasteward.endpoints;

import com.codahale.metrics.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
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
import org.voror.common.auth.SecurityUtils;
import org.voror.common.web.AbstractEndpoint;
import org.voror.datasteward.dal.RegionDal;
import org.voror.datasteward.dal.UserManagerDal;
import org.voror.datasteward.json.JsonUmUser;
import org.voror.datasteward.json.JsonUserProject;
import org.voror.datasteward.um.UmSettings;
import org.voror.datasteward.um.UserDirectory;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The signed-in user's own User Manager profile ({@code /api/me}), for the role selector: their project assignments
 * with the DataSteward access profiles each grants, their default, and their region. Replaces the legacy
 * {@code /userManager/getUserProfile}, {@code getProjects} and {@code setDefaultProject}, which took a user id from
 * the caller; here it is always the signed-in user.
 */
@Path("/me")
public final class MeEndpoint extends AbstractEndpoint {

    private static final Logger LOG = LoggerFactory.getLogger(MeEndpoint.class);

    private final UserManagerDal umDal = new UserManagerDal();
    private final RegionDal regionDal = new RegionDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.MeEndpoint.Profile")
    @Path("/profile")
    @Operation(summary = "The signed-in user's profile: Casdoor admin flag, Casdoor user id, region, and project assignments "
            + "with the access profiles they grant in DataSteward (role selector)")
    public Response profile(@Context SecurityContext sc) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            String name = SecurityUtils.getCurrentUserId(sc);
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("name", name);
            body.put("casdoorAdmin", sc != null && (sc.isUserInRole(AdminRoles.UI_ADMIN) || sc.isUserInRole(AdminRoles.DATASTEWARD_ADMIN)));
            String userId = null;
            try {
                UserDirectory dir = UserDirectory.get();
                Optional<JsonUmUser> me = dir.byName(name).map(dir::toJson);
                body.put("displayName", me.map(JsonUmUser::label).orElse(name));
                userId = me.map(JsonUmUser::getUserId).orElse(null);
                body.put("applicationName", dir.casdoor().settings().applicationName());
            } catch (Exception e) {
                // The app must stay usable on Casdoor roles alone if the user lookup fails.
                LOG.warn("Could not look up the signed-in user in Casdoor: {}", e.getMessage());
                body.put("displayName", name);
                body.put("userManagerError", "Your User Manager assignments could not be loaded.");
            }
            body.put("userId", userId);
            body.put("projects", userId == null ? List.of() : projectsWithAccess(userId, applicationName(body)));
            Optional<String> region = userId == null ? Optional.empty() : umDal.getUserRegion(userId);
            if (region.isPresent()) {
                body.put("regionId", region.get());
                regionDal.getSingleRegion(region.get()).ifPresent(r -> body.put("regionName", r.getName()));
            }
            return Response.ok(body).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.MeEndpoint.DefaultProject")
    @Path("/defaultProject")
    @Operation(summary = "Make one of the signed-in user's own project assignments their default")
    public Response defaultProject(@Context SecurityContext sc, @QueryParam("userProjectId") String userProjectId)
            throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (userProjectId == null || userProjectId.isBlank()) {
                return Writes.badRequest("userProjectId is required");
            }
            String userId = UserDirectory.get().userIdOf(SecurityUtils.getCurrentUserId(sc));
            if (userId == null || !umDal.setDefaultProject(userId, userProjectId)) {
                return Response.status(Response.Status.NOT_FOUND).entity("Not one of your project assignments").build();
            }
            return Response.ok().build();
        } finally {
            clearLogbackMarkers();
        }
    }

    private static String applicationName(Map<String, Object> body) {
        Object app = body.get("applicationName");
        if (app != null) {
            return app.toString();
        }
        try {
            return UmSettings.get().applicationName();
        } catch (Exception e) {
            return UmSettings.DEFAULT_APPLICATION_NAME;
        }
    }

    /** The user's assignments, each with the access profiles it grants for {@code applicationName}. */
    List<JsonUserProject> projectsWithAccess(String userId, String applicationName) throws Exception {
        List<JsonUserProject> projects = umDal.getUserProjects(userId);
        String userPolicy = umDal.getUserApplicationPolicy(userId).orElse(null);
        Map<String, List<UserManagerDal.PolicyAttribute>> byProject = new HashMap<>();
        for (JsonUserProject p : projects) {
            List<UserManagerDal.PolicyAttribute> attrs = byProject.get(p.getProjectId());
            if (attrs == null) {
                String projectPolicy = p.getProjectId() == null ? null : umDal.getProjectApplicationPolicy(p.getProjectId()).orElse(null);
                attrs = umDal.grantedAttributes(userPolicy, projectPolicy).stream()
                        .filter(a -> applicationName.equals(a.application())).toList();
                byProject.put(p.getProjectId(), attrs);
            }
            List<String> names = new ArrayList<>();
            attrs.forEach(a -> names.add(a.applicationAccessProfileName()));
            p.setAccessProfiles(names);
            p.setSuperUser(attrs.stream().anyMatch(UserManagerDal.PolicyAttribute::superUser));
        }
        return projects;
    }
}
