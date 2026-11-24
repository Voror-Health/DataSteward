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
import org.voror.datasteward.json.JsonDSA;
import org.voror.datasteward.dal.DataSetDal;
import org.voror.datasteward.dal.DocumentationDal;
import org.voror.datasteward.dal.DsaDal;
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.dal.OrganisationDal;
import org.voror.datasteward.dal.ProjectDal;
import org.voror.datasteward.dal.PurposeDal;
import org.voror.datasteward.dal.RegionDal;
import org.voror.datasteward.enums.MapType;

import java.util.List;

/**
 * REST API for Data Sharing Agreements ({@code /api/dsa}). Ported from the legacy DSM
 * {@code DsaEndpoint} + {@code DsaLogic}.
 *
 * <p>Reads are open to signed-in users. Every write (create/update, delete, relationships incl.
 * purposes/benefits/documents, addDocument) is admin-only as legacy {@code @RequiresAdmin}, and audited
 * ({@link Audit}). Not ported: the map markers and {@code checkOrganisationIsPartOfAgreement} (no caller).</p>
 */
@Path("/dsa")
public final class DsaEndpoint extends AbstractEndpoint {

    private final DsaDal dsaDal = new DsaDal();
    private final RegionDal regionDal = new RegionDal();
    private final OrganisationDal organisationDal = new OrganisationDal();
    private final PurposeDal purposeDal = new PurposeDal();
    private final CohortDal cohortDal = new CohortDal();
    private final DataSetDal dataSetDal = new DataSetDal();
    private final ProjectDal projectDal = new ProjectDal();
    private final DocumentationDal documentationDal = new DocumentationDal();
    private final MasterMappingDal masterMappingDal = new MasterMappingDal();

