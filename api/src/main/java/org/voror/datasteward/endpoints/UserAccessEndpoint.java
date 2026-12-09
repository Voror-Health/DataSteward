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
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.dal.OrganisationDal;
import org.voror.datasteward.dal.ProjectDal;
import org.voror.datasteward.dal.UserManagerDal;
import org.voror.datasteward.enums.MapType;
import org.voror.datasteward.json.JsonOrganisation;
import org.voror.datasteward.json.JsonProject;
import org.voror.datasteward.json.JsonUmUser;
import org.voror.datasteward.json.JsonUserProject;
import org.voror.datasteward.um.UserDirectory;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Another application's view of a user's User Manager assignments, for service callers only
 * ({@code /machine-api/userAccess/*}, role {@code vhp_service}). Added for vhp-recordviewer (2026-11-25), whose
 * role selector and per-project access check used common/api's {@code /userManager/getUserProfile},
 * {@code getProjects} and {@code setDefaultProject} against the UM tables.
 *
 * <p>Same rule as {@link MeEndpoint} (the project policy's access profiles that the user's own policy also has),
 * but for the user and application the caller names, so the calling app passes its signed-in user's Casdoor name and
 * its own UM application name (e.g. {@code record-viewer}).</p>
 *
 * <p>{@link #recordAccess} was added for vhp-getrecord-api (2026-12-07): its application access check and the
 * databases and publishers a caller may read.</p>
 */
@Path("/userAccess")
public final class UserAccessEndpoint extends AbstractEndpoint {

    private static final Logger LOG = LoggerFactory.getLogger(UserAccessEndpoint.class);

    /** Only service users: these answer for any user named in the request. */
    static final String SERVICE_ROLE = "vhp_service";

    private final UserManagerDal umDal = new UserManagerDal();
    private final ProjectDal projectDal = new ProjectDal();
    private final MasterMappingDal masterMappingDal = new MasterMappingDal();
    private final OrganisationDal organisationDal = new OrganisationDal();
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

    /**
     * For vhp-getrecord-api (2026-12-07), whose callers are external systems signed in as Casdoor users. Answers in
     * one call what the original read from the UM and DSM tables per request:
     * <ul>
     *     <li>{@code applicationAccess}: the user's own application policy grants some access profile of
     *     {@code application} (legacy {@code UserCache.getExternalUserApplicationAccess}, checked by common/api's
     *     ExternalAPIAccessFilter);</li>
     *     <li>{@code projects}: each project the user is assigned to, once, with its subscriber {@code configName},
     *     whether it is {@code active} ({@link ProjectDal#isActiveProject}) and, when it is, the ODS codes of its
     *     {@code publishers} (legacy {@code UserCache.getUserProjectForUserId}, {@code ProjectCache.getProjectDetails}
     *     and {@code ProjectCache.getAllPublishersForValidProject(projectId, true)}). An assignment to a project
     *     DataSteward no longer has is left out.</li>
     * </ul>
     * 404 when there is no such Casdoor user.
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.UserAccessEndpoint.RecordAccess")
    @Path("/recordAccess")
    @RequiresAdmin({SERVICE_ROLE})
    @Operation(summary = "A user's access to an application and their projects' databases and publishers (service callers)")
    public Response recordAccess(@Context SecurityContext sc,
                                 @QueryParam("name") String name,
                                 @QueryParam("application") String application) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (name == null || name.isBlank() || application == null || application.isBlank()) {
                return Writes.badRequest("name and application are required");
            }
            String userId = UserDirectory.get().userIdOf(name);
            if (userId == null) {
                return Response.status(Response.Status.NOT_FOUND).entity("No such Casdoor user").build();
            }

            String userPolicy = umDal.getUserApplicationPolicy(userId).orElse(null);
            boolean applicationAccess = userPolicy != null && umDal.getPolicyAttributes(userPolicy).stream()
                    .anyMatch(a -> application.equals(a.application()));

            LocalDate today = LocalDate.now(ZoneId.systemDefault());
            Set<String> seen = new LinkedHashSet<>();
            List<Map<String, Object>> projects = new ArrayList<>();
            for (JsonUserProject up : umDal.getUserProjects(userId)) {
                if (up.getProjectId() == null || !seen.add(up.getProjectId())) {
                    continue;
                }
                Optional<JsonProject> project = projectDal.getProject(up.getProjectId());
                if (project.isEmpty()) {
                    continue;
                }
                JsonProject p = project.get();
                boolean active = ProjectDal.isActiveProject(p, today);
                List<String> publishers = List.of();
                if (active) {
                    List<String> uuids = masterMappingDal.getChildMappings(p.getUuid(),
                            MapType.PROJECT.getMapType(), MapType.PUBLISHER.getMapType());
                    publishers = organisationDal.getOrganisationsFromList(uuids).stream()
                            .map(JsonOrganisation::getOdsCode)
                            .filter(Objects::nonNull)
                            .toList();
                }
                Map<String, Object> entry = new LinkedHashMap<>();
                entry.put("projectId", p.getUuid());
                entry.put("projectName", p.getName());
                entry.put("configName", p.getConfigName());
                entry.put("active", active);
                entry.put("publishers", publishers);
                projects.add(entry);
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("name", name);
            body.put("userId", userId);
            body.put("application", application);
            body.put("applicationAccess", applicationAccess);
            body.put("projects", projects);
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
