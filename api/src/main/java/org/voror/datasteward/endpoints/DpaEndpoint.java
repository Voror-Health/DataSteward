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
import org.voror.common.web.AbstractEndpoint;
import org.voror.datasteward.json.JsonDocumentation;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.CohortDal;
import org.voror.datasteward.json.JsonDPA;
import org.voror.datasteward.dal.DataSetDal;
import org.voror.datasteward.dal.DocumentationDal;
import org.voror.datasteward.dal.DpaDal;
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.dal.OrganisationDal;
import org.voror.datasteward.dal.PurposeDal;
import org.voror.datasteward.dal.RegionDal;
import org.voror.datasteward.enums.MapType;

import java.util.List;

/**
 * REST API for Data Processing Agreements ({@code /api/dpa}). Ported from the legacy DSM
 * {@code DpaEndpoint} + {@code DpaLogic}.
 *
 * <p>Reads (single/search/list and the relationship sub-resources) are open to signed-in users. Every write
 * (create/update, delete, relationships incl. purposes/benefits/documents, addDocument) is admin-only as legacy
 * {@code @RequiresAdmin}, and audited ({@link Audit}). Not ported: {@code checkOrganisation*} (replaced by
 * {@code /organisation/hasDPA}) and the map markers.</p>
 */
@Path("/dpa")
public final class DpaEndpoint extends AbstractEndpoint {

    private final DpaDal dpaDal = new DpaDal();
    private final RegionDal regionDal = new RegionDal();
    private final OrganisationDal organisationDal = new OrganisationDal();
    private final PurposeDal purposeDal = new PurposeDal();
    private final CohortDal cohortDal = new CohortDal();
    private final DataSetDal dataSetDal = new DataSetDal();
    private final DocumentationDal documentationDal = new DocumentationDal();
    private final MasterMappingDal masterMappingDal = new MasterMappingDal();

    private List<String> children(String uuid, MapType childType) throws Exception {
        return masterMappingDal.getChildMappings(uuid, MapType.DATAPROCESSINGAGREEMENT.getMapType(), childType.getMapType());
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.Post")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Create a data processing agreement (no uuid, 201 + new uuid) or replace an existing one's core fields "
            + "(uuid set, 200 + uuid; 404 if unknown). Relationships are not changed.")
    public Response postDpa(@Context SecurityContext sc, JsonDPA dpa) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (dpa.getName() == null || dpa.getName().isBlank()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("DPA name is required").build();
            }
            if (dpa.getDsaStatusId() == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("DPA status is required").build();
            }
            if (dpa.getUuid() == null || dpa.getUuid().isBlank()) {
                dpa.setUuid(null);
            }
            return Writes.save(sc, Audit.ItemType.DPA, dpa.getUuid(), dpaDal::getDPA,
                    () -> dpaDal.saveDpa(dpa), () -> dpaDal.updateDpa(dpa));
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.Delete")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete data processing agreements (and their purposes, benefits and documents) with their links")
    public Response deleteDpas(@Context SecurityContext sc, @QueryParam("uuids") List<String> uuids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Writes.delete(sc, Audit.ItemType.DPA, "data_processing_agreement", uuids, dpaDal::getDPA);
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.AddDocument")
    @Path("/addDocument")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Attach an uploaded document (filename, title, base64 fileData) to the DPA. Returns the document uuid.")
    public Response addDocument(@Context SecurityContext sc, @QueryParam("uuid") String uuid, JsonDocumentation document)
            throws Exception {
        super.setLogbackMarkers(sc);
        try {
            String error = Writes.checkDocument(document);
            if (error != null) {
                return Writes.badRequest(error);
            }
            Response r = Writes.mappings(sc, Audit.ItemType.DPA, uuid, dpaDal::getDPA,
                    w -> w.addDocument(uuid, MapType.DATAPROCESSINGAGREEMENT, document));
            return r.getStatus() == 200 ? Response.ok(document.getUuid()).build() : r;
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get a DPA by uuid, search by name/description, or list all")
    public Response getDpa(@Context SecurityContext sc,
                           @QueryParam("uuid") String uuid,
                           @QueryParam("searchData") String searchData) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuid != null) {
                return dpaDal.getDPA(uuid)
                        .map(d -> Response.ok(d).build())
                        .orElse(Response.status(Response.Status.NOT_FOUND).build());
            }
            if (searchData != null) {
                return Response.ok(dpaDal.search(searchData)).build();
            }
            return Response.ok(dpaDal.getAllDPAs()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.GetRegions")
    @Path("/regions")
    @Operation(summary = "Regions linked to the DPA")
    public Response getRegions(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> regionUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.DATAPROCESSINGAGREEMENT.getMapType(), MapType.REGION.getMapType());
            return Response.ok(regionDal.getRegionsFromList(regionUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.GetPublishers")
    @Path("/publishers")
    @Operation(summary = "Publisher organisations linked to the DPA")
    public Response getPublishers(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> orgUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.DATAPROCESSINGAGREEMENT.getMapType(), MapType.PUBLISHER.getMapType());
            return Response.ok(organisationDal.getOrganisationsFromList(orgUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.GetPurposes")
    @Path("/purposes")
    @Operation(summary = "Purposes of the DPA")
    public Response getPurposes(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(purposeDal.getPurposesFromList(children(uuid, MapType.PURPOSE))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.GetBenefits")
    @Path("/benefits")
    @Operation(summary = "Benefits of the DPA")
    public Response getBenefits(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(purposeDal.getPurposesFromList(children(uuid, MapType.BENEFIT))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.GetCohorts")
    @Path("/cohorts")
    @Operation(summary = "Cohorts linked to the DPA")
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
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.GetDataSets")
    @Path("/datasets")
    @Operation(summary = "Datasets linked to the DPA")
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
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.GetDocuments")
    @Path("/documents")
    @Operation(summary = "Documents attached to the DPA")
    public Response getDocuments(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(documentationDal.getDocumentsFromList(children(uuid, MapType.DOCUMENT))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DpaEndpoint.UpdateMappings")
    @Path("/updateMappings")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Update DPA relationships (regions, publishers, cohorts, data sets, purposes, benefits, documents). "
            + "Each list sent replaces that relationship; lists left out are unchanged.")
    public Response updateMappings(@Context SecurityContext sc, JsonDPA dpa) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            String error = Writes.checkPurposes("Purposes", dpa.getPurposes());
            if (error == null) {
                error = Writes.checkPurposes("Benefits", dpa.getBenefits());
            }
            if (error == null) {
                error = Writes.checkDocuments(dpa.getDocumentations());
            }
            if (error != null) {
                return Writes.badRequest(error);
            }
            String uuid = dpa.getUuid();
            MapType me = MapType.DATAPROCESSINGAGREEMENT;
            return Writes.mappings(sc, Audit.ItemType.DPA, uuid, dpaDal::getDPA, w -> {
                w.parents("Regions", uuid, me, MapType.REGION, dpa.getRegions());
                w.children("Publishers", uuid, me, MapType.PUBLISHER, dpa.getPublishers());
                w.children("Cohorts", uuid, me, MapType.COHORT, dpa.getCohorts());
                w.children("Data sets", uuid, me, MapType.DATASET, dpa.getDataSets());
                w.purposes("Purposes", uuid, me, MapType.PURPOSE, dpa.getPurposes());
                w.purposes("Benefits", uuid, me, MapType.BENEFIT, dpa.getBenefits());
                w.documents(uuid, me, dpa.getDocumentations());
            });
        } finally {
            clearLogbackMarkers();
        }
    }
}
