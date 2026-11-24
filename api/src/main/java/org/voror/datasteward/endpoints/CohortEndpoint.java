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
import org.voror.common.web.AbstractEndpoint;
import org.voror.datasteward.json.JsonCohort;
import org.voror.common.auth.RequiresAdmin;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.CohortDal;
import org.voror.datasteward.dal.DpaDal;
import org.voror.datasteward.dal.DsaDal;
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.dal.ProjectDal;
import org.voror.datasteward.dal.RegionDal;
import org.voror.datasteward.enums.MapType;

import java.util.List;

/**
 * REST API for cohorts ({@code /api/cohort}). Ported from the legacy DSM {@code CohortEndpoint}.
 * Read paths + relationship sub-resources (a cohort's parent DSAs/DPAs/projects/regions).
 * Writes (create/update, relationships, delete) are admin-only as legacy and audited ({@link Audit}).
 */
@Path("/cohort")
public final class CohortEndpoint extends AbstractEndpoint {

    private final CohortDal cohortDal = new CohortDal();
    private final DsaDal dsaDal = new DsaDal();
    private final DpaDal dpaDal = new DpaDal();
    private final ProjectDal projectDal = new ProjectDal();
    private final RegionDal regionDal = new RegionDal();
    private final MasterMappingDal masterMappingDal = new MasterMappingDal();

    private List<String> parents(String uuid, MapType parentType) throws Exception {
        return masterMappingDal.getParentMappings(uuid, MapType.COHORT.getMapType(), parentType.getMapType());
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.CohortEndpoint.Post")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Create a cohort (no uuid, 201 + new uuid) or replace an existing one's own fields "
            + "(uuid set, 200 + uuid; 404 if unknown). Relationships are not changed.")
    public Response postCohort(@Context SecurityContext sc, JsonCohort item) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (item == null || item.getName() == null || item.getName().isBlank()) {
                return Writes.badRequest("Cohort name is required");
            }
            if (item.getName().trim().length() > 100) {
                return Writes.badRequest("Cohort name can be at most 100 characters");
            }
            item.setName(item.getName().trim());
            if (item.getUuid() == null || item.getUuid().isBlank()) {
                item.setUuid(null);
            }
            return Writes.save(sc, Audit.ItemType.COHORT, item.getUuid(), cohortDal::getCohort,
                    () -> cohortDal.saveCohort(item), () -> cohortDal.updateCohort(item));
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.CohortEndpoint.UpdateMappings")
    @Path("/updateMappings")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Set the cohort's DPAs, DSAs, projects and regions (each map sent replaces that relationship; "
            + "maps left out are unchanged)")
    public Response updateMappings(@Context SecurityContext sc, JsonCohort item) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (item == null) {
                return Writes.badRequest("Cohort uuid is required");
            }
            String uuid = item.getUuid();
            MapType me = MapType.COHORT;
            return Writes.mappings(sc, Audit.ItemType.COHORT, uuid, cohortDal::getCohort, w -> {
                w.parents("Processing agreements", uuid, me, MapType.DATAPROCESSINGAGREEMENT, item.getDpas());
                w.parents("Sharing agreements", uuid, me, MapType.DATASHARINGAGREEMENT, item.getDsas());
                w.parents("Projects", uuid, me, MapType.PROJECT, item.getProjects());
                w.parents("Regions", uuid, me, MapType.REGION, item.getRegions());
            });
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.CohortEndpoint.Delete")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete cohorts with their links")
    public Response deleteCohorts(@Context SecurityContext sc, @QueryParam("uuids") List<String> uuids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Writes.delete(sc, Audit.ItemType.COHORT, "cohort", uuids, cohortDal::getCohort);
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.CohortEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get a cohort by uuid, search by name/description, or list all")
    public Response getCohort(@Context SecurityContext sc,
                              @QueryParam("uuid") String uuid,
                              @QueryParam("searchData") String searchData) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuid != null) {
                return cohortDal.getCohort(uuid)
                        .map(c -> Response.ok(c).build())
                        .orElse(Response.status(Response.Status.NOT_FOUND).build());
            }
            if (searchData != null) {
                return Response.ok(cohortDal.search(searchData)).build();
            }
            return Response.ok(cohortDal.getAllCohorts()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.CohortEndpoint.GetDsas")
    @Path("/dsas")
    @Operation(summary = "Data sharing agreements this cohort belongs to")
    public Response getDsas(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dsaDal.getDSAsFromList(parents(uuid, MapType.DATASHARINGAGREEMENT))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.CohortEndpoint.GetDpas")
    @Path("/dpas")
    @Operation(summary = "Data processing agreements this cohort belongs to")
    public Response getDpas(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(dpaDal.getDPAsFromList(parents(uuid, MapType.DATAPROCESSINGAGREEMENT))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.CohortEndpoint.GetProjects")
    @Path("/projects")
    @Operation(summary = "Projects this cohort belongs to")
    public Response getProjects(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(projectDal.getProjectsFromList(parents(uuid, MapType.PROJECT))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.CohortEndpoint.GetRegions")
    @Path("/regions")
    @Operation(summary = "Regions this cohort belongs to")
    public Response getRegions(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(regionDal.getRegionsFromList(parents(uuid, MapType.REGION))).build();
        } finally {
            clearLogbackMarkers();
        }
    }
}
