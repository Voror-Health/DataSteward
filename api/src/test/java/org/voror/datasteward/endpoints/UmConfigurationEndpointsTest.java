package org.voror.datasteward.endpoints;

import jakarta.ws.rs.DELETE;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.voror.common.auth.RequiresAdmin;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.dal.ApplicationDal;
import org.voror.datasteward.dal.DataStewardDb;
import org.voror.datasteward.dal.DelegationDal;
import org.voror.datasteward.dal.H2DataSteward;
import org.voror.datasteward.dal.UserManagerDal;
import org.voror.datasteward.json.JsonUmUser;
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

/** The User Manager second pass: Applications page (applications, access profiles, policies) and Delegations, on H2. */
class UmConfigurationEndpointsTest {

    private static final String JC = "jc-user";
    private static final String ORG_A = "00000000-0000-0000-0000-0000000000a1";
    private static final String ORG_B = "00000000-0000-0000-0000-0000000000b1";
    private static final String ORG_C = "00000000-0000-0000-0000-0000000000c1";
    private static final String ORG_D = "00000000-0000-0000-0000-0000000000d1";
    private static final String PROJECT = "00000000-0000-0000-0000-0000000000e1";

    private final ApplicationEndpoint apps = new ApplicationEndpoint();
    private final ApplicationPolicyEndpoint policies = new ApplicationPolicyEndpoint();
    private final DelegationEndpoint delegations = new DelegationEndpoint();
    private final UserManagerDal umDal = new UserManagerDal();
    private CasdoorStub casdoor;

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

    private static final SecurityContext ADMIN = as("admin", "datasteward_admin");

    @BeforeEach
    void setUp() throws Exception {
        H2DataSteward.install();
        casdoor = new CasdoorStub();
        UmSettings.useForTest(casdoor.settings());
        UserDirectory.reset();
        exec("INSERT INTO job_category (id, code, name, is_deleted) VALUES (?, 'USR', 'User', 0)", JC);
        for (String[] o : new String[][]{{ORG_A, "Alpha", "AAA"}, {ORG_B, "Bravo", "BBB"}, {ORG_C, "Charlie", "CCC"}, {ORG_D, "Delta", "DDD"}}) {
            exec("INSERT INTO organisation (uuid, name, ods_code, is_service, type, active) VALUES (?, ?, ?, 0, 0, 1)", o[0], o[1], o[2]);
        }
        exec("INSERT INTO project (uuid, name, security_architecture_id, storage_protocol_id, project_status_id) VALUES (?, 'P', 0, 0, 0)", PROJECT);
    }

