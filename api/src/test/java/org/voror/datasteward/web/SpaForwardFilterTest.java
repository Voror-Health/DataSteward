package org.voror.datasteward.web;

import org.apache.catalina.Context;
import org.apache.catalina.Wrapper;
import org.apache.catalina.servlets.DefaultServlet;
import org.apache.catalina.startup.Tomcat;
import org.apache.tomcat.util.descriptor.web.FilterDef;
import org.apache.tomcat.util.descriptor.web.FilterMap;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Deploys a Vite-style build (relative {@code ./assets/...} URLs, as {@code base: './'} produces) under
 * {@code /vhp-datasteward} in an embedded Tomcat 11, with {@link SpaForwardFilter} mapped as in web.xml, then
 * opens nested SPA routes directly (a hard refresh) and fetches every asset the page references the way a
 * browser would resolve it.
 */
class SpaForwardFilterTest {

    private static final String CTX = "/vhp-datasteward";
    private static final String INDEX = "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n"
            + "  <script type=\"module\" crossorigin src=\"./assets/index-abc.js\"></script>\n"
            + "  <link rel=\"stylesheet\" crossorigin href=\"./assets/index-abc.css\">\n"
            + "</head>\n<body><div id=\"app\"></div></body>\n</html>\n";

    private static Tomcat tomcat;
    private static Path docBase;
    private static String root;
    private static final HttpClient http = HttpClient.newHttpClient();

    @BeforeAll
    static void start() throws Exception {
        docBase = Files.createTempDirectory("spa-docbase");
        Files.writeString(docBase.resolve("index.html"), INDEX);
        Files.createDirectories(docBase.resolve("assets"));
        Files.writeString(docBase.resolve("assets/index-abc.js"), "console.log('app');");
        Files.writeString(docBase.resolve("assets/index-abc.css"), "body{}");

        tomcat = new Tomcat();
        tomcat.setBaseDir(Files.createTempDirectory("spa-tomcat").toString());
        tomcat.setPort(0);
        Context ctx = tomcat.addContext(CTX, docBase.toString());
        ctx.addMimeMapping("js", "text/javascript");
        ctx.addMimeMapping("css", "text/css");
        ctx.addMimeMapping("html", "text/html");
        Wrapper def = Tomcat.addServlet(ctx, "default", new DefaultServlet());
        def.addInitParameter("listings", "false");
        ctx.addServletMappingDecoded("/", "default");
        ctx.addWelcomeFile("index.html");

        FilterDef fd = new FilterDef();
        fd.setFilterName("SpaForwardFilter");
        fd.setFilterClass(SpaForwardFilter.class.getName());
        ctx.addFilterDef(fd);
        FilterMap fm = new FilterMap();
        fm.setFilterName("SpaForwardFilter");
        fm.addURLPatternDecoded("/*");
        ctx.addFilterMap(fm);

        tomcat.getConnector();
        tomcat.start();
        root = "http://localhost:" + tomcat.getConnector().getLocalPort();
    }

    @AfterAll
    static void stop() throws Exception {
        if (tomcat != null) {
            tomcat.stop();
            tomcat.destroy();
        }
    }

    private static HttpResponse<String> get(String url) throws Exception {
        return http.send(HttpRequest.newBuilder(URI.create(url)).GET().build(), HttpResponse.BodyHandlers.ofString());
    }

    /** Resolves each script/stylesheet URL in the page as a browser would (honouring a {@code <base href>}). */
    private static List<URI> assetUrls(URI page, String html) {
        URI base = page;
        Matcher b = Pattern.compile("<base href=\"([^\"]*)\"").matcher(html);
        if (b.find()) {
            base = page.resolve(b.group(1));
        }
        List<URI> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?:src|href)=\"(\\./assets/[^\"]+)\"").matcher(html);
        while (m.find()) {
            out.add(base.resolve(m.group(1)));
        }
        return out;
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/home", "/organisations", "/dsa/1b2c3d4e-0000-4000-8000-000000000001",
            "/organisations/1b2c3d4e-0000-4000-8000-000000000002", "/project/x/y"})
    void deepLinkLoadsAssetsFromWebappRoot(String route) throws Exception {
        URI page = URI.create(root + CTX + route);
        HttpResponse<String> res = get(page.toString());
        assertEquals(200, res.statusCode(), route);
        assertTrue(res.headers().firstValue("Content-Type").orElse("").startsWith("text/html"), route);

        List<URI> assets = assetUrls(page, res.body());
        assertEquals(2, assets.size(), res.body());
        for (URI asset : assets) {
            assertTrue(asset.getPath().startsWith(CTX + "/assets/"), route + " -> " + asset);
            HttpResponse<String> a = get(asset.toString());
            assertEquals(200, a.statusCode(), asset.toString());
            assertFalse(a.headers().firstValue("Content-Type").orElse("").startsWith("text/html"), asset.toString());
        }
    }

    @Test
    void injectsBaseRightAfterHead() throws Exception {
        String body = get(root + CTX + "/dpa/abc").body();
        assertTrue(body.contains("<head><base href=\"" + CTX + "/\">"), body);
        assertEquals(1, body.split("<base ", -1).length - 1, "exactly one <base>");
    }

    @Test
    void backendAndStaticPathsPassThrough() {
        assertTrue(SpaForwardFilter.isBackendOrStaticAsset("/api/organisation"));
        assertTrue(SpaForwardFilter.isBackendOrStaticAsset("/machine-api/organisation/hasDPA"));
        assertTrue(SpaForwardFilter.isBackendOrStaticAsset("/public/system/auth-config"));
        assertTrue(SpaForwardFilter.isBackendOrStaticAsset("/assets/index-abc.js"));
        assertFalse(SpaForwardFilter.isBackendOrStaticAsset("/dsa/abc"));
        assertFalse(SpaForwardFilter.isBackendOrStaticAsset("/"));
    }

    @Test
    void realStaticFileIsServedAsIs() throws Exception {
        HttpResponse<String> res = get(root + CTX + "/assets/index-abc.js");
        assertEquals(200, res.statusCode());
        assertEquals("console.log('app');", res.body());
    }
}
