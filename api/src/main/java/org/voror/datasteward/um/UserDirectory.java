package org.voror.datasteward.um;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.voror.datasteward.json.JsonUmUser;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/**
 * Casdoor users as User Manager users. Every UM table (user_project, user_region, user_application_policy, project
 * leads) is keyed by the Casdoor user's own {@code id} field (decided 2026-11-18): Casdoor gives every user one, so no
 * user needs anything written to Casdoor to be assigned. The valve only gives the user <em>name</em>, so the signed-in
 * user's id is looked up here by name.
 *
 * <p>The organisation's user list is cached for {@link UmSettings#cacheSeconds()}; any write clears it.</p>
 */
public final class UserDirectory {

    private static volatile UserDirectory instance;
    private static volatile Function<UmSettings, CasdoorUsers> clientFactory = CasdoorUsers::new;

    private final CasdoorUsers casdoor;
    private volatile List<ObjectNode> cached;
    private volatile long cachedAt;

    private UserDirectory(CasdoorUsers casdoor) {
        this.casdoor = casdoor;
    }

    public static UserDirectory get() {
        UserDirectory d = instance;
        if (d == null) {
            synchronized (UserDirectory.class) {
                if (instance == null) {
                    instance = new UserDirectory(clientFactory.apply(UmSettings.get()));
                }
                d = instance;
            }
        }
        return d;
    }

    /** Tests: forget the current instance (and its cache) so the next {@link #get()} uses the current settings. */
    public static void reset() {
        instance = null;
    }

    public CasdoorUsers casdoor() {
        return casdoor;
    }

    /** All users of the Casdoor organisation (cached). */
    public synchronized List<ObjectNode> all() throws CasdoorUsers.CasdoorException {
        long ttl = casdoor.settings().cacheSeconds() * 1000L;
        if (cached == null || System.currentTimeMillis() - cachedAt > ttl) {
            cached = casdoor.list();
            cachedAt = System.currentTimeMillis();
        }
        return cached;
    }

    public synchronized void invalidate() {
        cached = null;
    }

    public Optional<ObjectNode> byName(String name) throws CasdoorUsers.CasdoorException {
        if (name == null) {
            return Optional.empty();
        }
        for (ObjectNode u : all()) {
            if (name.equals(u.path("name").asText())) {
                return Optional.of(u);
            }
        }
        return Optional.empty();
    }

    /** The Casdoor user id of a Casdoor user name (the signed-in user's, typically), or null if there is no such user. */
    public String userIdOf(String name) throws CasdoorUsers.CasdoorException {
        return byName(name).map(this::userId).orElse(null);
    }

    /** Casdoor user id → user. */
    public Map<String, JsonUmUser> byUserId() throws CasdoorUsers.CasdoorException {
        Map<String, JsonUmUser> map = new HashMap<>();
        for (ObjectNode u : all()) {
            String id = userId(u);
            if (id != null) {
                map.put(id, toJson(u));
            }
        }
        return map;
    }

    /** Users whose name, display name or email contains {@code search} (all if blank), as JSON. */
    public List<JsonUmUser> search(String search) throws CasdoorUsers.CasdoorException {
        String s = search == null ? "" : search.trim().toLowerCase();
        List<JsonUmUser> out = new ArrayList<>();
        for (ObjectNode u : all()) {
            JsonUmUser j = toJson(u);
            if (s.isEmpty() || contains(j.getName(), s) || contains(j.getDisplayName(), s) || contains(j.getEmail(), s)
                    || contains(j.getFirstName(), s) || contains(j.getLastName(), s)) {
                out.add(j);
            }
        }
        out.sort((a, b) -> a.label().compareToIgnoreCase(b.label()));
        return out;
    }

    /** Casdoor user id → label for the given ids (ids with no Casdoor user are left out). */
    public Map<String, String> labels(List<String> userIds) throws CasdoorUsers.CasdoorException {
        Map<String, JsonUmUser> all = byUserId();
        Map<String, String> out = new LinkedHashMap<>();
        for (String id : userIds) {
            JsonUmUser u = all.get(id);
            if (u != null) {
                out.put(id, u.label());
            }
        }
        return out;
    }

    /** The Casdoor user's {@code id} field, the key of every UM table (null only if Casdoor sent none). */
    public String userId(JsonNode casdoorUser) {
        JsonNode v = casdoorUser.path("id");
        return v.isTextual() && !v.asText().isBlank() ? v.asText().trim() : null;
    }

    public JsonUmUser toJson(JsonNode u) {
        JsonUmUser j = new JsonUmUser();
        j.setName(u.path("name").asText(null));
        j.setUserId(userId(u));
        j.setDisplayName(text(u, "displayName"));
        j.setFirstName(text(u, "firstName"));
        j.setLastName(text(u, "lastName"));
        j.setEmail(text(u, "email"));
        j.setPhone(text(u, "phone"));
        j.setEnabled(!u.path("isForbidden").asBoolean(false));
        return j;
    }

    /** Copy the fields DataSteward edits from {@code j} onto Casdoor JSON {@code u}. The id is never changed. */
    public void apply(JsonUmUser j, ObjectNode u) {
        put(u, "displayName", j.getDisplayName());
        put(u, "firstName", j.getFirstName());
        put(u, "lastName", j.getLastName());
        put(u, "email", j.getEmail());
        put(u, "phone", j.getPhone());
        if (j.getEnabled() != null) {
            u.put("isForbidden", !j.getEnabled());
        }
    }

    private static void put(ObjectNode u, String field, String value) {
        u.put(field, value == null ? "" : value.trim());
    }

    private static String text(JsonNode u, String field) {
        String v = u.path(field).asText("");
        return v.isBlank() ? null : v;
    }

    private static boolean contains(String value, String lowerSearch) {
        return value != null && value.toLowerCase().contains(lowerSearch);
    }
}
