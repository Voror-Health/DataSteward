package org.voror.datasteward.endpoints;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.voror.common.auth.AuthException;
import org.voror.common.auth.CasdoorAuthConfig;
import org.voror.common.auth.CasdoorClient;
import org.voror.common.auth.OAuthToken;
import org.voror.common.config.ConfigManager;
import org.voror.datasteward.dal.DataStewardDb;

import java.sql.Connection;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Public, unauthenticated system endpoints used for liveness checks and to
 * confirm the DataSteward API is wired and booting correctly.
 *
 * <p>Reachable at {@code /public/system/*} through a separate Jersey servlet that registers this class only
 * (see web.xml; the data resources are not reachable there, see PublicPathTest), because {@code CasdoorAuthenticatorValve}'s public/protected split is a
 * hardcoded path-prefix check ("/api/", "/machine-api/" are always challenged, regardless
 * of web.xml security-constraints), so anything meant to work without a bearer token —
 * e.g. {@code /auth-config}, fetched by the SPA before it holds a token — must live
 * outside {@code /api/}. It also still resolves under {@code /api/system/*}, but calls
 * there are challenged like any other {@code /api/*} path.</p>
 */
@Path("/system")
public class SystemEndpoint {

    private static final Logger log = LoggerFactory.getLogger(SystemEndpoint.class);

    /**
     * Public client-side OIDC config for the SPA's Casdoor login flow, sourced from the
     * same config-DB {@code auth} row (app_id=datasteward) that {@code CasdoorAuthenticatorValve}
     * reads — so the SPA never needs a separately-maintained static {@code casdoor.json}.
     * Only the fields a public OAuth client needs are exposed; {@code client-secret} is
     * deliberately omitted.
     */
    @GET
    @Path("/auth-config")
    @Produces(MediaType.APPLICATION_JSON)
    public Response authConfig() {
        JsonNode auth = ConfigManager.getInstance().getPropertyAsJson("auth");
        if (auth == null) {
            log.error("No 'auth' config found for app_id=datasteward — SPA login will fail "
                    + "until it is configured (see deploy/config-seed.sql).");
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(Map.of("error", "auth config not configured")).build();
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("endpoint", auth.path("casdoor-endpoint").asText(""));
        body.put("organization", auth.path("org-name").asText(""));
        body.put("application", auth.path("app-name").asText(""));
        body.put("clientId", auth.path("client-id").asText(""));
        return Response.ok(body).build();
    }

    /** Request body for {@link #authToken}. */
    public record TokenRequest(String grantType, String code, String redirectUri, String refreshToken) {}

    private static volatile CasdoorClient casdoorClient;

    private CasdoorClient casdoorClient() {
        CasdoorClient client = casdoorClient;
        if (client == null) {
            synchronized (SystemEndpoint.class) {
                client = casdoorClient;
                if (client == null) {
                    JsonNode auth = ConfigManager.getInstance().getPropertyAsJson("auth");
                    if (auth == null) {
                        throw new IllegalStateException("No 'auth' config found for app_id=datasteward");
                    }
                    client = casdoorClient = new CasdoorClient(new CasdoorAuthConfig(
                            auth.path("casdoor-endpoint").asText(""),
                            auth.path("org-name").asText(""),
                            auth.path("app-name").asText(""),
                            auth.path("client-id").asText(""),
                            auth.path("client-secret").asText("")));
                }
            }
        }
        return client;
    }

    /**
     * Server-side OAuth code/refresh-token exchange for the SPA's login flow. The SPA
     * never holds {@code client-secret} — it only sees this endpoint and the resulting
     * access/refresh tokens, keeping the secret out of the browser even though this
     * Casdoor application is a confidential (not public/PKCE) client.
     */
    @POST
    @Path("/auth-token")
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    public Response authToken(TokenRequest req) {
        JsonNode auth = ConfigManager.getInstance().getPropertyAsJson("auth");
        if (auth == null) {
            return Response.status(Response.Status.SERVICE_UNAVAILABLE)
                    .entity(Map.of("error", "auth config not configured")).build();
        }
        String clientId = auth.path("client-id").asText("");
        String clientSecret = auth.path("client-secret").asText("");

        try {
            OAuthToken token;
            if ("refresh_token".equals(req.grantType())) {
                token = casdoorClient().refreshToken(req.refreshToken(), clientId, clientSecret);
            } else if ("authorization_code".equals(req.grantType())) {
                token = casdoorClient().exchangeAuthorizationCode(req.code(), req.redirectUri(), clientId, clientSecret);
            } else {
                return Response.status(Response.Status.BAD_REQUEST)
                        .entity(Map.of("error", "unsupported grantType: " + req.grantType())).build();
            }

            Map<String, Object> body = new LinkedHashMap<>();
            body.put("access_token", token.accessToken());
            body.put("refresh_token", token.refreshToken());
            body.put("expires_in", token.expiresIn());
            body.put("token_type", token.tokenType());
            return Response.ok(body).build();
        } catch (AuthException e) {
            log.warn("Casdoor token exchange failed (grantType={}): {}", req.grantType(), e.getMessage());
            return Response.status(e.getErrorCode().httpStatus())
                    .entity(Map.of("error", e.getMessage())).build();
        }
    }

    @GET
    @Path("/health")
    @Produces(MediaType.APPLICATION_JSON)
    public Response health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("status", "UP");            // liveness — the WAR is serving requests
        body.put("service", "vhp-datasteward");
        body.put("database", databaseStatus()); // readiness — MySQL reachable?
        body.put("time", Instant.now().toString());
        return Response.ok(body).build();
    }

    /** Lightweight readiness probe for the DataSteward MySQL pool. */
    private String databaseStatus() {
        if (!DataStewardDb.isReady()) {
            return "NOT_CONFIGURED";
        }
        try (Connection c = DataStewardDb.getConnection()) {
            return c.isValid(2) ? "UP" : "DOWN";
        } catch (Exception e) {
            return "DOWN";
        }
    }

    @GET
    @Path("/version")
    @Produces(MediaType.APPLICATION_JSON)
    public Response version() {
        Package pkg = getClass().getPackage();
        String version = pkg != null && pkg.getImplementationVersion() != null
                ? pkg.getImplementationVersion()
                : "1.0-SNAPSHOT";

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", "vhp-datasteward");
        body.put("version", version);
        body.put("description", "Merged Data Sharing Manager + User Manager (Java 21 / Tomcat 11 / Casdoor / MySQL 8.4)");
        return Response.ok(body).build();
    }
}
