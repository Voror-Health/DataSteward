package org.voror.datasteward.endpoints;

import com.codahale.metrics.annotation.Timed;
import io.swagger.v3.oas.annotations.Operation;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Context;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.voror.common.web.AbstractEndpoint;
import org.voror.datasteward.dal.DataSharingSummaryDal;

/**
 * REST API for Data Sharing Summaries ({@code /api/dataSharingSummary}). Ported from the
 * legacy DSM {@code DataSharingSummaryEndpoint}. Standalone entity (no {@code master_mapping}
 * relationships). Writes are a later increment.
 */
@Path("/dataSharingSummary")
public final class DataSharingSummaryEndpoint extends AbstractEndpoint {

    private final DataSharingSummaryDal summaryDal = new DataSharingSummaryDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DataSharingSummaryEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get a data sharing summary by uuid, or list all")
    public Response getSummary(@Context SecurityContext sc,
                               @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            if (uuid != null) {
                return summaryDal.getSummary(uuid)
                        .map(s -> Response.ok(s).build())
                        .orElse(Response.status(Response.Status.NOT_FOUND).build());
            }
            return Response.ok(summaryDal.getAllSummaries()).build();
        } finally {
            clearLogbackMarkers();
        }
    }
}