    private List<String> children(String uuid, MapType childType) throws Exception {
        return masterMappingDal.getChildMappings(uuid, MapType.DATASHARINGAGREEMENT.getMapType(), childType.getMapType());
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.Post")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Create a data sharing agreement (no uuid, 201 + new uuid) or replace an existing one's core fields "
            + "(uuid set, 200 + uuid; 404 if unknown). Relationships are not changed.")
    public Response postDsa(@Context SecurityContext sc, JsonDSA dsa) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (dsa.getName() == null || dsa.getName().isBlank()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("DSA name is required").build();
            }
            if (dsa.getDsaStatusId() == null) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("DSA status is required").build();
            }
            if (dsa.getUuid() == null || dsa.getUuid().isBlank()) {
                dsa.setUuid(null);
            }
            return Writes.save(sc, Audit.ItemType.DSA, dsa.getUuid(), dsaDal::getDSA,
                    () -> dsaDal.saveDsa(dsa), () -> dsaDal.updateDsa(dsa));
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.Delete")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete data sharing agreements (and their purposes, benefits and documents) with their links")
    public Response deleteDsas(@Context SecurityContext sc, @QueryParam("uuids") List<String> uuids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Writes.delete(sc, Audit.ItemType.DSA, "data_sharing_agreement", uuids, dsaDal::getDSA);
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.AddDocument")
    @Path("/addDocument")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Attach an uploaded document (filename, title, base64 fileData) to the DSA. Returns the document uuid.")
    public Response addDocument(@Context SecurityContext sc, @QueryParam("uuid") String uuid, JsonDocumentation document)
            throws Exception {
        super.setLogbackMarkers(sc);
        try {
            String error = Writes.checkDocument(document);
            if (error != null) {
                return Writes.badRequest(error);
            }
            Response r = Writes.mappings(sc, Audit.ItemType.DSA, uuid, dsaDal::getDSA,
                    w -> w.addDocument(uuid, MapType.DATASHARINGAGREEMENT, document));
            return r.getStatus() == 200 ? Response.ok(document.getUuid()).build() : r;
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get a DSA by uuid, search by name/description, or list all")
    public Response getDsa(@Context SecurityContext sc,
                           @QueryParam("uuid") String uuid,
                           @QueryParam("searchData") String searchData) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuid != null) {
                return dsaDal.getDSA(uuid)
                        .map(d -> Response.ok(d).build())
                        .orElse(Response.status(Response.Status.NOT_FOUND).build());
            }
            if (searchData != null) {
                return Response.ok(dsaDal.search(searchData)).build();
            }
            return Response.ok(dsaDal.getAllDSAs()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetRegions")
    @Path("/regions")
    @Operation(summary = "Regions linked to the DSA")
    public Response getRegions(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> regionUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.DATASHARINGAGREEMENT.getMapType(), MapType.REGION.getMapType());
            return Response.ok(regionDal.getRegionsFromList(regionUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetPublishers")
    @Path("/publishers")
    @Operation(summary = "Publisher organisations linked to the DSA")
    public Response getPublishers(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> orgUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.DATASHARINGAGREEMENT.getMapType(), MapType.PUBLISHER.getMapType());
            return Response.ok(organisationDal.getOrganisationsFromList(orgUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetSubscribers")
    @Path("/subscribers")
    @Operation(summary = "Subscriber organisations linked to the DSA")
    public Response getSubscribers(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> orgUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.DATASHARINGAGREEMENT.getMapType(), MapType.SUBSCRIBER.getMapType());
            return Response.ok(organisationDal.getOrganisationsFromList(orgUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetPurposes")
    @Path("/purposes")
    @Operation(summary = "Purposes of the DSA")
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
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetBenefits")
    @Path("/benefits")
    @Operation(summary = "Benefits of the DSA")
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
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetCohorts")
    @Path("/cohorts")
    @Operation(summary = "Cohorts linked to the DSA")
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
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetDataSets")
    @Path("/dataSets")
    @Operation(summary = "Datasets linked to the DSA")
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
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetProjects")
    @Path("/projects")
    @Operation(summary = "Projects linked to the DSA")
    public Response getProjects(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(projectDal.getProjectsFromList(children(uuid, MapType.PROJECT))).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.GetDocuments")
    @Path("/documents")
    @Operation(summary = "Documents attached to the DSA")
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
    @Timed(absolute = true, name = "DataSteward.DsaEndpoint.UpdateMappings")
    @Path("/updateMappings")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Set the DSA's regions, publishers, subscribers, projects, cohorts, data sets, purposes, benefits "
            + "and documents (each list sent replaces that relationship; lists left out are unchanged). Core fields are not changed.")
    public Response updateMappings(@Context SecurityContext sc, JsonDSA dsa) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (dsa == null) {
                return Writes.badRequest("DSA uuid is required");
            }
            String error = Writes.checkPurposes("Purposes", dsa.getPurposes());
            if (error == null) {
                error = Writes.checkPurposes("Benefits", dsa.getBenefits());
            }
            if (error == null) {
                error = Writes.checkDocuments(dsa.getDocumentations());
            }
            if (error != null) {
                return Writes.badRequest(error);
            }
            String uuid = dsa.getUuid();
            MapType me = MapType.DATASHARINGAGREEMENT;
            return Writes.mappings(sc, Audit.ItemType.DSA, uuid, dsaDal::getDSA, w -> {
                w.parents("Regions", uuid, me, MapType.REGION, dsa.getRegions());
                w.children("Publishers", uuid, me, MapType.PUBLISHER, dsa.getPublishers());
                w.children("Subscribers", uuid, me, MapType.SUBSCRIBER, dsa.getSubscribers());
                w.children("Projects", uuid, me, MapType.PROJECT, dsa.getProjects());
                w.children("Cohorts", uuid, me, MapType.COHORT, dsa.getCohorts());
                w.children("Data sets", uuid, me, MapType.DATASET, dsa.getDataSets());
                w.purposes("Purposes", uuid, me, MapType.PURPOSE, dsa.getPurposes());
                w.purposes("Benefits", uuid, me, MapType.BENEFIT, dsa.getBenefits());
                w.documents(uuid, me, dsa.getDocumentations());
            });
        } finally {
            clearLogbackMarkers();
        }
    }
}
