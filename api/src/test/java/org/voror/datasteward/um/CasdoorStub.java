package org.voror.datasteward.um;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * An in-memory Casdoor for tests: the user calls {@link CasdoorUsers} makes, answered in Casdoor's
 * {@code {status, msg, data}} shape. Requests must carry HTTP Basic with {@link #CLIENT_ID} / {@link #CLIENT_SECRET}.
 */
public final class CasdoorStub implements AutoCloseable {

    public static final String ORG = "vhp";
    public static final String CLIENT_ID = "ds-client";
    public static final String CLIENT_SECRET = "ds-secret-value";

    private static final ObjectMapper MAPPER = new ObjectMapper();

    public final Map<String, ObjectNode> users = new LinkedHashMap<>();
    public final Map<String, String> passwords = new LinkedHashMap<>();
    /** "METHOD path?query" of every request, in order. */
    public final List<String> requests = new ArrayList<>();
    /** Set to make the next call answer {@code status: error} with this message. */
    public volatile String failNext;
    /** Answer the user list as a bare array (older Casdoor versions). */
    public volatile boolean bareList;

    private final HttpServer server;

    public CasdoorStub() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/api/", this::handle);
        server.start();
    }

    public String endpoint() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public UmSettings settings() {
        return new UmSettings(endpoint(), ORG, CLIENT_ID, CLIENT_SECRET, "eds-dsa-manager", 300);
    }

    /** Answer add-user without giving the new user an id (to test that case). */
    public volatile boolean noIdOnCreate;

    /** Add a user directly (as if created in Casdoor's console) with this Casdoor {@code id} (a UUID if null). */
    public ObjectNode addUser(String name, String displayName, String id) {
        ObjectNode u = MAPPER.createObjectNode();
        u.put("owner", ORG);
        u.put("name", name);
        u.put("displayName", displayName);
        u.put("email", name + "@example.org");
        u.put("isForbidden", false);
        u.put("avatar", "https://example.org/a.png");
        u.put("id", id == null ? java.util.UUID.randomUUID().toString() : id);
        users.put(name, u);
        return u;
    }

    private void handle(HttpExchange ex) throws IOException {
        String path = ex.getRequestURI().getPath();
        String query = ex.getRequestURI().getRawQuery();
        requests.add(ex.getRequestMethod() + " " + path + (query == null ? "" : "?" + query));
        String expected = "Basic " + Base64.getEncoder().encodeToString(
                (CLIENT_ID + ":" + CLIENT_SECRET).getBytes(StandardCharsets.UTF_8));
        if (!expected.equals(ex.getRequestHeaders().getFirst("Authorization"))) {
            send(ex, 200, error("Unauthorized operation"));
            return;
        }
        if (failNext != null) {
            String msg = failNext;
            failNext = null;
            send(ex, 200, error(msg));
            return;
        }
        Map<String, String> q = parse(query);
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        switch (path) {
            case "/api/get-users" -> {
                ArrayNode arr = MAPPER.createArrayNode();
                users.values().forEach(u -> arr.add(u.deepCopy()));
                send(ex, 200, bareList ? arr.toString() : ok(arr));
            }
            case "/api/get-user" -> {
                ObjectNode u = users.get(q.getOrDefault("id", "").replaceFirst("^" + ORG + "/", ""));
                send(ex, 200, ok(u == null ? null : u.deepCopy()));
            }
            case "/api/add-user" -> {
                ObjectNode u = (ObjectNode) MAPPER.readTree(body);
                String name = u.path("name").asText();
                if (users.containsKey(name)) {
                    send(ex, 200, error("user already exists"));
                    return;
                }
                passwords.put(name, u.path("password").asText());
                u.remove("password");
                // Casdoor gives every new user an id.
                if (noIdOnCreate) {
                    u.remove("id");
                } else if (u.path("id").asText("").isBlank()) {
                    u.put("id", java.util.UUID.randomUUID().toString());
                }
                users.put(name, u);
                send(ex, 200, ok(MAPPER.getNodeFactory().textNode("Affected")));
            }
            case "/api/update-user" -> {
                String name = q.getOrDefault("id", "").replaceFirst("^" + ORG + "/", "");
                if (!users.containsKey(name)) {
                    send(ex, 200, error("user not found"));
                    return;
                }
                ObjectNode incoming = (ObjectNode) MAPPER.readTree(body);
                ObjectNode stored = users.get(name);
                // Only the columns asked for change (Casdoor's "columns" parameter).
                for (String col : q.getOrDefault("columns", "").split(",")) {
                    String field = camel(col);
                    if (incoming.has(field)) {
                        stored.set(field, incoming.get(field));
                    }
                }
                send(ex, 200, ok(MAPPER.getNodeFactory().textNode("Affected")));
            }
            case "/api/set-password" -> {
                Map<String, String> form = parse(body);
                passwords.put(form.get("userName"), form.get("newPassword"));
                send(ex, 200, ok(null));
            }
            default -> send(ex, 404, "{}");
        }
    }

    private static String camel(String snake) {
        StringBuilder sb = new StringBuilder();
        boolean up = false;
        for (char c : snake.toCharArray()) {
            if (c == '_') {
                up = true;
            } else {
                sb.append(up ? Character.toUpperCase(c) : c);
                up = false;
            }
        }
        return sb.toString();
    }

    private static Map<String, String> parse(String query) {
        Map<String, String> m = new LinkedHashMap<>();
        if (query == null || query.isEmpty()) {
            return m;
        }
        for (String part : query.split("&")) {
            int i = part.indexOf('=');
            String k = URLDecoder.decode(i < 0 ? part : part.substring(0, i), StandardCharsets.UTF_8);
            String v = i < 0 ? "" : URLDecoder.decode(part.substring(i + 1), StandardCharsets.UTF_8);
            m.put(k, v);
        }
        return m;
    }

    private static String ok(com.fasterxml.jackson.databind.JsonNode data) {
        ObjectNode r = MAPPER.createObjectNode();
        r.put("status", "ok");
        r.put("msg", "");
        r.set("data", data);
        return r.toString();
    }

    private static String error(String msg) {
        ObjectNode r = MAPPER.createObjectNode();
        r.put("status", "error");
        r.put("msg", msg);
        return r.toString();
    }

    private static void send(HttpExchange ex, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().add("Content-Type", "application/json");
        ex.sendResponseHeaders(status, bytes.length);
        try (OutputStream os = ex.getResponseBody()) {
            os.write(bytes);
        }
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
