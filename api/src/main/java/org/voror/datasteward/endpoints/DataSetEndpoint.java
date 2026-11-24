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
import org.voror.datasteward.json.JsonDataSet;
import org.voror.common.auth.RequiresAdmin;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.DataSetDal;
import org.voror.datasteward.dal.DpaDal;
import org.voror.datasteward.dal.DsaDal;
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.dal.ProjectDal;
import org.voror.datasteward.dal.RegionDal;
import org.voror.datasteward.enums.MapType;

import java.util.List;

/**
 * REST API for datasets ({@code /api/dataSet}). Ported from the legacy DSM {@code DataSetEndpoint}.
 * Read paths + relationship sub-resources (a dataset's parent DSAs/DPAs/projects/regions).
 * Writes (create/update, relationships, delete) are admin-only as legacy and audited ({@link Audit}).
 */
@Path("/dataSet")
public final class DataSetEndpoint extends AbstractEndpoint {

    private final DataSetDal dataSetDal = new DataSetDal();
    private final DsaDal dsaDal = new DsaDal();
    private final DpaDal dpaDal = new DpaDal();
    private final ProjectDal projectDal = new ProjectDal();
    private final RegionDal regionDal = new RegionDal();
    private final MasterMappingDal masterMappingDal = new MasterMappingDal();

    private List<String> parents(String uuid, MapType parentType) throws Exception {
        return masterMappingDal.getParentMappings(uuid, MapType.DATASET.getMapType(), parentType.getMapType());
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DataSetEndpoint.Post")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Create a data set (no uuid, 201 + new uuid) or replace an existing one's own fields "
            + "(uuid set, 200 + uuid; 404 if unknown). Relationships are not changed.")
    public Response postDataSet(@Context SecurityContext sc, JsonDataSet item) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (item == null || item.getName() == null || item.getName().isBlank()) {
                return Writes.badRequest("Data set name is required");
            }
            if (item.getName().trim().length() > 100) {
                return Writes.badRequest("Data set name can be at most 100 characters");
            }
            item.setName(item.getName().trim());
            if (item.getUuid() == null || item.getUuid().isBlank()) {
                item.setUuid(null);
            }
            return Writes.save(sc, Audit.ItemType.DATASET, item.getUuid(), dataSetDal::getDataSet,
                    () -> dataSetDal.saveDataSet(item), () -> dataSetDal.updateDataSet(item));
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DataSetEndpoint.UpdateMappings")
    @Path("/updateMappings")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Set the data set's DPAs, DSAs, projects and regions (each map sent replaces that relationship; "
            + "maps left out are unchanged)")
    public Response updateMappings(@Context SecurityContext sc, JsonDataSet item) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (item == null) {
                return Writes.badRequest("Data set uuid is required");
            }
            String uuid = item.getUuid();
            MapType me = MapType.DATASET;
            return Writes.mappings(sc, Audit.ItemType.DATASET, uuid, dataSetDal::getDataSet, w -> {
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
    @Timed(absolute = true, name = "DataSteward.DataSetEndpoint.Delete")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Delete data sets with their links")
    public Response deleteDataSets(@Context SecurityContext sc, @QueryParam("uuids") List<String> uuids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Writes.delete(sc, Audit.ItemType.DATASET, "dataset", uuids, dataSetDal::getDataSet);
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DataSetEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get a dataset by uuid, search by name/description, or list all")
    public Response getDataSet(@Context SecurityContext sc,
                               @QueryParam("uuid") String uuid,
                               @QueryParam("searchData") String searchData) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuid != null) {
                return dataSetDal.getDataSet(uuid)
                        .map(d -> Response.ok(d).build())
                        .orElse(Response.status(Response.Status.NOT_FOUND).build());
            }
            if (searchData != null) {
                return Response.ok(dataSetDal.search(searchData)).build();
            }
            return Response.ok(dataSetDal.getAllDataSets()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DataSetEndpoint.GetDsas")
    @Path("/dsas")
    @Operation(summary = "Data sharing agreements this dataset belongs to")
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
    @Timed(absolute = true, name = "DataSteward.DataSetEndpoint.GetDpas")
    @Path("/dpas")
    @Operation(summary = "Data processing agreements this dataset belongs to")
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
    @Timed(absolute = true, name = "DataSteward.DataSetEndpoint.GetProjects")
    @Path("/projects")
    @Operation(summary = "Projects this dataset belongs to")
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
    @Timed(absolute = true, name = "DataSteward.DataSetEndpoint.GetRegions")
    @Path("/regions")
    @Operation(summary = "Regions this dataset belongs to")
    public Response getRegions(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(regionDal.getRegionsFromList(parents(uuid, MapType.REGION))).build();
        } finally {
            clearLogbackMarkers();
        }
    }
}
