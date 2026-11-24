package org.voror.datasteward.endpoints;

import jakarta.ws.rs.container.ContainerRequestContext;
import jakarta.ws.rs.container.ResourceInfo;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.voror.common.auth.RequiresAdmin;
import org.voror.common.auth.RequiresAdminFilter;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.dal.DataStewardDb;
import org.voror.datasteward.dal.H2DataSteward;
import org.voror.datasteward.dal.OrganisationDal;
import org.voror.datasteward.json.JsonOrganisation;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Principal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** OrganisationEndpoint writes: create/update/delete against H2, and the admin-only rule (legacy @RequiresAdmin). */
class OrganisationEndpointWriteTest {

    private static final String REGION = "00000000-0000-0000-0000-0000000000f1";
    private static final String DPA = "00000000-0000-0000-0000-0000000000f2";
    private static final String PROJECT = "00000000-0000-0000-0000-0000000000f3";

    private final OrganisationEndpoint endpoint = new OrganisationEndpoint();
    private final OrganisationDal dal = new OrganisationDal();

    @BeforeEach
    void setUp() throws SQLException {
        H2DataSteward.install();
    }

    @AfterEach
    void tearDown() {
        H2DataSteward.uninstall();
    }

    private static SecurityContext user(String name, String... roles) {
        Set<String> roleSet = Set.of(roles);
        return new SecurityContext() {
            @Override public Principal getUserPrincipal() { return name == null ? null : () -> name; }
            @Override public boolean isUserInRole(String role) { return roleSet.contains(role); }
            @Override public boolean isSecure() { return true; }
            @Override public String getAuthenticationScheme() { return name == null ? null : "Bearer"; }
        };
    }

    private static final SecurityContext ADMIN = user("test.admin", AdminRoles.UI_ADMIN);

    private static JsonOrganisation org(String name, String ods) {
        JsonOrganisation o = new JsonOrganisation();
        o.setName(name);
        o.setOdsCode(ods);
        o.setType((byte) 1);
        o.setIsService("0");
        o.setActive(true);
        o.setDateOfRegistration("2020-01-02");
        o.setSystemSupplierReference("ref");
        return o;
    }

