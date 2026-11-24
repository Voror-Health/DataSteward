package org.voror.datasteward.um;

import com.fasterxml.jackson.databind.JsonNode;
import org.voror.common.config.ConfigManager;

/**
 * User Manager settings. Casdoor endpoint, organisation and client credentials come from the {@code auth} config row
 * (the one the valve and the SPA login already use). The optional {@code user-manager} row can set:
 * <ul>
 *   <li>{@code application-name}: the UM {@code application.name} whose access profiles gate DataSteward's pages (role
 *       selector). Default {@code eds-dsa-manager}, the legacy DSM's client id.</li>
 *   <li>{@code admin-client-id} / {@code admin-client-secret}: Casdoor application credentials for user administration,
 *       if they should differ from the {@code auth} row's.</li>
 *   <li>{@code cache-seconds}: how long a Casdoor user lookup is cached (default 300).</li>
 * </ul>
 */
public record UmSettings(String casdoorEndpoint, String organisation, String clientId, String clientSecret,
                         String applicationName, int cacheSeconds) {

    public static final String DEFAULT_APPLICATION_NAME = "eds-dsa-manager";

    private static volatile UmSettings override;

    /** Tests: use these settings instead of the config DB (null to go back). */
    public static void useForTest(UmSettings settings) {
        override = settings;
    }

    public static UmSettings get() {
        UmSettings o = override;
        if (o != null) {
            return o;
        }
        JsonNode auth = ConfigManager.getInstance().getPropertyAsJson("auth");
        if (auth == null) {
            throw new IllegalStateException("No 'auth' config row: Casdoor is not configured");
        }
        JsonNode um = ConfigManager.getInstance().getPropertyAsJson("user-manager");
        String adminId = um == null ? "" : um.path("admin-client-id").asText("");
        String adminSecret = um == null ? "" : um.path("admin-client-secret").asText("");
        return new UmSettings(
                trimSlash(auth.path("casdoor-endpoint").asText("")),
                auth.path("org-name").asText(""),
                adminId.isBlank() ? auth.path("client-id").asText("") : adminId,
                adminId.isBlank() ? auth.path("client-secret").asText("") : adminSecret,
                um == null ? DEFAULT_APPLICATION_NAME : um.path("application-name").asText(DEFAULT_APPLICATION_NAME),
                um == null ? 300 : um.path("cache-seconds").asInt(300));
    }

    private static String trimSlash(String s) {
        return s.endsWith("/") ? s.substring(0, s.length() - 1) : s;
    }

    @Override
    public String toString() {
        // never print the secret
        return "UmSettings[" + casdoorEndpoint + ", org=" + organisation + ", client=" + clientId
                + ", app=" + applicationName + "]";
    }
}
