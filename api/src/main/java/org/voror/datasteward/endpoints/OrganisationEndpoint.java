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
import org.voror.common.db.SqlExecutor;
import org.voror.common.web.AbstractEndpoint;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.voror.datasteward.audit.Audit;
import org.voror.datasteward.dal.AddressDal;
import org.voror.datasteward.dal.DataStewardDb;
import org.voror.datasteward.dal.DpaDal;
import org.voror.datasteward.dal.DsaDal;
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.dal.OrganisationDal;
import org.voror.datasteward.dal.ProjectDal;
import org.voror.datasteward.dal.RegionDal;
import org.voror.datasteward.enums.MapType;
import org.voror.datasteward.json.JsonOrganisation;
import org.voror.datasteward.json.JsonProject;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * REST API for DSM organisations and services ({@code /api/organisation}). Ported from the
 * legacy DSM {@code OrganisationEndpoint} + {@code OrganisationLogic} (Jakarta/Jersey 3,
 * Swagger v3, raw-SQL DAL).
 */
@Path("/organisation")
public final class OrganisationEndpoint extends AbstractEndpoint {

    private final OrganisationDal organisationDal = new OrganisationDal();
    private final AddressDal addressDal = new AddressDal();
    private final RegionDal regionDal = new RegionDal();
    private final DsaDal dsaDal = new DsaDal();
    private final DpaDal dpaDal = new DpaDal();
    private final ProjectDal projectDal = new ProjectDal();
    private final MasterMappingDal masterMappingDal = new MasterMappingDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get a single organisation by uuid, or search organisations/services")
    public Response getOrganisation(@Context SecurityContext sc,
                                    @QueryParam("uuid") String uuid,
                                    @QueryParam("searchData") String searchData,
                                    @QueryParam("searchType") String searchType,
                                    @QueryParam("organisationType") byte organisationType,
                                    @QueryParam("pageNumber") Integer pageNumber,
                                    @QueryParam("pageSize") Integer pageSize,
                                    @QueryParam("orderColumn") String orderColumn,
                                    @QueryParam("descending") boolean descending) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuid != null) {
                return organisationDal.getOrganisation(uuid)
                        .map(o -> Response.ok(o).build())
                        .orElse(Response.status(Response.Status.NOT_FOUND).build());
            }
            boolean searchServices = "services".equalsIgnoreCase(searchType);
            List<JsonOrganisation> results = organisationDal.searchOrganisations(
                    searchData, searchServices, pageNumber, pageSize, orderColumn, descending);
            return Response.ok(results).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.SearchCount")
    @Path("/searchCount")
    @Operation(summary = "Row count for the same filter as GET / — powers the frontend's lazy-loaded totalRecords")
    public Response searchCount(@Context SecurityContext sc,
                                @QueryParam("expression") String expression,
                                @QueryParam("searchType") String searchType) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            boolean searchServices = "services".equalsIgnoreCase(searchType);
            return Response.ok(organisationDal.searchCount(expression, searchServices)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetByOds")
    @Path("/organisationsByOds")
    @Operation(summary = "Get organisations for a list of ODS codes")
    public Response getOrganisationsByOds(@Context SecurityContext sc,
                                          @QueryParam("odsCodes") List<String> odsCodes) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(organisationDal.getOrganisationsFromOdsList(odsCodes)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetAddresses")
    @Path("/addresses")
    @Operation(summary = "Addresses for an organisation")
    public Response getAddressesForOrganisation(@Context SecurityContext sc,
                                                @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(addressDal.getAddressesForOrganisation(uuid)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetRegions")
    @Path("/regions")
    @Operation(summary = "Regions the organisation belongs to")
    public Response getRegionsForOrganisation(@Context SecurityContext sc,
                                              @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> regionUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.ORGANISATION.getMapType(), MapType.REGION.getMapType());
            return Response.ok(regionDal.getRegionsFromList(regionUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetParentOrgs")
    @Path("/parentOrganisations")
    @Operation(summary = "Parent organisations of the given organisation or service")
    public Response getParentOrganisations(@Context SecurityContext sc,
                                           @QueryParam("uuid") String uuid,
                                           @QueryParam("isService") String isService) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            short childType = "1".equals(isService)
                    ? MapType.SERVICE.getMapType() : MapType.ORGANISATION.getMapType();
            List<String> parentUuids = masterMappingDal.getParentMappings(
                    uuid, childType, MapType.ORGANISATION.getMapType());
            return Response.ok(organisationDal.getOrganisationsFromList(parentUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetChildOrgs")
    @Path("/childOrganisations")
    @Operation(summary = "Child organisations of the given organisation")
    public Response getChildOrganisations(@Context SecurityContext sc,
                                          @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> childUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.ORGANISATION.getMapType(), MapType.ORGANISATION.getMapType());
            return Response.ok(organisationDal.getOrganisationsFromList(childUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetServices")
    @Path("/services")
    @Operation(summary = "Services belonging to the given organisation")
    public Response getServicesForOrganisation(@Context SecurityContext sc,
                                               @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> serviceUuids = masterMappingDal.getChildMappings(
                    uuid, MapType.ORGANISATION.getMapType(), MapType.SERVICE.getMapType());
            return Response.ok(organisationDal.getOrganisationsFromList(serviceUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetByType")
    @Path("/organisationByType")
    @Operation(summary = "List organisations of a given type")
    public Response getOrganisationsByType(@Context SecurityContext sc,
                                           @QueryParam("type") byte type) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(organisationDal.getOrganisationsByType(type)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetTypes")
    @Path("/organisationTypes")
    @Operation(summary = "List the organisation-type lookup values")
    public Response getOrganisationTypes(@Context SecurityContext sc) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return Response.ok(organisationDal.getOrganisationTypes()).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetDpasPublishing")
    @Path("/dpasPublishing")
    @Operation(summary = "DPAs this organisation publishes into")
    public Response getDpasPublishing(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> dpaUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.PUBLISHER.getMapType(), MapType.DATAPROCESSINGAGREEMENT.getMapType());
            return Response.ok(dpaDal.getDPAsFromList(dpaUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetDsasPublishing")
    @Path("/dsasPublishing")
    @Operation(summary = "DSAs this organisation publishes into")
    public Response getDsasPublishing(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> dsaUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.PUBLISHER.getMapType(), MapType.DATASHARINGAGREEMENT.getMapType());
            return Response.ok(dsaDal.getDSAsFromList(dsaUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetDsasSubscribing")
    @Path("/dsasSubscribing")
    @Operation(summary = "DSAs this organisation subscribes to")
    public Response getDsasSubscribing(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> dsaUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.SUBSCRIBER.getMapType(), MapType.DATASHARINGAGREEMENT.getMapType());
            return Response.ok(dsaDal.getDSAsFromList(dsaUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.GetProjectsPublishing")
    @Path("/projectsPublishing")
    @Operation(summary = "Projects this organisation publishes to")
    public Response getProjectsPublishing(@Context SecurityContext sc, @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            List<String> projectUuids = masterMappingDal.getParentMappings(
                    uuid, MapType.PUBLISHER.getMapType(), MapType.PROJECT.getMapType());
            return Response.ok(projectDal.getProjectsFromList(projectUuids)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    /**
     * Machine call for the Queue Reader's protocol step (RunDataDistributionProtocols ->
     * SubscriberHelper -> ProjectCache.getValidDistributionProjectsForPublisher): the distribution
     * projects a publisher's data currently goes to. Each project's {@code configName} is the subscriber
     * config the exchange is sent on to. Same lookup and filter as the legacy DSM
     * {@code RdbmsCoreProjectDal.getValidDistributionProjectsForPublisher}: the first organisation with
     * exactly this ODS code (no parent_child normalisation), its PUBLISHER -> PROJECT mappings, then
     * {@link ProjectDal#isValidDistributionProject}. 404 when no organisation has the ODS code (the
     * legacy method returned null).
     */
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.DistributionProjects")
    @Path("/distributionProjects")
    @Operation(summary = "Valid distribution projects (with subscriber config names) for a publisher ODS code")
    public Response getDistributionProjects(@Context SecurityContext sc, @QueryParam("odsCode") String odsCode) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (odsCode == null || odsCode.isBlank()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("odsCode parameter is required").build();
            }
            JsonOrganisation org = organisationDal.getOrganisationFromOdsCode(odsCode).orElse(null);
            if (org == null) {
                return Response.status(Response.Status.NOT_FOUND)
                        .entity("No organisation with ODS code " + odsCode).build();
            }
            LocalDate today = LocalDate.now(ZoneId.systemDefault());
            List<JsonProject> valid = projectDal.getProjectsForPublisher(org.getUuid(),
                            MapType.PUBLISHER.getMapType(), MapType.PROJECT.getMapType())
                    .stream()
                    .filter(p -> ProjectDal.isValidDistributionProject(p, today))
                    .toList();
            return Response.ok(valid).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @GET
    @Produces(MediaType.TEXT_PLAIN)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.HasDPA")
    @Path("/hasDPA")
    @Operation(summary = "Check if an organisation has an active, valid DPA (returns plain true/false)")
    public Response hasDPA(@Context SecurityContext sc, @QueryParam("organisationId") String organisationId) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (organisationId == null || organisationId.isBlank()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("organisationId parameter is required").build();
            }
            boolean hasDpa = checkOrganisationHasDPA(organisationId);
            return Response.ok(String.valueOf(hasDpa)).build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.Post")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Create an organisation (no uuid, 201 + new uuid) or replace an existing one's core fields "
            + "(uuid set, 200 + uuid; 404 if unknown). Addresses and relationships are not changed.")
    public Response postOrganisation(@Context SecurityContext sc, JsonOrganisation org) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (org == null || org.getName() == null || org.getName().isBlank()) {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity("Organisation name is required").build();
            }
            if (org.getUuid() == null || org.getUuid().isBlank()) {
                org.setUuid(null);
            }
            Audit.ItemType type = "1".equals(org.getIsService()) ? Audit.ItemType.SERVICE : Audit.ItemType.ORGANISATION;
            return Writes.save(sc, type, org.getUuid(), organisationDal::getOrganisation,
                    () -> organisationDal.saveOrganisation(org), () -> organisationDal.updateOrganisation(org));
        } finally {
            clearLogbackMarkers();
        }
    }

    @DELETE
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.Delete")
    @Path("/")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Permanently delete organisations by UUID, with their addresses and relationship mappings")
    public Response deleteOrganisations(@Context SecurityContext sc,
                                        @QueryParam("uuids") List<String> uuids) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuids == null || uuids.isEmpty() || uuids.stream().anyMatch(u -> u == null || u.isBlank())) {
                return Response.status(Response.Status.BAD_REQUEST).entity("uuids parameter is required").build();
            }
            List<JsonOrganisation> before = organisationDal.getOrganisationsFromList(uuids);
            organisationDal.deleteOrganisations(uuids);
            for (JsonOrganisation org : before) {
                Audit.ItemType type = "1".equals(org.getIsService()) ? Audit.ItemType.SERVICE : Audit.ItemType.ORGANISATION;
                ObjectNode audit = Audit.start(Audit.Action.DELETE, type, org.getUuid(), org.getName());
                Audit.snapshot(audit, org);
                Audit.record(sc, Audit.Action.DELETE, type, audit);
            }
            return Response.ok().build();
        } finally {
            clearLogbackMarkers();
        }
    }

    @POST
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.OrganisationEndpoint.UpdateMappings")
    @Path("/updateMappings")
    @RequiresAdmin({AdminRoles.UI_ADMIN, AdminRoles.DATASTEWARD_ADMIN})
    @Operation(summary = "Update organisation relationships (regions, parent/child orgs, services, DPA/DSA publishing/subscribing)")
    public Response updateMappings(@Context SecurityContext sc, JsonOrganisation org) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            String uuid = org.getUuid();
            boolean service = "1".equals(org.getIsService());
            MapType me = service ? MapType.SERVICE : MapType.ORGANISATION;
            return Writes.mappings(sc, service ? Audit.ItemType.SERVICE : Audit.ItemType.ORGANISATION, uuid,
                    organisationDal::getOrganisation, w -> {
                w.parents("Regions", uuid, me, MapType.REGION, org.getRegions());
                w.parents("Parent organisations", uuid, me, MapType.ORGANISATION, org.getParentOrganisations());
                w.children("Child organisations", uuid, me, MapType.ORGANISATION, org.getChildOrganisations());
                w.children("Services", uuid, me, MapType.SERVICE, org.getServices());
                w.parents("Processing agreements publishing", uuid, MapType.PUBLISHER, MapType.DATAPROCESSINGAGREEMENT, org.getDpaPublishing());
                w.parents("Sharing agreements publishing", uuid, MapType.PUBLISHER, MapType.DATASHARINGAGREEMENT, org.getDsaPublishing());
                w.parents("Sharing agreements subscribing", uuid, MapType.SUBSCRIBER, MapType.DATASHARINGAGREEMENT, org.getDsaSubscribing());
            });
        } finally {
            clearLogbackMarkers();
        }
    }

    /**
     * Checks whether an organisation has an active, valid Data Processing Agreement.
     * Accepts either an ODS code or a UUID. Strips curly braces and resolves parent-child
     * identifiers (e.g. "YDDH3_09A" -> "YDDH3").
     */
    private boolean checkOrganisationHasDPA(String organisationId) throws SQLException {
        String normalised = normaliseOrgIdentifier(organisationId);
        String sql =
            "SELECT 1 FROM organisation o " +
            "JOIN master_mapping mm ON o.uuid = mm.child_uuid AND mm.child_map_type_id = ? " +
            "JOIN data_processing_agreement dpa ON mm.parent_uuid = dpa.uuid AND mm.parent_map_type_id = ? " +
            "WHERE (o.ods_code = ? OR o.uuid = ?) " +
            // Same rules as legacy RdbmsCoreDataProcessingAgreementDal.getDataProcessingAgreementsForOrganisation:
            // the organisation's own active flag is not checked, and dates are compared as dates so a DPA is
            // still valid on its end date.
            "AND dpa.dsa_status_id = ? " +
            "AND (dpa.start_date IS NULL OR dpa.start_date <= CURRENT_DATE) " +
            "AND (dpa.end_date IS NULL OR dpa.end_date >= CURRENT_DATE) " +
            "LIMIT 1";

        short orgType = MapType.PUBLISHER.getMapType();
        short dpaType = MapType.DATAPROCESSINGAGREEMENT.getMapType();
        int activeStatus = 0;

        try (Connection c = DataStewardDb.getConnection()) {
            List<Integer> results = new SqlExecutor(c).query(
                sql, rs -> rs.getInt(1), orgType, dpaType, normalised, normalised, activeStatus);
            return !results.isEmpty();
        }
    }

    private String normaliseOrgIdentifier(String orgIdentifier) {
        String normalised = orgIdentifier.replaceAll("[{}]", "");
        int underscore = normalised.indexOf('_');
        if (underscore != -1) {
            normalised = normalised.substring(0, underscore);
        }
        return normalised;
    }
}