package org.voror.datasteward.web;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Serves the Vue SPA shell for client-side (history-mode) routes so deep links and hard
 * refreshes work when the SPA is bundled in this WAR alongside the API.
 *
 * <p>Requests to the backend ({@code /api/*}, {@code /machine-api/*}, {@code /public/*}) and to
 * real static files (any path whose last segment contains a '.', e.g. {@code /assets/app.js},
 * {@code /index.html}) pass straight through. Everything else (an extensionless SPA route such
 * as {@code /organisations} or {@code /dsa/<uuid>}) gets index.html with
 * {@code <base href="<context path>/">} inserted after {@code <head>}. Vite builds with
 * {@code base: './'}, so without the {@code <base>} the {@code ./assets/...} URLs would resolve
 * against the deep link's directory (e.g. {@code /vhp-datasteward/dsa/assets/...}) and 404.</p>
 */
public class SpaForwardFilter implements Filter {

    private volatile String indexHtml;
    private FilterConfig config;

    @Override
    public void init(FilterConfig filterConfig) {
        this.config = filterConfig;
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest http = (HttpServletRequest) req;
        String ctx = http.getContextPath();
        String uri = http.getRequestURI();
        String path = (ctx != null && !ctx.isEmpty() && uri.startsWith(ctx)) ? uri.substring(ctx.length()) : uri;
        if (path.isEmpty()) {
            path = "/";
        }

        if (isBackendOrStaticAsset(path)) {
            chain.doFilter(req, res);
            return;
        }

        String html = loadIndexHtml();
        if (html == null) {
            // SPA not built into this WAR: let the container answer (404)
            chain.doFilter(req, res);
            return;
        }

        HttpServletResponse response = (HttpServletResponse) res;
        response.setContentType("text/html;charset=UTF-8");
        response.setHeader("Cache-Control", "no-cache");
        response.getOutputStream().write(injectBase(html, ctx).getBytes(StandardCharsets.UTF_8));
    }

    static String injectBase(String html, String contextPath) {
        String base = "<base href=\"" + escape((contextPath == null ? "" : contextPath) + "/") + "\">";
        int head = html.indexOf("<head>");
        return head < 0 ? base + html : html.substring(0, head + 6) + base + html.substring(head + 6);
    }

    private String loadIndexHtml() throws IOException {
        String html = indexHtml;
        if (html == null) {
            try (InputStream in = config.getServletContext().getResourceAsStream("/index.html")) {
                if (in == null) {
                    return null;
                }
                html = indexHtml = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            }
        }
        return html;
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("\"", "&quot;").replace("<", "&lt;").replace(">", "&gt;");
    }

    static boolean isBackendOrStaticAsset(String path) {
        if (path.startsWith("/api/") || path.startsWith("/machine-api/") || path.startsWith("/public/")) {
            return true;
        }
        int lastSlash = path.lastIndexOf('/');
        String lastSegment = lastSlash >= 0 ? path.substring(lastSlash + 1) : path;
        return lastSegment.contains(".");
    }
}
