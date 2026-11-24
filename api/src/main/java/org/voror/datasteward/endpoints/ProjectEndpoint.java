package org.voror.datasteward.endpoints;

import com.codahale.metrics.annotation.Timed;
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
import org.voror.common.auth.SecurityUtils;
import org.voror.common.web.AbstractEndpoint;
import java.util.Optional;
import java.util.Map;
import org.voror.datasteward.um.UserDirectory;
import org.voror.datasteward.json.JsonUserProject;
import org.voror.datasteward.json.JsonUmUser;
import org.voror.datasteward.dal.UserManagerDal;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.voror.datasteward.json.JsonDocumentation;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.CohortDal;
import org.voror.datasteward.dal.DataSetDal;
import org.voror.datasteward.dal.DocumentationDal;
import org.voror.datasteward.dal.DsaDal;
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.dal.OrganisationDal;
import org.voror.datasteward.dal.ProjectDal;
import org.voror.datasteward.enums.MapType;
import org.voror.datasteward.json.JsonProject;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;

/**
 * REST API for data-sharing projects ({@code /api/project}). Ported from the legacy DSM
 * {@code ProjectEndpoint}. Read paths + relationship sub-resources.
 *
 * <p>Deferred (TODOs): the composite {@code getFullProjectJson}, the distribution / publisher
 * active-check methods (used by FeedSender), the linked schedule / extract-technical-details
 * project queries, documents, and delete. Writes are {@code POST /project} and {@code POST /project/updateMappings}.</p>
 */
@Path("/project")
public final class ProjectEndpoint extends AbstractEndpoint {

    private final ProjectDal projectDal = new ProjectDal();
    private final UserManagerDal umDal = new UserManagerDal();
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(ProjectEndpoint.class);
    private final OrganisationDal organisationDal = new OrganisationDal();
    private final CohortDal cohortDal = new CohortDal();
    private final DataSetDal dataSetDal = new DataSetDal();
    private final DsaDal dsaDal = new DsaDal();
    private final DocumentationDal documentationDal = new DocumentationDal();
    private final MasterMappingDal masterMappingDal = new MasterMappingDal();

    /**
     * Who may create or edit projects. Legacy DSM put {@code @RequiresAdmin} on every project write; DataSteward's
     * equivalent is voror-common's {@link RequiresAdmin} filter with the Casdoor admin roles: the platform UI admin
     * role ({@code vhp_ui_admin}, one of the valve's default required roles) and the DataSteward admin role
     * declared in web.xml ({@code datasteward_admin}).
     */
    static final String ROLE_UI_ADMIN = AdminRoles.UI_ADMIN;
    static final String ROLE_DATASTEWARD_ADMIN = AdminRoles.DATASTEWARD_ADMIN;

    private List<String> children(String uuid, MapType childType) throws Exception {
        return masterMappingDal.getChildMappings(uuid, MapType.PROJECT.getMapType(), childType.getMapType());
    }

    private static Response badRequest(String message) {
        return Response.status(Response.Status.BAD_REQUEST).entity(message).build();
    }

    private static String tooLong(String field, String value, int max) {
        return value != null && value.length() > max ? field + " must be at most " + max + " characters" : null;
    }

