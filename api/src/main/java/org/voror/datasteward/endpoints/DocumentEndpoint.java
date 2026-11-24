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
import org.voror.datasteward.dal.DocumentationDal;

/**
 * REST API for documents ({@code /api/document}). Ported from the legacy DSM
 * {@code DocumentEndpoint}. Returns a single document (with base64 {@code fileData}).
 * Upload/write is a later increment.
 */
@Path("/document")
public final class DocumentEndpoint extends AbstractEndpoint {

    private final DocumentationDal documentationDal = new DocumentationDal();

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    @Consumes(MediaType.APPLICATION_JSON)
    @Timed(absolute = true, name = "DataSteward.DocumentEndpoint.Get")
    @Path("/")
    @Operation(summary = "Get a document by uuid")
    public Response getDocument(@Context SecurityContext sc,
                               @QueryParam("uuid") String uuid) throws Exception {
        super.setLogbackMarkers(sc);
        try {
            return documentationDal.getDocument(uuid)
                    .map(d -> Response.ok(d).build())
                    .orElse(Response.status(Response.Status.NOT_FOUND).build());
        } finally {
            clearLogbackMarkers();
        }
    }
}