    @AfterEach
    void tearDown() {
        UmSettings.useForTest(null);
        UserDirectory.reset();
        casdoor.close();
        H2DataSteward.uninstall();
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

    /** Every audit_json of the item type, joined (rows written in the same millisecond have no reliable order). */
    private static String auditsOf(int itemType) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return String.join("\n", new SqlExecutor(c).query("SELECT audit_json FROM audit WHERE item_type = ?",
                    rs -> rs.getString(1), itemType));
        }
    }

    private String newApp(String name) throws Exception {
        Response r = apps.save(ADMIN, new ApplicationEndpoint.ApplicationBody(null, name, "desc", null));
        assertEquals(201, r.getStatus(), String.valueOf(r.getEntity()));
        return (String) r.getEntity();
    }

    private String newProfile(String appId, String name, boolean superUser) throws Exception {
        Response r = apps.saveProfile(ADMIN, new ApplicationEndpoint.ProfileBody(null, appId, name, "", superUser));
        assertEquals(201, r.getStatus(), String.valueOf(r.getEntity()));
        return (String) r.getEntity();
    }

    private String newPolicy(String name) throws Exception {
        Response r = policies.save(ADMIN, new ApplicationPolicyEndpoint.PolicyBody(null, name, "", JC));
        assertEquals(201, r.getStatus(), String.valueOf(r.getEntity()));
        return (String) r.getEntity();
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> body(Response r) {
        return (Map<String, Object>) r.getEntity();
    }

    // ------------------------------------------------------------------ applications and profiles

    @Test
    void applicationsAreCreatedEditedAndNamedUniquely() throws Exception {
        String id = newApp("record-viewer");
        ApplicationDal.Application app = new ApplicationDal().getApplication(id).orElseThrow();
        assertEquals("{}", app.applicationTree(), "the tree column is NOT NULL: an empty one is stored as {}");
        assertTrue(auditsOf(5).contains("Application added"));

        assertEquals(409, apps.save(ADMIN, new ApplicationEndpoint.ApplicationBody(null, "Record-Viewer", "", null)).getStatus(),
                "names are what apps look up, so they are unique ignoring case");
        assertEquals(400, apps.save(ADMIN, new ApplicationEndpoint.ApplicationBody(null, " ", "", null)).getStatus());
        assertEquals(400, apps.save(ADMIN, new ApplicationEndpoint.ApplicationBody(null, "x".repeat(101), "", null)).getStatus());

        Response edit = apps.save(ADMIN, new ApplicationEndpoint.ApplicationBody(id, "record-viewer", "Record Viewer", "{\"a\":1}"));
        assertEquals(200, edit.getStatus());
        assertEquals("Record Viewer", new ApplicationDal().getApplication(id).orElseThrow().description());
        assertTrue(auditsOf(5).contains("Record Viewer"), "the edit is audited with before/after");
        assertEquals(200, apps.save(ADMIN, new ApplicationEndpoint.ApplicationBody(id, "record-viewer", "Record Viewer", "{\"a\":1}")).getStatus(),
                "saving under its own name is not a clash");
        assertEquals(404, apps.save(ADMIN, new ApplicationEndpoint.ApplicationBody("nope", "other", "", null)).getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM application"), "an edit updates in place (no legacy history copy)");
    }

    @Test
    void profilesBelongToOneApplicationAndAreUniqueWithinIt() throws Exception {
        String a = newApp("a");
        String b = newApp("b");
        String viewer = newProfile(a, "Viewer", false);
        assertEquals(409, apps.saveProfile(ADMIN, new ApplicationEndpoint.ProfileBody(null, a, "viewer", "", false)).getStatus());
        newProfile(b, "Viewer", false);
        assertEquals(400, apps.saveProfile(ADMIN, new ApplicationEndpoint.ProfileBody(null, "unknown", "X", "", false)).getStatus());
        assertEquals(400, apps.saveProfile(ADMIN, new ApplicationEndpoint.ProfileBody(viewer, b, "Viewer", "", false)).getStatus(),
                "a profile can't move to another application");
        assertEquals(404, apps.saveProfile(ADMIN, new ApplicationEndpoint.ProfileBody("nope", null, "X", "", false)).getStatus());

        assertEquals(200, apps.saveProfile(ADMIN, new ApplicationEndpoint.ProfileBody(viewer, null, "Super", "all", true)).getStatus());
        ApplicationDal.Profile p = new ApplicationDal().getProfile(viewer).orElseThrow();
        assertEquals("Super", p.name());
        assertTrue(p.superUser());
        assertTrue(auditsOf(6).contains("superUser"), auditsOf(6));

        Map<String, Object> detail = body(apps.detail(as("viewer"), a));
        assertEquals(1, ((List<?>) detail.get("profiles")).size());
        assertEquals(1, ((ApplicationDal.Application) detail.get("application")).profileCount());
        assertEquals(404, apps.detail(as("viewer"), "nope").getStatus());
        assertEquals(2, ((List<?>) apps.profiles(as("viewer"), null).getEntity()).size());
    }

    @Test
    void deletingAProfileTakesItOutOfEveryPolicyAndDeletingAnApplicationTakesItsProfiles() throws Exception {
        String app = newApp("record-viewer");
        String rv = newProfile(app, "record-viewer", false);
        String other = newProfile(app, "other", false);
        String pol = newPolicy("Clinician");
        assertEquals(200, policies.profiles(ADMIN, new ApplicationPolicyEndpoint.ProfilesBody(pol, List.of(rv, other))).getStatus());
        assertEquals(2, umDal.getPolicyAttributes(pol).size());
        assertEquals(List.of("Clinician"), apps.profilePolicies(ADMIN, rv).getEntity());

        assertEquals(200, apps.deleteProfile(ADMIN, rv).getStatus());
        assertEquals(List.of("other"), umDal.getPolicyAttributes(pol).stream().map(UserManagerDal.PolicyAttribute::applicationAccessProfileName).toList(),
                "the deleted profile is no longer granted");
        assertTrue(auditsOf(6).contains("Clinician"), "the audit names the policies it was removed from");
        assertEquals(404, apps.deleteProfile(ADMIN, rv).getStatus());

        assertEquals(1, apps.delete(ADMIN, List.of(app, "unknown")).getEntity());
        assertTrue(umDal.getPolicyAttributes(pol).isEmpty());
        assertEquals(0, count("SELECT COUNT(*) FROM application_access_profile WHERE is_deleted = 0"));
        assertEquals(0, count("SELECT COUNT(*) FROM application_policy_attribute WHERE is_deleted = 0"));
        assertTrue(((List<?>) apps.list(as("viewer")).getEntity()).isEmpty());
        assertEquals(404, apps.delete(ADMIN, List.of(app)).getStatus());
        assertEquals(400, apps.delete(ADMIN, List.of()).getStatus());
        newApp("record-viewer");
    }

    // ------------------------------------------------------------------ policies

    @Test
    void policiesNeedAJobCategoryAndAUniqueName() throws Exception {
        assertEquals(400, policies.save(ADMIN, new ApplicationPolicyEndpoint.PolicyBody(null, "P", "", null)).getStatus());
        assertEquals(400, policies.save(ADMIN, new ApplicationPolicyEndpoint.PolicyBody(null, "P", "", "unknown")).getStatus());
        String id = newPolicy("Clinician");
        assertEquals(409, policies.save(ADMIN, new ApplicationPolicyEndpoint.PolicyBody(null, "clinician", "", JC)).getStatus());
        assertEquals(200, policies.save(ADMIN, new ApplicationPolicyEndpoint.PolicyBody(id, "Clinician", "Sees records", JC)).getStatus());
        ApplicationDal.Policy p = new ApplicationDal().getPolicy(id).orElseThrow();
        assertEquals("Sees records", p.description());
        assertEquals("User", p.jobCategoryName());
        assertEquals(1, ((List<?>) policies.jobCategories(as("viewer")).getEntity()).size());
        assertTrue(auditsOf(10).contains("Sees records"));
    }

    @Test
    void policyProfilesAreReplacedAndGrantAccessThroughTheUsualRule() throws Exception {
        String app = newApp("record-viewer");
        String rv = newProfile(app, "record-viewer", false);
        String extra = newProfile(app, "extra", false);
        String userPolicy = newPolicy("Clinician");
        String projectPolicy = newPolicy("Project");

        assertEquals(200, policies.profiles(ADMIN, new ApplicationPolicyEndpoint.ProfilesBody(userPolicy, List.of(rv, extra))).getStatus());
        assertEquals(200, policies.profiles(ADMIN, new ApplicationPolicyEndpoint.ProfilesBody(projectPolicy, List.of(rv))).getStatus());
        assertEquals(List.of("record-viewer"), umDal.grantedAttributes(userPolicy, projectPolicy).stream()
                .map(UserManagerDal.PolicyAttribute::applicationAccessProfileName).toList(), "both policies must contain it");
        String audit = auditsOf(10);
        assertTrue(audit.contains("added record-viewer / record-viewer"), audit);

        Response r = policies.profiles(ADMIN, new ApplicationPolicyEndpoint.ProfilesBody(userPolicy, List.of(extra)));
        assertEquals(1, ((List<?>) r.getEntity()).size());
        assertTrue(umDal.grantedAttributes(userPolicy, projectPolicy).isEmpty());
        assertTrue(auditsOf(10).contains("removed record-viewer / record-viewer"));
        assertEquals(1, count("SELECT COUNT(*) FROM application_policy_attribute WHERE application_policy_id = ? AND is_deleted = 1", userPolicy),
                "removed rows are soft-deleted, as legacy");

        int before = count("SELECT COUNT(*) FROM audit");
        policies.profiles(ADMIN, new ApplicationPolicyEndpoint.ProfilesBody(userPolicy, List.of(extra, extra)));
        assertEquals(before, count("SELECT COUNT(*) FROM audit"), "no change, no audit row");
        assertEquals(1, umDal.getPolicyAttributes(userPolicy).size());

        assertEquals(400, policies.profiles(ADMIN, new ApplicationPolicyEndpoint.ProfilesBody(userPolicy, List.of(rv, "unknown"))).getStatus());
        assertEquals(List.of("extra"), umDal.getPolicyAttributes(userPolicy).stream()
                .map(UserManagerDal.PolicyAttribute::applicationAccessProfileName).toList(), "nothing changed on a 400");
        assertEquals(404, policies.profiles(ADMIN, new ApplicationPolicyEndpoint.ProfilesBody("nope", List.of())).getStatus());
        assertEquals(400, policies.profiles(ADMIN, new ApplicationPolicyEndpoint.ProfilesBody(userPolicy, null)).getStatus());

        Map<String, Object> detail = body(policies.detail(as("viewer"), userPolicy));
        assertEquals(1, ((List<?>) detail.get("profiles")).size());
    }

    @Test
    void aPolicyInUseCannotBeDeleted() throws Exception {
        String pol = newPolicy("Clinician");
        exec("INSERT INTO user_application_policy (user_id, application_policy_id) VALUES ('u1', ?)", pol);
        exec("INSERT INTO project_application_policy (project_uuid, application_policy_id) VALUES (?, ?)", PROJECT, pol);
        ApplicationDal.Policy p = new ApplicationDal().getPolicy(pol).orElseThrow();
        assertEquals(1, p.userCount());
        assertEquals(1, p.projectCount());
        Response r = policies.delete(ADMIN, pol);
        assertEquals(409, r.getStatus());
        assertTrue(r.getEntity().toString().contains("1 user(s) and 1 project(s)"));

        exec("DELETE FROM user_application_policy");
        assertEquals(409, policies.delete(ADMIN, pol).getStatus());
        exec("DELETE FROM project_application_policy");
        assertEquals(200, policies.delete(ADMIN, pol).getStatus());
        assertFalse(umDal.applicationPolicyExists(pol), "the Users page picker no longer offers it");
        assertEquals(404, policies.delete(ADMIN, pol).getStatus());
        assertTrue(auditsOf(10).contains("Application policy deleted"));
    }

    // ------------------------------------------------------------------ delegations

    private String newDelegation(String name, String root) throws Exception {
        Response r = delegations.save(ADMIN, new DelegationEndpoint.DelegationBody(null, name, root));
        assertEquals(201, r.getStatus(), String.valueOf(r.getEntity()));
        return (String) r.getEntity();
    }

    private String addChild(String delegation, String parent, String child) throws Exception {
        Response r = delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody(null, delegation, parent, child, true, false));
        assertEquals(201, r.getStatus(), String.valueOf(r.getEntity()));
        return (String) r.getEntity();
    }

    @Test
    void aDelegationIsATreeOfOrganisationsUnderItsRoot() throws Exception {
        assertEquals(400, delegations.save(ADMIN, new DelegationEndpoint.DelegationBody(null, "D", "unknown")).getStatus());
        assertEquals(400, delegations.save(ADMIN, new DelegationEndpoint.DelegationBody(null, "", ORG_A)).getStatus());
        String d = newDelegation("North", ORG_A);
        DelegationDal.Node root = (DelegationDal.Node) body(delegations.tree(as("viewer"), d)).get("tree");
        assertEquals("Alpha", root.name());
        assertTrue(root.children().isEmpty());

        String ab = addChild(d, ORG_A, ORG_B);
        addChild(d, ORG_B, ORG_C);
        assertTrue(auditsOf(3).contains("Alpha → Bravo") || auditsOf(3).contains("Bravo → Charlie"));
        assertEquals(400, delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody(null, d, ORG_D, ORG_D, true, true)).getStatus(),
                "the parent must already be in the tree");
        assertEquals(400, delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody(null, d, ORG_C, ORG_B, true, true)).getStatus(),
                "an organisation appears once (no cycles)");
        assertEquals(400, delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody(null, d, ORG_C, ORG_A, true, true)).getStatus(),
                "the root can't be a child");
        assertEquals(400, delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody(null, d, ORG_C, "unknown", true, true)).getStatus());
        assertEquals(404, delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody(null, "nope", ORG_A, ORG_D, true, true)).getStatus());

        root = (DelegationDal.Node) body(delegations.tree(as("viewer"), d)).get("tree");
        assertEquals("Bravo", root.children().get(0).name());
        assertEquals("Charlie", root.children().get(0).children().get(0).name());
        assertEquals(3, new DelegationDal().getDelegation(d).orElseThrow().organisationCount());

        assertEquals(200, delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody(ab, null, null, null, false, true)).getStatus());
        DelegationDal.Relationship rel = new DelegationDal().getRelationship(ab).orElseThrow();
        assertFalse(rel.createUsers());
        assertTrue(rel.createSuperUsers());
        assertEquals(ab, rel.uuid(), "a flag change keeps the relationship's uuid");
        assertTrue(auditsOf(3).contains("createSuperUsers"), auditsOf(3));
        assertEquals(404, delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody("nope", null, null, null, true, true)).getStatus());

        assertEquals(400, delegations.save(ADMIN, new DelegationEndpoint.DelegationBody(d, "North", ORG_D)).getStatus(),
                "the root can't move under existing children");
        assertEquals(200, delegations.save(ADMIN, new DelegationEndpoint.DelegationBody(d, "North West", ORG_A)).getStatus());
        assertEquals("North West", new DelegationDal().getDelegation(d).orElseThrow().name());
    }

    @Test
    void delegatedOrganisationsAreTheOwnOrganisationAndItsDirectChildren() throws Exception {
        String d1 = newDelegation("One", ORG_A);
        addChild(d1, ORG_A, ORG_B);
        addChild(d1, ORG_B, ORG_C);
        String d2 = newDelegation("Two", ORG_A);
        Response r = delegations.saveRelationship(ADMIN, new DelegationEndpoint.RelationshipBody(null, d2, ORG_A, ORG_B, false, true));
        assertEquals(201, r.getStatus());

        @SuppressWarnings("unchecked")
        List<DelegationDal.DelegatedOrganisation> orgs = (List<DelegationDal.DelegatedOrganisation>)
                delegations.delegatedOrganisations(as("viewer"), ORG_A).getEntity();
        assertEquals(List.of("Alpha", "Bravo"), orgs.stream().map(DelegationDal.DelegatedOrganisation::name).toList(),
                "direct children only (legacy), and Bravo once although two delegations name it");
        assertTrue(orgs.get(0).own());
        assertTrue(orgs.get(1).createUsers() && orgs.get(1).createSuperUsers(), "the flags of both relationships are combined");
        assertEquals(400, delegations.delegatedOrganisations(as("viewer"), null).getStatus());

        @SuppressWarnings("unchecked")
        List<DelegationDal.DelegatedOrganisation> all = (List<DelegationDal.DelegatedOrganisation>)
                delegations.allOrganisations(as("viewer")).getEntity();
        assertEquals(List.of("Alpha", "Bravo", "Charlie"), all.stream().map(DelegationDal.DelegatedOrganisation::name).toList());

        assertEquals(1, ((List<?>) delegations.list(as("viewer"), ORG_C).getEntity()).size(),
                "only delegation One contains Charlie");
        assertEquals(2, ((List<?>) delegations.list(as("viewer"), null).getEntity()).size());
    }

    @Test
    void removingAnOrganisationRemovesItsBranchAndDeletingTheDelegationRemovesEverything() throws Exception {
        String d = newDelegation("North", ORG_A);
        String ab = addChild(d, ORG_A, ORG_B);
        addChild(d, ORG_B, ORG_C);
        addChild(d, ORG_A, ORG_D);

        assertEquals(2, delegations.deleteRelationship(ADMIN, ab).getEntity());
        String audit = auditsOf(3);
        assertTrue(audit.contains("Charlie"), "the audit lists the branch removed with it: " + audit);
        DelegationDal.Node root = (DelegationDal.Node) body(delegations.tree(as("viewer"), d)).get("tree");
        assertEquals(List.of("Delta"), root.children().stream().map(DelegationDal.Node::name).toList());
        assertEquals(0, count("SELECT COUNT(*) FROM delegation_relationship WHERE parent_uuid = ? AND is_deleted = 0", ORG_B),
                "nothing is left unreachable from the root");
        assertEquals(404, delegations.deleteRelationship(ADMIN, ab).getStatus());

        assertEquals(1, delegations.delete(ADMIN, List.of(d)).getEntity());
        assertEquals(0, count("SELECT COUNT(*) FROM delegation_relationship WHERE is_deleted = 0"));
        assertEquals(1, new DelegationDal().getDelegatedOrganisations(ORG_A).size(), "only the organisation itself");
        assertEquals(404, delegations.tree(as("viewer"), d).getStatus());
        assertTrue(auditsOf(2).contains("Delta"));
        assertEquals(404, delegations.delete(ADMIN, List.of(d)).getStatus());
    }

    @Test
    void theUsersListCanBeLimitedToAnOrganisation() throws Exception {
        casdoor.addUser("frank", "Frank", "id-frank");
        casdoor.addUser("gina", "Gina", "id-gina");
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('u1', 'id-frank', ?, ?, 1, 0)", ORG_B, PROJECT);
        exec("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted) VALUES ('u2', 'id-gina', ?, ?, 1, 1)", ORG_B, PROJECT);
        UserEndpoint users = new UserEndpoint();
        @SuppressWarnings("unchecked")
        List<JsonUmUser> atB = (List<JsonUmUser>) users.users(ADMIN, null, ORG_B).getEntity();
        assertEquals(List.of("frank"), atB.stream().map(JsonUmUser::getName).toList(), "a deleted assignment doesn't count");
        @SuppressWarnings("unchecked")
        List<JsonUmUser> everyone = (List<JsonUmUser>) users.users(ADMIN, null, null).getEntity();
        assertTrue(everyone.size() >= 2);
    }

    // ------------------------------------------------------------------ who may write

    @Test
    void everyWriteIsAdminOnlyAndNoReadIs() {
        for (Class<?> c : List.of(ApplicationEndpoint.class, ApplicationPolicyEndpoint.class, DelegationEndpoint.class)) {
            int writes = 0;
            for (Method m : c.getDeclaredMethods()) {
                boolean write = m.isAnnotationPresent(POST.class) || m.isAnnotationPresent(DELETE.class);
                if (write) {
                    writes++;
                    assertNotNull(m.getAnnotation(RequiresAdmin.class), c.getSimpleName() + "." + m.getName());
                } else if (m.isAnnotationPresent(GET.class)) {
                    assertNull(m.getAnnotation(RequiresAdmin.class), c.getSimpleName() + "." + m.getName());
                }
            }
            assertTrue(writes >= 2, c.getSimpleName());
        }
    }
}
