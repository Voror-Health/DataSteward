package org.voror.datasteward.endpoints;

/**
 * Casdoor roles allowed to change DataSteward data, for voror-common's {@code @RequiresAdmin}. Legacy DSM put its
 * {@code @RequiresAdmin} on every write; here that means the platform UI admin role ({@code vhp_ui_admin}, one of
 * the valve's default required roles) or the DataSteward admin role declared in web.xml ({@code datasteward_admin}).
 * The SPA's {@code ADMIN_ROLES} (services/admin.ts) must list the same roles.
 */
final class AdminRoles {

    static final String UI_ADMIN = "vhp_ui_admin";
    static final String DATASTEWARD_ADMIN = "datasteward_admin";

    private AdminRoles() {
    }
}