    private static void exec(String sql, Object... params) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql, params);
        }
    }

    private static int count(String sql, Object... params) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, rs -> rs.getInt(1), params).get(0);
        }
    }

    private static void map(String child, int childType, String parent, int parentType) throws SQLException {
        exec("INSERT INTO master_mapping (child_uuid, child_map_type_id, parent_uuid, parent_map_type_id, is_default)"
                + " VALUES (?, ?, ?, ?, 0)", child, childType, parent, parentType);
    }

    private String create(String name, String ods) throws Exception {
        Response r = endpoint.postOrganisation(ADMIN, org(name, ods));
        assertEquals(201, r.getStatus());
        return (String) r.getEntity();
    }

    // ------------------------------------------------------------ create / update

    @Test
    void createWithoutUuidReturns201AndStoresTheRow() throws Exception {
        String uuid = create("Practice A", "A1");
        JsonOrganisation read = dal.getOrganisation(uuid).orElseThrow();
        assertEquals("Practice A", read.getName());
        assertEquals("A1", read.getOdsCode());
        assertTrue(read.isActive());
    }

    /** The add-organisation form sent no "active": new organisations came out inactive. GP Practice is type 0. */
    @Test
    void createFromJsonWithoutActiveIsActiveAndKeepsTypeZero() throws Exception {
        JsonOrganisation in = new com.fasterxml.jackson.databind.ObjectMapper().readValue(
                "{\"name\":\"Practice Z\",\"type\":0,\"dateOfRegistration\":\"2001-05-06\",\"isService\":\"0\"}",
                JsonOrganisation.class);
        Response r = endpoint.postOrganisation(ADMIN, in);
        assertEquals(201, r.getStatus());
        JsonOrganisation read = dal.getOrganisation((String) r.getEntity()).orElseThrow();
        assertTrue(read.isActive());
        assertEquals(0, read.getType());
        assertEquals("2001-05-06", read.getDateOfRegistration());
    }

    @Test
    void updateReplacesCoreFieldsAndKeepsDateWhenNull() throws Exception {
        String uuid = create("Practice A", "A1");
        JsonOrganisation edit = org("Practice A (renamed)", "A2");
        edit.setUuid(uuid);
        edit.setDateOfRegistration(null);
        edit.setSystemSupplierReference(null);
        edit.setActive(false);

        Response r = endpoint.postOrganisation(ADMIN, edit);
        assertEquals(200, r.getStatus());
        assertEquals(uuid, r.getEntity());
        JsonOrganisation read = dal.getOrganisation(uuid).orElseThrow();
        assertEquals("Practice A (renamed)", read.getName());
        assertEquals("A2", read.getOdsCode());
        assertFalse(read.isActive());
        assertNull(read.getSystemSupplierReference(), "fields sent empty are cleared, as legacy updateFromJson");
        assertEquals("2020-01-02", read.getDateOfRegistration(), "a null date keeps the stored one, as legacy");
        assertEquals(1, count("SELECT COUNT(*) FROM organisation"), "update, not a second insert");
    }

    @Test
    void updateDoesNotTouchMappingsOrAddresses() throws Exception {
        String uuid = create("Practice A", "A1");
        map(uuid, 1, REGION, 2);
        exec("INSERT INTO address (uuid, organisation_uuid, postcode) VALUES ('addr-1', ?, 'LS1')", uuid);
        JsonOrganisation edit = org("Renamed", "A1");
        edit.setUuid(uuid);
        assertEquals(200, endpoint.postOrganisation(ADMIN, edit).getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM master_mapping"));
        assertEquals(1, count("SELECT COUNT(*) FROM address"));
    }

    @Test
    void updateOfUnknownUuidIs404AndInsertsNothing() throws Exception {
        JsonOrganisation edit = org("Ghost", "G1");
        edit.setUuid("00000000-0000-0000-0000-000000000999");
        assertEquals(404, endpoint.postOrganisation(ADMIN, edit).getStatus());
        assertEquals(0, count("SELECT COUNT(*) FROM organisation"));
    }

    @Test
    void blankNameIs400() throws Exception {
        assertEquals(400, endpoint.postOrganisation(ADMIN, org(" ", "X")).getStatus());
        assertEquals(400, endpoint.postOrganisation(ADMIN, null).getStatus());
    }

    // ------------------------------------------------------------ delete

    @Test
    void deleteRemovesOrganisationAddressesAndEveryMappingNamingIt() throws Exception {
        String gone = create("Practice A", "A1");
        String kept = create("Practice B", "B1");
        exec("INSERT INTO address (uuid, organisation_uuid, postcode) VALUES ('addr-a', ?, 'LS1')", gone);
        exec("INSERT INTO address (uuid, organisation_uuid, postcode) VALUES ('addr-b', ?, 'LS2')", kept);
        map(gone, 1, REGION, 2);     // organisation in a region
        map(gone, 8, DPA, 5);        // publishing to a DPA
        map(gone, 8, PROJECT, 14);   // publisher of a project
        map(kept, 1, gone, 1);       // child of the deleted organisation (it is the parent here)
        map(kept, 1, REGION, 2);     // unrelated: stays

        Response r = endpoint.deleteOrganisations(ADMIN, List.of(gone));
        assertEquals(200, r.getStatus());

        assertTrue(dal.getOrganisation(gone).isEmpty());
        assertTrue(dal.getOrganisation(kept).isPresent());
        assertEquals(List.of("addr-b"), dal.getOrganisation(kept).orElseThrow().getAddresses().stream()
                .map(a -> a.getUuid()).toList());
        assertEquals(0, count("SELECT COUNT(*) FROM address WHERE organisation_uuid = ?", gone));
        assertEquals(0, count("SELECT COUNT(*) FROM master_mapping WHERE child_uuid = ? OR parent_uuid = ?", gone, gone));
        assertEquals(1, count("SELECT COUNT(*) FROM master_mapping"), "only the unrelated mapping is left");
    }

    @Test
    void deleteSeveralAtOnce() throws Exception {
        String a = create("A", "A1");
        String b = create("B", "B1");
        String c = create("C", "C1");
        assertEquals(200, endpoint.deleteOrganisations(ADMIN, List.of(a, b)).getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM organisation"));
        assertTrue(dal.getOrganisation(c).isPresent());
    }

    @Test
    void deleteWithoutUuidsIs400() throws Exception {
        create("A", "A1");
        assertEquals(400, endpoint.deleteOrganisations(ADMIN, null).getStatus());
        assertEquals(400, endpoint.deleteOrganisations(ADMIN, List.of()).getStatus());
        assertEquals(400, endpoint.deleteOrganisations(ADMIN, List.of(" ")).getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM organisation"));
    }

    // ------------------------------------------------------------ access rule

    @Test
    void writesRequireAnAdminRoleAndReadsDoNot() throws Exception {
        Method[] writes = {
                OrganisationEndpoint.class.getMethod("postOrganisation", SecurityContext.class, JsonOrganisation.class),
                OrganisationEndpoint.class.getMethod("updateMappings", SecurityContext.class, JsonOrganisation.class),
                OrganisationEndpoint.class.getMethod("deleteOrganisations", SecurityContext.class, List.class),
        };
        for (Method m : writes) {
            RequiresAdmin ra = m.getAnnotation(RequiresAdmin.class);
            assertNotNull(ra, m.getName() + " must be admin-only, as legacy @RequiresAdmin");
            assertArrayEquals(new String[]{"vhp_ui_admin", "datasteward_admin"}, ra.value(), m.getName());
        }
        for (Method m : OrganisationEndpoint.class.getMethods()) {
            if (m.isAnnotationPresent(jakarta.ws.rs.GET.class)) {
                assertNull(m.getAnnotation(RequiresAdmin.class), m.getName() + ": reads stay open to signed-in users");
            }
        }
    }

    @Test
    void adminFilterRejectsNonAdminsAndAnonymousCallers() throws Exception {
        Method delete = OrganisationEndpoint.class.getMethod("deleteOrganisations", SecurityContext.class, List.class);

        for (SecurityContext sc : new SecurityContext[]{user("reader", "vhp_ui_user"), user("svc", "vhp_service"),
                user(null)}) {
            ContainerRequestContext req = mock(ContainerRequestContext.class);
            filter(delete, sc).filter(req);
            ArgumentCaptor<Response> aborted = ArgumentCaptor.forClass(Response.class);
            verify(req).abortWith(aborted.capture());
            assertEquals(403, aborted.getValue().getStatus());
        }
        for (String role : new String[]{"vhp_ui_admin", "datasteward_admin"}) {
            ContainerRequestContext req = mock(ContainerRequestContext.class);
            filter(delete, user("admin", role)).filter(req);
            verify(req, never()).abortWith(any());
        }
    }

    private static RequiresAdminFilter filter(Method method, SecurityContext sc) throws Exception {
        ResourceInfo info = mock(ResourceInfo.class);
        when(info.getResourceMethod()).thenReturn(method);
        RequiresAdminFilter f = new RequiresAdminFilter();
        set(f, "resourceInfo", info);
        set(f, "securityContext", sc);
        return f;
    }

    private static void set(Object target, String field, Object value) throws Exception {
        Field f = target.getClass().getDeclaredField(field);
        f.setAccessible(true);
        f.set(target, value);
    }
}
