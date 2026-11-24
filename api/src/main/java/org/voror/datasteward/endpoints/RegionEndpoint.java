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
import org.voror.common.auth.RequiresAdmin;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.DpaDal;
import org.voror.datasteward.dal.DsaDal;
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.dal.OrganisationDal;
import org.voror.datasteward.dal.RegionDal;
import org.voror.datasteward.enums.MapType;
import org.voror.datasteward.json.JsonRegion;

import java.util.List;

/**
 * REST API for DSM regions ({@code /api/region}). Ported from the legacy DSM
 * {@code RegionEndpoint} + {@code RegionLogic} (Jakarta/Jersey 3, Swagger v3, raw-SQL DAL).
 *
 * <p><b>This increment (P2) implements the read paths</b> that depend only on
 * {@code region} + {@code master_mapping}. Deferred to later increments (noted with
 * {@code TODO}s):</p>
 * <ul>
 *   <li>{@code POST /}, {@code POST /updateMappings}, {@code DELETE /} — writes need the
 *       {@code master_mapping} reconciliation + the P4 before/after audit-compare writer.</li>
 *   <li>{@code GET /markers} — needs the Address-marker/geocoding DAL (later slice).</li>
 *   <li>{@code GET /getApiKey} — Google Maps key from config.</li>
 *   <li>{@code userId} region-scoping on {@code GET /} — needs UM {@code UserCache} (P3).</li>
 * </ul>
 * Per-request audit events (legacy {@code userAudit.save}) are emitted via the central
 * Audit API client once wired — see new_plan.md §3 / TODO(P4).
 */
@Path("/region")
public final class RegionEndpoint extends AbstractEndpoint {

    private final RegionDal regionDal = new RegionDal();
    private final OrganisationDal organisationDal = new OrganisationDal();
    private final DsaDal dsaDal = new DsaDal();
    private final DpaDal dpaDal = new DpaDal();
    private final MasterMappingDal masterMappingDal = new MasterMappingDal();

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.Post")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Create a region (no uuid, 201 + new uuid) or replace an existing one's name and description "
            + "(uuid set, 200 + uuid; 404 if unknown)")
    public Response postRegion(@Context SecurityContext sc, JsonRegion region) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (region == null || region.getName() == null || region.getName().isBlank()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("Region name is required").build();
            }
            if (region.getUuid() == null || region.getUuid().isBlank()) {
                region.setUuid(null);
            }
            return Writes.save(sc, Audit.ItemType.REGION, region.getUuid(), regionDal::getSingleRegion,
                    () -> regionDal.saveRegion(region), () -> regionDal.updateRegion(region));
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.Delete")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete regions with their links")
    public Response deleteRegions(@Context SecurityContext sc, @QueryParam("uuids") List<String> uuids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Writes.delete(sc, Audit.ItemType.REGION, "region", uuids, regionDal::getSingleRegion);
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.Get")
    @Path("/")
    @Operation(summary = "Return all regions, a single region by uuid, or search by name/description")
    public Response getRegion(@Context SecurityContext sc,
                              @QueryParam("uuid") String uuid,
                              @QueryParam("searchData") String searchData,
                              @QueryParam("userId") String userId) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (userId != null) {
                // TODO(P3): filter regions to those in scope for the user (UM UserCache).
                return Response.status(Response.Status.NOT_IMPLEMENTED)
                        .entity("userId region-scoping is pending UM integration").build();
            }
            if (uuid == null && searchData == null) {
                return Response.ok(regionDal.getAllRegions()).build();
            }
            if (uuid != null) {
                return regionDal.getSingleRegion(uuid)
                        .map(r -> Response.ok(r).build())
                        .orElse(Response.status(Response.Status.NOT_FOUND).build());
            }
            return Response.ok(regionDal.search(searchData)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.GetParentRegions")
    @Path("/parentRegions")
    @Operation(summary = "Parent regions linked to the given region")
    public Response getParentRegionsForRegion(@Context SecurityContext sc,
                                              @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> parentUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.REGION.getMapType(), MapType.REGION.getMapType());
            List<JsonRegion> regions = regionDal.getRegionsFromList(parentUuids);
            return Response.ok(regions).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.GetChildRegions")
    @Path("/childRegions")
    @Operation(summary = "Child regions linked to the given region")
    public Response getChildRegionsForRegion(@Context SecurityContext sc,
                                             @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> childUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.REGION.getMapType(), MapType.REGION.getMapType());
            List<JsonRegion> regions = regionDal.getRegionsFromList(childUuids);
            return Response.ok(regions).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.GetOrganisations")
    @Path("/organisations")
    @Operation(summary = "Organisations linked directly to the given region")
    public Response getOrganisationsForRegion(@Context SecurityContext sc,
                                              @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> orgUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.REGION.getMapType(), MapType.ORGANISATION.getMapType());
            return Response.ok(organisationDal.getOrganisationsFromList(orgUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.GetSharingAgreements")
    @Path("/sharingAgreements")
    @Operation(summary = "Data sharing agreements linked to the given region")
    public Response getSharingAgreementsForRegion(@Context SecurityContext sc,
                                                  @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> dsaUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.REGION.getMapType(), MapType.DATASHARINGAGREEMENT.getMapType());
            return Response.ok(dsaDal.getDSAsFromList(dsaUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.GetProcessingAgreements")
    @Path("/processingAgreements")
    @Operation(summary = "Data processing agreements linked to the given region")
    public Response getProcessingAgreementsForRegion(@Context SecurityContext sc,
                                                     @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> dpaUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.REGION.getMapType(), MapType.DATAPROCESSINGAGREEMENT.getMapType());
            return Response.ok(dpaDal.getDPAsFromList(dpaUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.RegionEndpoint.UpdateMappings")
    @Path("/updateMappings")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Update region relationships (sharing agreements, processing agreements, parent/child regions, organisations)")
    public Response updateMappings(@Context SecurityContext sc, JsonRegion region) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (region == null) {
                return Writes.badRequest("Region uuid is required");
            }
            String uuid = region.getUuid();
            MapType me = MapType.REGION;
            return Writes.mappings(sc, Audit.ItemType.REGION, uuid, regionDal::getSingleRegion, w -> {
                w.children("Sharing agreements", uuid, me, MapType.DATASHARINGAGREEMENT, region.getSharingAgreements());
                w.children("Processing agreements", uuid, me, MapType.DATAPROCESSINGAGREEMENT, region.getProcessingAgreements());
                w.parents("Parent regions", uuid, me, me, region.getParentRegions());
                w.children("Child regions", uuid, me, me, region.getChildRegions());
                w.children("Organisations", uuid, me, MapType.ORGANISATION, region.getOrganisations());
            });
        } finally {
            clearLogbackMarkers();
        }
    }
}
