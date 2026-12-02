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
import org.voror.common.auth.RequiresAdmin;
import org.voror.common.web.AbstractEndpoint;
import org.voror.datasteward.dal.UserManagerDal;
import org.voror.datasteward.json.JsonUmUser;
import org.voror.datasteward.um.UserDirectory;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Another application's view of a user's User Manager assignments, for service callers only
 * ({@code /machine-api/userAccess/*}, role {@code vhp_service}). Added for vhp-recordviewer (2026-11-25), whose
 * role selector and per-project access check used common/api's {@code /userManager/getUserProfile},
 * {@code getProjects} and {@code setDefaultProject} against the UM tables.
 *
 * <p>Same rule as {@link MeEndpoint} (the project policy's access profiles that the user's own policy also has),
 * but for the user and application the caller names, so the calling app passes its signed-in user's Casdoor name and
 * its own UM application name (e.g. {@code record-viewer}).</p>
 */
@Path("/userAccess")
public final class UserAccessEndpoint extends AbstractEndpoint {

    private static final Logger LOG = LoggerFactory.getLogger(UserAccessEndpoint.class);

    /** Only service users: these answer for any user named in the request. */
    static final String SERVICE_ROLE = "vhp_service";

    private final UserManagerDal umDal = new UserManagerDal();
    private final MeEndpoint me = new MeEndpoint();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserAccessEndpoint.Profile")
    @Path("/profile")
    @RequiresAdmin({SERVICE_ROLE})
    @Operation(summary = "A user's project assignments with the access profiles each grants for one application (service callers)")
    public Response profile(@Context SecurityContext sc,
                            @QueryParam("name") String name,
                            @QueryParam("application") String application) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (name == null || name.isBlank() || application == null || application.isBlank()) {
                return Writes.badRequest("name and application are required");
            }
            UserDirectory dir = UserDirectory.get();
            Optional<JsonUmUser> user = dir.byName(name).map(dir::toJson);
            if (user.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND).entity("No such Casdoor user").build();
            }
            String userId = user.get().getUserId();
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("name", name);
            body.put("userId", userId);
            body.put("displayName", user.get().label());
            body.put("firstName", user.get().getFirstName());
            body.put("lastName", user.get().getLastName());
            body.put("email", user.get().getEmail());
            body.put("application", application);
            body.put("projects", userId == null ? List.of() : me.projectsWithAccess(userId, application));
            return Response.ok(body).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserAccessEndpoint.DefaultProject")
    @Path("/defaultProject")
    @RequiresAdmin({SERVICE_ROLE})
    @Operation(summary = "Make one of the named user's own project assignments their default (service callers)")
    public Response defaultProject(@Context SecurityContext sc,
                                   @QueryParam("name") String name,
                                   @QueryParam("userProjectId") String userProjectId) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (name == null || name.isBlank() || userProjectId == null || userProjectId.isBlank()) {
                return Writes.badRequest("name and userProjectId are required");
            }
            String userId = UserDirectory.get().userIdOf(name);
            if (userId == null || !umDal.setDefaultProject(userId, userProjectId)) {
                return Response.status(Response.Status.NOT_FOUND).entity("Not one of the user's project assignments").build();
            }
            LOG.info("Default project of {} set to assignment {} by service user", name, userProjectId);
            return Response.ok().build();
        } finally {
            clearLogbackMarkers();
        }
    }
}