    /** Checks a project sent for create/update against the {@code project} columns. Null when it is acceptable. */
    static String validate(JsonProject p) {
        if (p == null) {
            return "Project is required";
        }
        if (p.getName() == null || p.getName().isBlank()) {
            return "Project name is required";
        }
        if (p.getProjectStatusId() == null) {
            return "Project status is required";
        }
        for (String err : new String[]{
                tooLong("Name", p.getName(), 100),
                tooLong("Summary", p.getSummary(), 500),
                tooLong("Business case", p.getBusinessCase(), 500),
                tooLong("Objectives", p.getObjectives(), 500),
                tooLong("IP address", p.getIpAddress(), 50),
                tooLong("Config name", p.getConfigName(), 200),
                tooLong("Lead user", p.getLeadUser(), 36),
                tooLong("Technical lead user", p.getTechnicalLeadUser(), 36)}) {
            if (err != null) {
                return err;
            }
        }
        LocalDate start;
        LocalDate end;
        try {
            start = p.getStartDate() == null ? null : LocalDate.parse(p.getStartDate());
            end = p.getEndDate() == null ? null : LocalDate.parse(p.getEndDate());
        } catch (DateTimeParseException e) {
            return "Dates must be yyyy-MM-dd";
        }
        if (start != null && end != null && end.isBefore(start)) {
            return "End date must come after start date";
        }
        return null;
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.Post")
    @Path("/")
    @RequiresAdmin({ROLE_UI_ADMIN, ROLE_DATASTEWARD_ADMIN})
    @Operation(summary = "Create a project (no uuid) or update an existing one's core fields (uuid set). "
            + "authorisedBy/authorisedDate only flag 'authorised': the server records the current user and time.")
    public Response postProject(@Context SecurityContext sc, JsonProject project) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (project != null) {
                project.setConfigName(ProjectDal.normaliseConfigName(project.getConfigName()));
            }
            String error = validate(project);
            if (error != null) {
                return badRequest(error);
            }
            String user = SecurityUtils.getCurrentUserId(sc);
            boolean isNew = project.getUuid() == null || project.getUuid().isBlank();
            JsonProject existing = null;
            if (!isNew) {
                existing = projectDal.getProject(project.getUuid()).orElse(null);
                if (existing == null) {
                    return Response.status(Response.Status.NOT_FOUND).entity("No project " + project.getUuid()).build();
                }
            }
            ProjectDal.applyAuthorisation(project, existing, user, LocalDateTime.now());
            if (project.getAuthorisedBy() != null && !project.getAuthorisedBy().equals(existing == null ? null : existing.getAuthorisedBy())) {
                if (user == null || user.isBlank()) {
                    return badRequest("Cannot authorise: no signed-in user");
                }
                if (user.length() > ProjectDal.AUTHORISED_BY_MAX_LENGTH) {
                    return badRequest("Cannot authorise: user name longer than "
                            + ProjectDal.AUTHORISED_BY_MAX_LENGTH + " characters");
                }
            }
            if (isNew) {
                String uuid = projectDal.createProject(project);
                ObjectNode audit = Audit.start(Audit.Action.ADD, Audit.ItemType.PROJECT, uuid, project.getName());
                Audit.snapshot(audit, projectDal.getProject(uuid).orElse(null));
                Audit.record(sc, Audit.Action.ADD, Audit.ItemType.PROJECT, audit);
                return Response.status(Response.Status.CREATED).entity(uuid).build();
            }
            projectDal.updateProject(project);
            ObjectNode audit = Audit.start(Audit.Action.EDIT, Audit.ItemType.PROJECT, project.getUuid(), project.getName());
            Audit.changes(audit, existing, projectDal.getProject(project.getUuid()).orElse(null));
            if (Audit.hasDetail(audit)) {
                Audit.record(sc, Audit.Action.EDIT, Audit.ItemType.PROJECT, audit);
            }
            return Response.ok(project.getUuid()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.UpdateMappings")
    @Path("/updateMappings")
    @RequiresAdmin({ROLE_UI_ADMIN, ROLE_DATASTEWARD_ADMIN})
    @Operation(summary = "Set the project's publishers, subscribers, DSAs, cohorts and data sets "
            + "(each map sent replaces that relationship; maps left out are unchanged). Core fields are not changed.")
    public Response updateMappings(@Context SecurityContext sc, JsonProject project) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (project == null || project.getUuid() == null || project.getUuid().isBlank()) {
                return badRequest("Project uuid is required");
            }
            String error = Writes.checkDocuments(project.getDocumentations());
            if (error != null) {
                return badRequest(error);
            }
            String uuid = project.getUuid();
            MapType me = MapType.PROJECT;
            // Same map types as ProjectDal.writeMappings (legacy MasterMappingDAL.updateProjectMappings).
            return Writes.mappings(sc, Audit.ItemType.PROJECT, uuid, projectDal::getProject, w -> {
                w.children("Publishers", uuid, me, MapType.PUBLISHER, project.getPublishers());
                w.children("Subscribers", uuid, me, MapType.SUBSCRIBER, project.getSubscribers());
                w.children("Cohorts", uuid, me, MapType.COHORT, project.getCohorts());
                w.children("Data sets", uuid, me, MapType.DATASET, project.getDataSets());
                w.parents("Sharing agreements", uuid, me, MapType.DATASHARINGAGREEMENT, project.getDsas());
                w.documents(uuid, me, project.getDocumentations());
            });
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.Delete")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete projects (and their documents) with their links")
    public Response deleteProjects(@Context SecurityContext sc, @QueryParam("uuids") List<String> uuids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Writes.delete(sc, Audit.ItemType.PROJECT, "project", uuids, projectDal::getProject);
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.AddDocument")
    @Path("/addDocument")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Attach an uploaded document (filename, title, base64 fileData) to the project. Returns the document uuid.")
    public Response addDocument(@Context SecurityContext sc, @QueryParam("uuid") String uuid, JsonDocumentation document)
            throws Exception {
        super.setLogbackMarkers(sc);
        try {
            String error = Writes.checkDocument(document);
            if (error != null) {
                return Writes.badRequest(error);
            }
            Response r = Writes.mappings(sc, Audit.ItemType.PROJECT, uuid, projectDal::getProject,
                    w -> w.addDocument(uuid, MapType.PROJECT, document));
            return r.getStatus() == 200 ? Response.ok(document.getUuid()).build() : r;
        } finally {
            clearLogbackMarkers();
        }
    }

    /** Body of {@code POST /project/applicationPolicy}. A blank policy id clears it. */
    public record ProjectApplicationPolicy(String projectUuid, String applicationPolicyId) {
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.UsersAssigned")
    @Path("/usersAssigned")
    @Operation(summary = "Users assigned to the project and the organisation they act for (\"Authority to share\"); "
            + "legacy getUsersAssignedToProject")
    public Response usersAssigned(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<JsonUserProject> rows = umDal.getUsersAssignedToProject(uuid);
            try {
                Map<String, JsonUmUser> users = UserDirectory.get().byUserId();
                for (JsonUserProject r : rows) {
                    JsonUmUser u = users.get(r.getUserId());
                    if (u != null) {
                        r.setUserLabel(u.label());
                        r.setUserName(u.getName());
                    }
                }
            } catch (Exception e) {
                // Names are a nicety: the assignments still show (by Casdoor user id) if Casdoor can't be reached.
                LOG.warn("Could not look up user names in Casdoor: {}", e.getMessage());
            }
            return Response.ok(rows).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.ApplicationPolicy")
    @Path("/applicationPolicy")
    @Operation(summary = "The project's application policy id ({applicationPolicyId}, null if none); legacy projectApplicationPolicy")
    public Response applicationPolicy(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            Map<String, Object> body = new java.util.HashMap<>();
            body.put("projectUuid", uuid);
            body.put("applicationPolicyId", umDal.getProjectApplicationPolicy(uuid).orElse(null));
            return Response.ok(body).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.SetApplicationPolicy")
    @Path("/applicationPolicy")
    @RequiresAdmin({ROLE_UI_ADMIN, ROLE_DATASTEWARD_ADMIN})
    @Operation(summary = "Set (or with a blank id, clear) the project's application policy; legacy setProjectApplicationPolicy")
    public Response setApplicationPolicy(@Context SecurityContext sc, ProjectApplicationPolicy body) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (body == null || body.projectUuid() == null || body.projectUuid().isBlank()) {
                return badRequest("Project uuid is required");
            }
            Optional<JsonProject> project = projectDal.getProject(body.projectUuid());
            if (project.isEmpty()) {
                return Response.status(Response.Status.NOT_FOUND).entity("No project " + body.projectUuid()).build();
            }
            String policy = body.applicationPolicyId() == null || body.applicationPolicyId().isBlank() ? null : body.applicationPolicyId();
            if (policy != null && !umDal.applicationPolicyExists(policy)) {
                return badRequest("Unknown application policy " + policy);
            }
            String old = umDal.setProjectApplicationPolicy(body.projectUuid(), policy).orElse(null);
            if (!java.util.Objects.equals(old, policy)) {
                ObjectNode audit = Audit.start(Audit.Action.EDIT, Audit.ItemType.PROJECT, body.projectUuid(), project.get().getName());
                ObjectNode change = audit.putObject("changes").putObject("applicationPolicyId");
                change.put("before", old);
                change.put("after", policy);
                Audit.record(sc, Audit.Action.EDIT, Audit.ItemType.PROJECT, audit);
            }
            return Response.ok(body.projectUuid()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get a project by uuid, search by name/summary, or list all")
    public Response getProject(@Context SecurityContext sc,
                               @QueryParam("uuid") String uuid,
                               @QueryParam("searchData") String searchData) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuid != null) {
                return projectDal.getProject(uuid)
                        .map(p -> Response.ok(p).build())
                        .orElse(Response.status(Response.Status.NOT_FOUND).build());
            }
            if (searchData != null) {
                return Response.ok(projectDal.search(searchData)).build();
            }
            return Response.ok(projectDal.getAllProjects()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.GetPublishers")
    @Path("/publishers")
    @Operation(summary = "Publisher organisations on the project")
    public Response getPublishers(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(organisationDal.getOrganisationsFromList(children(uuid, MapType.PUBLISHER))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.GetSubscribers")
    @Path("/subscribers")
    @Operation(summary = "Subscriber organisations on the project")
    public Response getSubscribers(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(organisationDal.getOrganisationsFromList(children(uuid, MapType.SUBSCRIBER))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.GetCohorts")
    @Path("/cohorts")
    @Operation(summary = "Cohorts on the project")
    public Response getCohorts(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(cohortDal.getCohortsFromList(children(uuid, MapType.COHORT))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.GetDataSets")
    @Path("/dataSets")
    @Operation(summary = "Datasets on the project")
    public Response getDataSets(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dataSetDal.getDataSetsFromList(children(uuid, MapType.DATASET))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.GetDsas")
    @Path("/dsas")
    @Operation(summary = "Data sharing agreements the project is linked to")
    public Response getDsas(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> dsaUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.PROJECT.getMapType(), MapType.DATASHARINGAGREEMENT.getMapType());
            return Response.ok(dsaDal.getDSAsFromList(dsaUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ProjectEndpoint.GetDocuments")
    @Path("/documents")
    @Operation(summary = "Documents attached to the project")
    public Response getDocuments(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(documentationDal.getDocumentsFromList(children(uuid, MapType.DOCUMENT))).build();
        } finally {
            clearLogbackMarkers();
        }
    }
}
