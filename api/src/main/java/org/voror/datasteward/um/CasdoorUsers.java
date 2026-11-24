package org.voror.datasteward.um;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Optional;

/**
 * Casdoor user administration through its HTTP API, authenticated as the Casdoor application (HTTP Basic with the
 * client id/secret, which Casdoor accepts for its admin API). Replaces the legacy User Manager's Keycloak admin client.
 * Users are passed as Casdoor's own JSON so that an update sends back every field Casdoor has, changed or not.
 *
 * <p>Calls used: {@code GET /api/get-users?owner=}, {@code GET /api/get-user?id=org/name}, {@code POST /api/add-user},
 * {@code POST /api/update-user?id=org/name}, {@code POST /api/set-password}.</p>
 */
public class CasdoorUsers {

    /** A Casdoor call failed (HTTP error or {@code status: "error"}). The message never contains credentials. */
    public static class CasdoorException extends Exception {
        public CasdoorException(String message) {
            super(message);
        }

        public CasdoorException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    static final ObjectMapper MAPPER = new ObjectMapper();

    private final UmSettings settings;
    private final HttpClient http;

    public CasdoorUsers(UmSettings settings) {
        this.settings = settings;
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public UmSettings settings() {
        return settings;
    }

    /** Every user of the organisation. */
    public List<ObjectNode> list() throws CasdoorException {
        JsonNode data = call("GET", "/api/get-users?owner=" + enc(settings.organisation()), null);
        List<ObjectNode> users = new ArrayList<>();
        if (data != null && data.isArray()) {
            data.forEach(u -> {
                if (u.isObject()) {
                    users.add((ObjectNode) u);
                }
            });
        }
        return users;
    }

    public Optional<ObjectNode> get(String name) throws CasdoorException {
        JsonNode data = call("GET", "/api/get-user?id=" + enc(settings.organisation() + "/" + name), null);
        return data != null && data.isObject() && data.has("name") ? Optional.of((ObjectNode) data) : Optional.empty();
    }

    public void add(ObjectNode user) throws CasdoorException {
        user.put("owner", settings.organisation());
        call("POST", "/api/add-user", user.toString());
    }

    /** The Casdoor columns DataSteward edits: an update changes only these (Casdoor's {@code columns} parameter). */
    public static final String EDITED_COLUMNS = "display_name,first_name,last_name,email,phone,is_forbidden";

    /**
     * Update the user from {@code user} (fetch it with {@link #get} first and change what you need). Only
     * {@link #EDITED_COLUMNS} are written.
     */
    public void update(String name, ObjectNode user) throws CasdoorException {
        call("POST", "/api/update-user?id=" + enc(settings.organisation() + "/" + name) + "&columns=" + enc(EDITED_COLUMNS),
                user.toString());
    }

    /** Admin password reset (no old password). */
    public void setPassword(String name, String newPassword) throws CasdoorException {
        String form = "userOwner=" + enc(settings.organisation()) + "&userName=" + enc(name)
                + "&oldPassword=&newPassword=" + enc(newPassword);
        call("POST-FORM", "/api/set-password", form);
    }

    private JsonNode call(String method, String pathAndQuery, String body) throws CasdoorException {
        if (settings.casdoorEndpoint().isBlank() || settings.organisation().isBlank()) {
            throw new CasdoorException("Casdoor endpoint/organisation not configured");
        }
        String basic = Base64.getEncoder().encodeToString(
                (settings.clientId() + ":" + settings.clientSecret()).getBytes(StandardCharsets.UTF_8));
        HttpRequest.Builder b = HttpRequest.newBuilder(URI.create(settings.casdoorEndpoint() + pathAndQuery))
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Basic " + basic)
                .header("Accept", "application/json");
        switch (method) {
            case "GET" -> b.GET();
            case "POST" -> b.header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            case "POST-FORM" -> b.header("Content-Type", "application/x-www-form-urlencoded")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            default -> throw new IllegalArgumentException(method);
        }
        String path = pathAndQuery.contains("?") ? pathAndQuery.substring(0, pathAndQuery.indexOf('?')) : pathAndQuery;
        HttpResponse<String> res;
        try {
            res = http.send(b.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new CasdoorException("Casdoor " + path + " failed: " + e.getMessage(), e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new CasdoorException("Casdoor " + path + " interrupted", e);
        }
        if (res.statusCode() / 100 != 2) {
            throw new CasdoorException("Casdoor " + path + " returned HTTP " + res.statusCode());
        }
        JsonNode json;
        try {
            json = res.body() == null || res.body().isBlank() ? null : MAPPER.readTree(res.body());
        } catch (IOException e) {
            throw new CasdoorException("Casdoor " + path + " returned something that is not JSON");
        }
        if (json == null || json.isArray()) {
            return json; // older Casdoor versions return the bare list
        }
        if ("error".equalsIgnoreCase(json.path("status").asText())) {
            throw new CasdoorException("Casdoor " + path + ": " + json.path("msg").asText("error"));
        }
        return json.has("status") ? json.get("data") : json;
    }

    private static String enc(String s) {
        return URLEncoder.encode(s == null ? "" : s, StandardCharsets.UTF_8);
    }
}
