package org.voror.datasteward.web;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.dal.DataStewardDb;
import org.voror.datasteward.dal.H2DataSteward;

import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.sql.Connection;

import static org.junit.jupiter.api.Assertions.*;
import static org.voror.datasteward.web.EmbeddedServer.request;
import static org.voror.datasteward.web.EmbeddedServer.send;

/**
 * The Jersey servlet is also mapped at {@code /public/*} so the SPA can reach {@code /public/system/auth-config} and
 * {@code /auth-token} before it has a token, and the Casdoor valve lets {@code /public/} through unauthenticated. These
 * tests deploy the real web.xml on an embedded Tomcat 11 and check that only {@code SystemEndpoint} answers there:
 * every other resource must be refused (404) without a token, while {@code /api/} still works for a signed-in user.
 */
@Timeout(120)
class PublicPathTest {

    private static final String ORG = "00000000-0000-0000-0000-0000000000aa";
    private static final String SECRET_NAME = "Practice visible only to signed-in users";

    @BeforeAll
    static void start() throws Exception {
        EmbeddedServer.base();
        H2DataSteward.install();
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update("INSERT INTO organisation (uuid, name, ods_code, is_service, type, active)"
                    + " VALUES (?, ?, 'P1', 0, 1, 1)", ORG, SECRET_NAME);
        }
    }

    @AfterAll
    static void stop() {
        H2DataSteward.uninstall();
    }

    private static HttpResponse<String> get(String path) throws Exception {
        return send(request(path, null, null).GET().build());
    }

    // ------------------------------------------------------------ what must stay public

    @Test
    void healthIsPublic() throws Exception {
        HttpResponse<String> r = get("/public/system/health");
        assertEquals(200, r.statusCode(), r.body());
        assertTrue(r.body().contains("vhp-datasteward"));
    }

    @Test
    void versionIsPublic() throws Exception {
        assertEquals(200, get("/public/system/version").statusCode());
    }

    @Test
    void loginCallsAreStillRouted() throws Exception {
        // No config DB / Casdoor here, so they can't succeed; what matters is they reach SystemEndpoint, not a 404.
        assertNotEquals(404, get("/public/system/auth-config").statusCode());
        HttpResponse<String> token = send(request("/public/system/auth-token", null, null)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"grantType\":\"authorization_code\",\"code\":\"x\"}"))
                .build());
        assertNotEquals(404, token.statusCode(), token.body());
    }

    // ------------------------------------------------------------ what must not be

    @Test
    void organisationIsNotReadableWithoutAToken() throws Exception {
        HttpResponse<String> r = get("/public/organisation?uuid=" + ORG);
        assertEquals(404, r.statusCode(), r.body());
        assertFalse(r.body().contains(SECRET_NAME));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/public/organisation?searchData=",
            "/public/organisation/searchCount",
            "/public/organisation/hasDPA?organisationId=P1",
            "/public/region",
            "/public/dpa",
            "/public/dsa",
            "/public/project",
            "/public/cohort",
            "/public/dataset",
            "/public/application.wadl",
            "/public/System/health",
    })
    void otherResourcesAre404UnderPublic(String path) throws Exception {
        HttpResponse<String> r = get(path);
        assertEquals(404, r.statusCode(), path + " -> " + r.body());
    }

    @Test
    void writesAre404UnderPublic() throws Exception {
        HttpResponse<String> post = send(request("/public/region", null, null)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"anonymous region\"}")).build());
        assertEquals(404, post.statusCode(), post.body());
        HttpResponse<String> delete = send(request("/public/organisation?uuids=" + ORG, null, null).DELETE().build());
        assertEquals(404, delete.statusCode(), delete.body());
        assertEquals(200, send(request("/api/organisation?uuid=" + ORG, "reader", "vhp_ui_user").GET().build())
                .statusCode(), "organisation still there");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "/public/system/%2E%2E/organisation?uuid=" + ORG,
            "/public/system/../organisation?uuid=" + ORG,
            "/public/system;x=1/../organisation?uuid=" + ORG,
            "/public//organisation?uuid=" + ORG,
            "/public/./organisation?uuid=" + ORG,
    })
    void pathTricksDoNotReachOtherResources(String path) throws Exception {
        HttpResponse<String> r = get(path);
        assertNotEquals(200, r.statusCode(), path + " -> " + r.body());
        assertFalse(r.body().contains(SECRET_NAME), path);
    }

    // ------------------------------------------------------------ the protected paths are unchanged

    @Test
    void apiNeedsATokenAndWorksWithOne() throws Exception {
        assertEquals(401, get("/api/organisation?uuid=" + ORG).statusCode());
        HttpResponse<String> r = send(request("/api/organisation?uuid=" + ORG, "reader", "vhp_ui_user").GET().build());
        assertEquals(200, r.statusCode(), r.body());
        assertTrue(r.body().contains(SECRET_NAME));
    }

    @Test
    void systemEndpointAlsoAnswersUnderApi() throws Exception {
        assertEquals(200, send(request("/api/system/health", "reader", "vhp_ui_user").GET().build()).statusCode());
    }
}
