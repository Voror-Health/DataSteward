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
import org.voror.datasteward.dal.ExtractTechnicalDetailsDal;

/**
 * REST API for extract technical details ({@code /api/extractTechnicalDetails}). Ported from
 * the legacy DSM {@code ExtractTechnicalDetailsEndpoint}. Returns a single record by uuid.
 * Writes are a later increment.
 */
@Path("/extractTechnicalDetails")
public final class ExtractTechnicalDetailsEndpoint extends AbstractEndpoint {

    private final ExtractTechnicalDetailsDal detailsDal = new ExtractTechnicalDetailsDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.ExtractTechnicalDetailsEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get extract technical details by uuid")
    public Response getExtractTechnicalDetails(@Context SecurityContext sc,
                                               @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return detailsDal.getExtractTechnicalDetails(uuid)
                    .map(d -> Response.ok(d).build())
                    .orElse(Response.status(Response.Status.NOT_FOUND).build());
        } finally {
            clearLogbackMarkers();
        }
    }
}
