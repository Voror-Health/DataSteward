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
import org.voror.datasteward.dal.H2DataSteward;
import org.voror.datasteward.dal.ProjectDal;
import org.voror.datasteward.json.JsonProject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.security.Principal;
import java.sql.SQLException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** ProjectEndpoint writes: validation, server-side authorisation, 404s, and the admin-only rule. */
class ProjectEndpointWriteTest {

    private static final UUID ORG_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");

    private final ProjectEndpoint endpoint = new ProjectEndpoint();
    private final ProjectDal dal = new ProjectDal();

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
            @Override public Principal getUserPrincipal() { return () -> name; }
            @Override public boolean isUserInRole(String role) { return roleSet.contains(role); }
            @Override public boolean isSecure() { return true; }
            @Override public String getAuthenticationScheme() { return "Bearer"; }
        };
    }

    private static final SecurityContext ADMIN = user("test.admin", ProjectEndpoint.ROLE_UI_ADMIN);

    private static JsonProject project() {
        JsonProject p = new JsonProject();
        p.setName("Feed");
        p.setProjectTypeId((short) 4);
        p.setProjectStatusId((short) 0);
        p.setStartDate("2026-01-01");
        p.setConfigName("subscriber x");
        return p;
    }

    @Test
    void createReturns201AndNormalisesConfigName() throws Exception {
        JsonProject p = project();
        p.setPublishers(Map.of(ORG_A, "A"));
        Response r = endpoint.postProject(ADMIN, p);
        assertEquals(201, r.getStatus());
        String uuid = (String) r.getEntity();
        JsonProject read = dal.getProject(uuid).orElseThrow();
        assertEquals("subscriber_x", read.getConfigName());
        assertNull(read.getAuthorisedBy(), "not ticked: not authorised");
        assertEquals(1, dal.getProjectsForPublisher(ORG_A.toString(), (short) 8, (short) 14).size(),
                "create also writes the maps it carries, as legacy saveProject did");
    }

    @Test
    void authorisedByIsTheSignedInUserNotWhatTheClientSent() throws Exception {
        JsonProject p = project();
        p.setAuthorisedBy("forged-user");
        p.setAuthorisedDate("2000-01-01T00:00");
        String uuid = (String) endpoint.postProject(ADMIN, p).getEntity();

        JsonProject read = dal.getProject(uuid).orElseThrow();
        assertEquals("test.admin", read.getAuthorisedBy());
        assertNotEquals("2000-01-01T00:00", read.getAuthorisedDate());
        assertNotNull(read.getAuthorisedDate());
    }

    @Test
    void editingKeepsTheOriginalAuthoriserAndUntickingClearsIt() throws Exception {
        JsonProject p = project();
        p.setAuthorisedBy("x");
        String uuid = (String) endpoint.postProject(user("first.admin", ProjectEndpoint.ROLE_UI_ADMIN), p).getEntity();
        String firstDate = dal.getProject(uuid).orElseThrow().getAuthorisedDate();

        JsonProject edit = dal.getProject(uuid).orElseThrow();
        edit.setName("Renamed");
        assertEquals(200, endpoint.postProject(ADMIN, edit).getStatus());
        JsonProject read = dal.getProject(uuid).orElseThrow();
        assertEquals("Renamed", read.getName());
        assertEquals("first.admin", read.getAuthorisedBy());
        assertEquals(firstDate, read.getAuthorisedDate());

        read.setAuthorisedBy(null);
        read.setAuthorisedDate(null);
        endpoint.postProject(ADMIN, read);
        JsonProject cleared = dal.getProject(uuid).orElseThrow();
        assertNull(cleared.getAuthorisedBy());
        assertNull(cleared.getAuthorisedDate());
    }

    @Test
    void updateOfUnknownProjectIs404() throws Exception {
        JsonProject p = project();
        p.setUuid(UUID.randomUUID().toString());
        assertEquals(404, endpoint.postProject(ADMIN, p).getStatus());
    }

    @Test
    void invalidProjectsAre400() throws Exception {
        JsonProject noName = project();
        noName.setName(" ");
        assertEquals(400, endpoint.postProject(ADMIN, noName).getStatus());

        JsonProject noStatus = project();
        noStatus.setProjectStatusId(null);
        assertEquals(400, endpoint.postProject(ADMIN, noStatus).getStatus());

        JsonProject backwards = project();
        backwards.setEndDate("2025-12-31");
        assertEquals("End date must come after start date", endpoint.postProject(ADMIN, backwards).getEntity());

        JsonProject badDate = project();
        badDate.setStartDate("01/01/2026");
        assertEquals(400, endpoint.postProject(ADMIN, badDate).getStatus());

        JsonProject longName = project();
        longName.setName("n".repeat(101));
        assertEquals(400, endpoint.postProject(ADMIN, longName).getStatus());

        assertEquals(400, endpoint.postProject(ADMIN, null).getStatus());
        assertTrue(dal.getAllProjects().isEmpty());
    }

    @Test
    void authoriserNameLongerThanTheColumnIs400() throws Exception {
        JsonProject p = project();
        p.setAuthorisedBy("x");
        Response r = endpoint.postProject(user("u".repeat(ProjectDal.AUTHORISED_BY_MAX_LENGTH + 1),
                ProjectEndpoint.ROLE_UI_ADMIN), p);
        assertEquals(400, r.getStatus());
    }

    @Test
    void updateMappingsChecksUuidAndProject() throws Exception {
        JsonProject none = new JsonProject();
        assertEquals(400, endpoint.updateMappings(ADMIN, none).getStatus());

        none.setUuid(UUID.randomUUID().toString());
        none.setPublishers(Map.of(ORG_A, "A"));
        assertEquals(404, endpoint.updateMappings(ADMIN, none).getStatus());

        String uuid = (String) endpoint.postProject(ADMIN, project()).getEntity();
        JsonProject maps = new JsonProject();
        maps.setUuid(uuid);
        maps.setPublishers(Map.of(ORG_A, "A"));
        Response r = endpoint.updateMappings(ADMIN, maps);
        assertEquals(200, r.getStatus());
        assertEquals(uuid, r.getEntity());
        assertEquals(uuid, dal.getProjectsForPublisher(ORG_A.toString(), (short) 8, (short) 14).get(0).getUuid());
        assertEquals("Feed", dal.getProject(uuid).orElseThrow().getName(), "core fields untouched");
    }

    // ------------------------------------------------------------ access rule

    @Test
    void writesRequireAnAdminRole() throws Exception {
        for (String name : new String[]{"postProject", "updateMappings"}) {
            Method m = ProjectEndpoint.class.getMethod(name, SecurityContext.class, JsonProject.class);
            RequiresAdmin ra = m.getAnnotation(RequiresAdmin.class);
            assertNotNull(ra, name + " must be admin-only, as legacy @RequiresAdmin");
            assertArrayEquals(new String[]{"vhp_ui_admin", "datasteward_admin"}, ra.value(), name);
        }
        assertNull(ProjectEndpoint.class.getMethod("getProject", SecurityContext.class, String.class, String.class)
                .getAnnotation(RequiresAdmin.class), "reads stay open to every signed-in DataSteward user");
    }

    @Test
    void adminFilterRejectsNonAdminsAndLetsAdminsThrough() throws Exception {
        Method post = ProjectEndpoint.class.getMethod("postProject", SecurityContext.class, JsonProject.class);

        ContainerRequestContext plainUser = mock(ContainerRequestContext.class);
        filter(post, user("reader", "vhp_ui_user")).filter(plainUser);
        ArgumentCaptor<Response> aborted = ArgumentCaptor.forClass(Response.class);
        verify(plainUser).abortWith(aborted.capture());
        assertEquals(403, aborted.getValue().getStatus());

        for (String role : new String[]{"vhp_ui_admin", "datasteward_admin"}) {
            ContainerRequestContext admin = mock(ContainerRequestContext.class);
            filter(post, user("admin", role)).filter(admin);
            verify(admin, never()).abortWith(any());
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
