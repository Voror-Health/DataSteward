package org.voror.datasteward.endpoints;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.voror.common.auth.RequiresAdmin;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.dal.DataStewardDb;
import org.voror.datasteward.dal.H2DataSteward;
import org.voror.datasteward.json.JsonUmUser;
import org.voror.datasteward.json.JsonUserProject;
import org.voror.datasteward.um.CasdoorStub;
import org.voror.datasteward.um.UmSettings;
import org.voror.datasteward.um.UserDirectory;

import java.lang.reflect.Method;
import java.security.Principal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Users page, the signed-in user's profile (role selector) and the project User Manager endpoints, on H2 + a stub Casdoor. */
class UserManagerEndpointsTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String ORG = "00000000-0000-0000-0000-0000000000d1";
    private static final String P1 = "00000000-0000-0000-0000-0000000000d2";
    private static final String P2 = "00000000-0000-0000-0000-0000000000d3";
    private static final String APP = "00000000-0000-0000-0000-0000000000e1";
    private static final String OTHER_APP = "00000000-0000-0000-0000-0000000000e2";
    private static final String VIEWER = "00000000-0000-0000-0000-0000000000f1";
    private static final String ADMIN = "00000000-0000-0000-0000-0000000000f2";
    private static final String SUPER = "00000000-0000-0000-0000-0000000000f3";
    private static final String OTHER_ADMIN = "00000000-0000-0000-0000-0000000000f4";
    private static final String POL_USER = "00000000-0000-0000-0000-0000000000a1";
    private static final String POL_ADMIN = "00000000-0000-0000-0000-0000000000a2";
    private static final String POL_GOD = "00000000-0000-0000-0000-0000000000a3";
    private static final String FRANK = "11111111-2222-3333-4444-555555555555";

    private CasdoorStub casdoor;
    private final UserEndpoint users = new UserEndpoint();
    private final MeEndpoint me = new MeEndpoint();
    private final ProjectEndpoint projects = new ProjectEndpoint();

    private static SecurityContext as(String name, String... roles) {
        Set<String> r = Set.of(roles);
        return new SecurityContext() {
            public Principal getUserPrincipal() {
                return () -> name;
            }

            public boolean isUserInRole(String role) {
                return r.contains(role);
            }

            public boolean isSecure() {
                return true;
            }

            public String getAuthenticationScheme() {
                return "test";
            }
        };
    }

    private static final SecurityContext ADMIN_SC = as("admin", "datasteward_admin");

    @BeforeEach
    void setUp() throws Exception {
        H2DataSteward.install();
        casdoor = new CasdoorStub();
        UmSettings.useForTest(casdoor.settings());
        UserDirectory.reset();
        exec("INSERT INTO organisation (uuid, name, ods_code, is_service, type, active) VALUES (?, 'Org D', 'ORGD', 0, 0, 1)", ORG);
        for (String[] p : new String[][]{{P1, "Project One"}, {P2, "Project Two"}}) {
            exec("INSERT INTO project (uuid, name, security_architecture_id, storage_protocol_id, project_status_id) VALUES (?, ?, 0, 0, 0)", p[0], p[1]);
        }
        exec("INSERT INTO job_category (id, code, name, is_deleted) VALUES ('jc', 'USR', 'User', 0)");
        exec("INSERT INTO application (id, name, description, application_tree, is_deleted) VALUES (?, 'eds-dsa-manager', 'DS', '{}', 0)", APP);
        exec("INSERT INTO application (id, name, description, application_tree, is_deleted) VALUES (?, 'other-app', 'O', '{}', 0)", OTHER_APP);
        profile(VIEWER, "Viewer", APP, 0);
        profile(ADMIN, "Admin", APP, 0);
        profile(SUPER, "Super User", APP, 1);
        profile(OTHER_ADMIN, "Admin", OTHER_APP, 0);
        policy(POL_USER, "User", VIEWER);
        policy(POL_ADMIN, "Admin", VIEWER, ADMIN, OTHER_ADMIN);
        policy(POL_GOD, "God Mode", VIEWER, ADMIN, SUPER);
    }

    @AfterEach
    void tearDown() {
        UmSettings.useForTest(null);
        UserDirectory.reset();
        casdoor.close();
        H2DataSteward.uninstall();
    }

    private static void profile(String id, String name, String app, int superUser) throws SQLException {
        exec("INSERT INTO application_access_profile (id, name, description, application_id, is_deleted, super_user) VALUES (?, ?, '', ?, 0, ?)",
                id, name, app, superUser);
    }

    private static int attr = 0;

    private static void policy(String id, String name, String... profiles) throws SQLException {
        exec("INSERT INTO application_policy (id, name, description, job_category_id, is_deleted) VALUES (?, ?, '', 'jc', 0)", id, name);
        for (String p : profiles) {
            exec("INSERT INTO application_policy_attribute (id, application_policy_id, application_access_profile_id, is_deleted) VALUES (?, ?, ?, 0)",
                    "attr-" + (++attr), id, p);
        }
    }

    private static void exec(String sql, Object... params) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql, params);
        }
    }

    private static int count(String sql, Object... params) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, rs -> rs.getInt(1), params).orElse(0);
        }
    }

    private static String auditJsonOfLatest() throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne("SELECT audit_json FROM audit ORDER BY timestamp DESC LIMIT 1", rs -> rs.getString(1)).orElse(null);
        }
    }

    private static JsonUserProject assignment(String id, String org, String project, boolean isDefault) {
        JsonUserProject p = new JsonUserProject();
        p.setId(id);
        p.setOrganisationId(org);
        p.setProjectId(project);
        p.setDefault(isDefault);
        return p;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> body(Response r) {
        return (Map<String, Object>) r.getEntity();
    }

    // ------------------------------------------------------------------ Users page: account

    @Test
    void createGivesTheUserAUserIdInCasdoorAndAuditsWithoutThePassword() throws Exception {
        JsonUmUser u = new JsonUmUser();
        u.setName("dave");
        u.setFirstName("Dave");
        u.setLastName("D");
        u.setEmail("dave@example.org");
        u.setPassword("Initial-123");
        Response r = users.create(ADMIN_SC, u);
        assertEquals(201, r.getStatus());
        JsonUmUser created = (JsonUmUser) r.getEntity();
        String id = casdoor.users.get("dave").path("id").asText();
        assertFalse(id.isBlank());
        assertEquals(id, created.getUserId(), "the user id is the one Casdoor gave the new user");
        assertFalse(casdoor.users.get("dave").has("properties"), "DataSteward writes no custom property");
        assertEquals("Initial-123", casdoor.passwords.get("dave"));
        assertEquals("vhp", casdoor.users.get("dave").path("owner").asText());

        String audit = auditJsonOfLatest();
        assertTrue(audit.contains("User added"), audit);
        assertFalse(audit.contains("Initial-123"), "the password is never audited");
        assertEquals(1, count("SELECT COUNT(*) FROM audit WHERE item_type = 1 AND item_after = ?", id));

        assertEquals(409, users.create(ADMIN_SC, u).getStatus(), "name taken");
        JsonUmUser bad = new JsonUmUser();
        bad.setName("no spaces allowed");
        bad.setPassword("Initial-123");
        assertEquals(400, users.create(ADMIN_SC, bad).getStatus());
        bad.setName("eve");
        bad.setPassword("short");
        assertEquals(400, users.create(ADMIN_SC, bad).getStatus());
        bad.setPassword("Long-enough-1");
        bad.setEmail("not-an-email");
        assertEquals(400, users.create(ADMIN_SC, bad).getStatus());
    }

    @Test
    void aNewUserWithoutACasdoorIdIsReportedNotSilentlyUnkeyed() throws Exception {
        casdoor.noIdOnCreate = true;
        JsonUmUser u = new JsonUmUser();
        u.setName("hal");
        u.setPassword("Initial-123");
        assertEquals(502, users.create(ADMIN_SC, u).getStatus());
    }

    @Test
    void updateEditsDisablesResetsThePasswordAndKeepsOtherCasdoorFields() throws Exception {
        casdoor.addUser("bob", "Bob", "bob-casdoor-id");
        JsonUmUser u = new JsonUmUser();
        u.setName("bob");
        u.setDisplayName("Robert");
        u.setEnabled(false);
        u.setPassword("Reset-4567");
        Response r = users.update(ADMIN_SC, u);
        assertEquals(200, r.getStatus());
        var stored = casdoor.users.get("bob");
        assertEquals("Robert", stored.path("displayName").asText());
        assertTrue(stored.path("isForbidden").asBoolean(), "disabled = Casdoor forbidden");
        assertEquals("bob-casdoor-id", stored.path("id").asText(), "the Casdoor id is never changed");
        assertEquals("bob-casdoor-id", ((JsonUmUser) r.getEntity()).getUserId());
        assertEquals("https://example.org/a.png", stored.path("avatar").asText(), "fields DataSteward doesn't edit are kept");
        assertEquals("Reset-4567", casdoor.passwords.get("bob"));
        String audit = auditJsonOfLatest();
        assertTrue(audit.contains("Password") && audit.contains("Robert"), audit);
        assertFalse(audit.contains("Reset-4567"));

        u.setName("nobody");
        assertEquals(404, users.update(ADMIN_SC, u).getStatus());
        casdoor.failNext = "Casdoor is unhappy";
        u.setName("bob");
        assertEquals(502, users.update(ADMIN_SC, u).getStatus(), "Casdoor errors are a bad gateway");
    }

    // ------------------------------------------------------------------ Users page: assignments

    @Test
    void assignmentsAreReplacedWithSoftDeletesAndADefault() throws Exception {
        casdoor.addUser("erin", "Erin", "demouser");
        Response r = users.assignments(ADMIN_SC, new UserEndpoint.Assignments("erin",
                List.of(assignment(null, ORG, P1, false), assignment(null, ORG, P2, false)), "", POL_USER));
        assertEquals(200, r.getStatus());
        String erin = (String) body(r).get("userId");
        assertEquals("demouser", erin, "assignments are keyed by the Casdoor user id");
        assertEquals(2, count("SELECT COUNT(*) FROM user_project WHERE user_id = 'demouser'"));
        assertEquals(1, count("SELECT COUNT(*) FROM user_application_policy WHERE user_id = 'demouser'"));
        assertTrue(casdoor.requests.stream().noneMatch(q -> q.contains("/api/update-user")), "nothing is written to Casdoor");
        @SuppressWarnings("unchecked")
        List<JsonUserProject> saved = (List<JsonUserProject>) body(r).get("projects");
        assertEquals(2, saved.size());
        assertEquals(1, saved.stream().filter(JsonUserProject::isDefault).count(), "the first is the default when none is flagged");
        assertEquals(POL_USER, body(r).get("applicationPolicyId"));

        String p2Row = saved.stream().filter(p -> p.getProjectId().equals(P2)).findFirst().orElseThrow().getId();
        r = users.assignments(ADMIN_SC, new UserEndpoint.Assignments("erin", List.of(assignment(p2Row, ORG, P2, true)), null, null));
        assertEquals(200, r.getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM user_project WHERE user_id = ? AND project_id = ? AND is_deleted = 1", erin, P1),
                "removed assignments are marked deleted, as legacy");
        assertEquals(1, count("SELECT COUNT(*) FROM user_project WHERE id = ? AND is_default = 1", p2Row), "kept row, now default");
        assertEquals(POL_USER, body(r).get("applicationPolicyId"), "null leaves the policy alone");
        assertTrue(auditJsonOfLatest().contains("removed Org D / Project One"), auditJsonOfLatest());

        assertEquals(400, users.assignments(ADMIN_SC, new UserEndpoint.Assignments("erin", null, null, "no-such-policy")).getStatus());
        assertEquals(400, users.assignments(ADMIN_SC, new UserEndpoint.Assignments("erin",
                List.of(assignment(null, null, P1, false)), null, null)).getStatus());
        assertEquals(404, users.assignments(ADMIN_SC, new UserEndpoint.Assignments("ghost", List.of(), null, null)).getStatus());

        Response detail = users.user(ADMIN_SC, "erin");
        assertEquals(1, ((List<?>) body(detail).get("projects")).size());
    }

    // ------------------------------------------------------------------ role selector

    @Test
    void profileGrantsTheProjectPolicyProfilesTheUserPolicyAlsoHasForDataStewardOnly() throws Exception {
        casdoor.addUser("frank", "Frank F", FRANK);
        exec("INSERT INTO user_application_policy (user_id, application_policy_id) VALUES (?, ?)", FRANK, POL_ADMIN);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up1', ?, ?, ?, 1, 0)", FRANK, ORG, P1);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up2', ?, ?, ?, 0, 0)", FRANK, ORG, P2);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up3', ?, ?, ?, 0, 1)", FRANK, ORG, P2);
        exec("INSERT INTO project_application_policy (project_uuid, application_policy_id) VALUES (?, ?)", P1, POL_GOD);
        exec("INSERT INTO project_application_policy (project_uuid, application_policy_id) VALUES (?, ?)", P2, POL_USER);

        Map<String, Object> profile = body(me.profile(as("frank", "vhp_ui_admin")));
        assertEquals(FRANK, profile.get("userId"));
        assertEquals(true, profile.get("casdoorAdmin"));
        assertEquals("Frank F", profile.get("displayName"));
        @SuppressWarnings("unchecked")
        List<JsonUserProject> list = (List<JsonUserProject>) profile.get("projects");
        assertEquals(2, list.size(), "deleted assignments are left out");
        JsonUserProject p1 = list.stream().filter(p -> p.getProjectId().equals(P1)).findFirst().orElseThrow();
        assertEquals(Set.of("Viewer", "Admin"), Set.copyOf(p1.getAccessProfiles()),
                "God Mode project ∩ Admin user policy, and only DataSteward's application");
        assertFalse(p1.getSuperUser());
        assertTrue(p1.isDefault());
        assertEquals("Project One", p1.getProjectName());
        JsonUserProject p2 = list.stream().filter(p -> p.getProjectId().equals(P2)).findFirst().orElseThrow();
        assertEquals(List.of("Viewer"), p2.getAccessProfiles());

        exec("UPDATE user_application_policy SET application_policy_id = ? WHERE user_id = ?", POL_GOD, FRANK);
        list = castProjects(body(me.profile(as("frank"))).get("projects"));
        assertTrue(list.stream().filter(p -> p.getProjectId().equals(P1)).findFirst().orElseThrow().getSuperUser(),
                "same policy on user and project: all of the project's profiles");
        assertEquals(false, body(me.profile(as("frank"))).get("casdoorAdmin"));
    }

    @SuppressWarnings("unchecked")
    private static List<JsonUserProject> castProjects(Object o) {
        return (List<JsonUserProject>) o;
    }

    @Test
    void profileForAnUnknownUserOrWithCasdoorDownStillAnswers() throws Exception {
        casdoor.addUser("gina", "Gina", "gina-id");
        Map<String, Object> profile = body(me.profile(as("not-in-casdoor")));
        assertNull(profile.get("userId"));
        assertEquals(List.of(), profile.get("projects"));

        UserDirectory.reset();
        casdoor.failNext = "down";
        Response r = me.profile(as("gina"));
        assertEquals(200, r.getStatus(), "the app stays usable on Casdoor roles alone");
        assertNotNull(body(r).get("userManagerError"));
    }

    @Test
    void defaultProjectOnlyForTheUsersOwnAssignment() throws Exception {
        casdoor.addUser("frank", "Frank", FRANK);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up1', ?, ?, ?, 1, 0)", FRANK, ORG, P1);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up2', ?, ?, ?, 0, 0)", FRANK, ORG, P2);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('other', 'someone-else', ?, ?, 0, 0)", ORG, P2);
        assertEquals(200, me.defaultProject(as("frank"), "up2").getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM user_project WHERE id = 'up2' AND is_default = 1"));
        assertEquals(1, count("SELECT COUNT(*) FROM user_project WHERE id = 'up1' AND is_default = 0"));
        assertEquals(404, me.defaultProject(as("frank"), "other").getStatus(), "someone else's assignment");
        assertEquals(400, me.defaultProject(as("frank"), "").getStatus());
    }

    // ------------------------------------------------------------------ another app's view (vhp-recordviewer)

    @Test
    void userAccessGivesTheNamedUsersProfilesForTheNamedApplication() throws Exception {
        casdoor.addUser("frank", "Frank F", FRANK);
        exec("INSERT INTO user_application_policy (user_id, application_policy_id) VALUES (?, ?)", FRANK, POL_ADMIN);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up1', ?, ?, ?, 1, 0)", FRANK, ORG, P1);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up2', ?, ?, ?, 0, 0)", FRANK, ORG, P2);
        exec("INSERT INTO project_application_policy (project_uuid, application_policy_id) VALUES (?, ?)", P1, POL_ADMIN);
        exec("INSERT INTO project_application_policy (project_uuid, application_policy_id) VALUES (?, ?)", P2, POL_USER);

        UserAccessEndpoint access = new UserAccessEndpoint();
        Response r = access.profile(as("rv-service", "vhp_service"), "frank", "other-app");
        assertEquals(200, r.getStatus());
        Map<String, Object> profile = body(r);
        assertEquals(FRANK, profile.get("userId"));
        assertEquals("frank", profile.get("name"));
        List<JsonUserProject> list = castProjects(profile.get("projects"));
        assertEquals(2, list.size());
        JsonUserProject p1 = list.stream().filter(p -> p.getProjectId().equals(P1)).findFirst().orElseThrow();
        assertEquals(List.of("Admin"), p1.getAccessProfiles(), "the named application's profiles only");
        assertEquals("Org D", p1.getOrganisationName());
        JsonUserProject p2 = list.stream().filter(p -> p.getProjectId().equals(P2)).findFirst().orElseThrow();
        assertEquals(List.of(), p2.getAccessProfiles(), "the User policy grants nothing in other-app");

        assertEquals(404, access.profile(as("rv-service", "vhp_service"), "nobody", "other-app").getStatus());
        assertEquals(400, access.profile(as("rv-service", "vhp_service"), "frank", "").getStatus());

        assertEquals(200, access.defaultProject(as("rv-service", "vhp_service"), "frank", "up2").getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM user_project WHERE id = 'up2' AND is_default = 1"));
        assertEquals(404, access.defaultProject(as("rv-service", "vhp_service"), "frank", "not-franks").getStatus());

        for (Method method : UserAccessEndpoint.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GET.class) || method.isAnnotationPresent(POST.class)) {
                RequiresAdmin ra = method.getAnnotation(RequiresAdmin.class);
                assertNotNull(ra, method.getName() + " answers for any user, so it must be for service callers only");
                assertEquals(List.of("vhp_service"), List.of(ra.value()), method.getName());
            }
        }
    }

    // ------------------------------------------------------------------ vhp-getrecord-api

    @Test
    void recordAccessGivesApplicationAccessAndEachProjectsDatabaseAndPublishers() throws Exception {
        String pub1 = "00000000-0000-0000-0000-0000000000b1";
        String pub2 = "00000000-0000-0000-0000-0000000000b2";
        exec("INSERT INTO organisation (uuid, name, ods_code, is_service, type, active) VALUES (?, 'Pub One', 'PUB01', 0, 0, 1)", pub1);
        exec("INSERT INTO organisation (uuid, name, ods_code, is_service, type, active) VALUES (?, 'Pub Two', 'PUB02', 0, 0, 1)", pub2);
        // P1: active (status 0, started, open-ended, authorised); P2: authorised but ended yesterday
        exec("UPDATE project SET config_name = 'subscriber_gp', start_date = DATEADD('DAY', -30, CURRENT_DATE),"
                + " authorised_by = 'ds-admin', authorised_date = CURRENT_TIMESTAMP WHERE uuid = ?", P1);
        exec("UPDATE project SET config_name = 'subscriber_acute', start_date = DATEADD('DAY', -30, CURRENT_DATE),"
                + " end_date = DATEADD('DAY', -1, CURRENT_DATE), authorised_by = 'ds-admin', authorised_date = CURRENT_TIMESTAMP"
                + " WHERE uuid = ?", P2);
        for (String[] m : new String[][]{{pub1, P1}, {pub2, P1}, {pub1, P2}}) {
            exec("INSERT INTO master_mapping (child_uuid, child_map_type_id, parent_uuid, parent_map_type_id, is_default)"
                    + " VALUES (?, 8, ?, 14, 0)", m[0], m[1]);
        }
        casdoor.addUser("frank", "Frank F", FRANK);
        casdoor.addUser("gina", "Gina G", "22222222-2222-3333-4444-555555555555");
        exec("INSERT INTO user_application_policy (user_id, application_policy_id) VALUES (?, ?)", FRANK, POL_ADMIN);
        // two assignments to P1 (different organisations in the original UM): listed once
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up1', ?, ?, ?, 1, 0)", FRANK, ORG, P1);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up3', ?, 'other-org', ?, 0, 0)", FRANK, P1);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up2', ?, ?, ?, 0, 0)", FRANK, ORG, P2);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up4', ?, ?, 'gone-project', 0, 0)", FRANK, ORG);

        UserAccessEndpoint access = new UserAccessEndpoint();
        SecurityContext service = as("getrecord-service", "vhp_service");

        Map<String, Object> frank = body(access.recordAccess(service, "frank", "other-app"));
        assertEquals(FRANK, frank.get("userId"));
        assertEquals(Boolean.TRUE, frank.get("applicationAccess"), "the Admin policy has an other-app profile");
        assertEquals(Boolean.FALSE, body(access.recordAccess(service, "frank", "no-such-app")).get("applicationAccess"));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> projects = (List<Map<String, Object>>) frank.get("projects");
        assertEquals(List.of(P1, P2), projects.stream().map(p -> p.get("projectId")).toList(),
                "each project once, unknown projects left out");
        assertEquals("subscriber_gp", projects.get(0).get("configName"));
        assertEquals(Boolean.TRUE, projects.get(0).get("active"));
        assertEquals(Set.of("PUB01", "PUB02"), Set.copyOf((List<?>) projects.get(0).get("publishers")));
        assertEquals("subscriber_acute", projects.get(1).get("configName"));
        assertEquals(Boolean.FALSE, projects.get(1).get("active"), "ended yesterday");
        assertEquals(List.of(), projects.get(1).get("publishers"), "no publishers for an inactive project");

        Map<String, Object> gina = body(access.recordAccess(service, "gina", "other-app"));
        assertEquals(Boolean.FALSE, gina.get("applicationAccess"), "no application policy");
        assertEquals(List.of(), gina.get("projects"));

        assertEquals(404, access.recordAccess(service, "nobody", "other-app").getStatus());
        assertEquals(400, access.recordAccess(service, "frank", " ").getStatus());
    }

    // ------------------------------------------------------------------ project tabs

    @Test
    void projectApplicationPolicyAndUsersAssigned() throws Exception {
        ProjectEndpoint.ProjectApplicationPolicy set = new ProjectEndpoint.ProjectApplicationPolicy(P1, POL_ADMIN);
        assertEquals(200, projects.setApplicationPolicy(ADMIN_SC, set).getStatus());
        assertEquals(POL_ADMIN, body(projects.applicationPolicy(ADMIN_SC, P1)).get("applicationPolicyId"));
        String audit = auditJsonOfLatest();
        assertTrue(audit.contains("applicationPolicyId") && audit.contains(POL_ADMIN), audit);

        assertEquals(200, projects.setApplicationPolicy(ADMIN_SC, new ProjectEndpoint.ProjectApplicationPolicy(P1, "")).getStatus());
        assertNull(body(projects.applicationPolicy(ADMIN_SC, P1)).get("applicationPolicyId"), "blank clears");
        assertEquals(400, projects.setApplicationPolicy(ADMIN_SC, new ProjectEndpoint.ProjectApplicationPolicy(P1, "nope")).getStatus());
        assertEquals(404, projects.setApplicationPolicy(ADMIN_SC, new ProjectEndpoint.ProjectApplicationPolicy("unknown", POL_USER)).getStatus());

        casdoor.addUser("frank", "Frank F", FRANK);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up1', ?, ?, ?, 1, 0)", FRANK, ORG, P1);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('up9', 'legacy-only', ?, ?, 0, 0)", ORG, P1);
        @SuppressWarnings("unchecked")
        List<JsonUserProject> assigned = (List<JsonUserProject>) projects.usersAssigned(ADMIN_SC, P1).getEntity();
        assertEquals(2, assigned.size());
        JsonUserProject f = assigned.stream().filter(a -> FRANK.equals(a.getUserId())).findFirst().orElseThrow();
        assertEquals("Frank F", f.getUserLabel());
        assertEquals("frank", f.getUserName());
        assertEquals("Org D", f.getOrganisationName());
        assertNull(assigned.stream().filter(a -> "legacy-only".equals(a.getUserId())).findFirst().orElseThrow().getUserLabel(),
                "an id with no Casdoor user has no label");
    }

    @Test
    void labelsForLeads() throws Exception {
        casdoor.addUser("frank", "Frank F", FRANK);
        @SuppressWarnings("unchecked")
        Map<String, String> labels = (Map<String, String>) users.labels(as("viewer"), List.of(FRANK, "unknown")).getEntity();
        assertEquals(Map.of(FRANK, "Frank F"), labels);
    }

    // ------------------------------------------------------------------ admin

    @Test
    void userAdministrationIsAdminOnlyAndTheProfileIsNot() throws Exception {
        for (String m : List.of("users", "user", "create", "update", "assignments")) {
            Method method = java.util.Arrays.stream(UserEndpoint.class.getDeclaredMethods()).filter(x -> x.getName().equals(m)).findFirst().orElseThrow();
            assertNotNull(method.getAnnotation(RequiresAdmin.class), m);
        }
        for (String m : List.of("applicationPolicies", "labels")) {
            Method method = java.util.Arrays.stream(UserEndpoint.class.getDeclaredMethods()).filter(x -> x.getName().equals(m)).findFirst().orElseThrow();
            assertNull(method.getAnnotation(RequiresAdmin.class), m);
        }
        for (Method method : MeEndpoint.class.getDeclaredMethods()) {
            if (method.isAnnotationPresent(GET.class) || method.isAnnotationPresent(POST.class)) {
                assertNull(method.getAnnotation(RequiresAdmin.class), method.getName() + ": every signed-in user has a profile");
            }
        }
        assertNotNull(ProjectEndpoint.class.getMethod("setApplicationPolicy", SecurityContext.class,
                ProjectEndpoint.ProjectApplicationPolicy.class).getAnnotation(RequiresAdmin.class));
        assertNotNull(MAPPER);
    }
}
