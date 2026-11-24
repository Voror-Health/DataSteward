package org.voror.datasteward.endpoints;

import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.SecurityContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.voror.common.auth.RequiresAdmin;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.dal.DataStewardDb;
import org.voror.datasteward.dal.DpaDal;
import org.voror.datasteward.dal.DsaDal;
import org.voror.datasteward.dal.H2DataSteward;
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.enums.MapType;
import org.voror.datasteward.json.JsonDPA;
import org.voror.datasteward.json.JsonDSA;

import java.lang.reflect.Method;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DPA and DSA writes: POST with a uuid updates the core fields (legacy updateFromJson: a null date keeps the stored
 * one), POST /dsa/updateMappings sets the DSA's relationships, and every write is admin-only as legacy @RequiresAdmin.
 */
class AgreementEndpointWriteTest {

    private static final String ORG_A = "00000000-0000-0000-0000-0000000000b1";
    private static final String ORG_B = "00000000-0000-0000-0000-0000000000b2";
    private static final String REGION = "00000000-0000-0000-0000-0000000000b3";

    private final DpaEndpoint dpaEndpoint = new DpaEndpoint();
    private final DsaEndpoint dsaEndpoint = new DsaEndpoint();
    private final DpaDal dpaDal = new DpaDal();
    private final DsaDal dsaDal = new DsaDal();
    private final MasterMappingDal mappings = new MasterMappingDal();

    @BeforeEach
    void setUp() throws SQLException {
        H2DataSteward.install();
    }

    @AfterEach
    void tearDown() {
        H2DataSteward.uninstall();
    }

    private static void exec(String sql, Object... params) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql, params);
        }
    }

    private String createDpa() throws Exception {
        JsonDPA d = new JsonDPA();
        d.setName("Test DPA");
        d.setDescription("first");
        d.setDerivation("kept");
        d.setDsaStatusId((short) 1);
        d.setStartDate("2024-01-01");
        d.setEndDate("2030-12-31");
        Response r = dpaEndpoint.postDpa(null, d);
        assertEquals(201, r.getStatus());
        return (String) r.getEntity();
    }

    private String createDsa() throws Exception {
        JsonDSA d = new JsonDSA();
        d.setName("Test DSA");
        d.setDsaStatusId((short) 1);
        d.setConsentModelId((short) 0);
        d.setStartDate("2024-01-01");
        Response r = dsaEndpoint.postDsa(null, d);
        assertEquals(201, r.getStatus());
        return (String) r.getEntity();
    }

    @Test
    void postDpaWithUuidUpdatesCoreFieldsAndKeepsDatesWhenNull() throws Exception {
        String uuid = createDpa();
        JsonDPA edit = dpaDal.getDPA(uuid).orElseThrow();
        edit.setName("Renamed DPA");
        edit.setDescription(null);
        edit.setDsaStatusId((short) 0);
        edit.setStartDate(null);
        edit.setEndDate("2031-06-30");

        Response r = dpaEndpoint.postDpa(null, edit);
        assertEquals(200, r.getStatus());
        assertEquals(uuid, r.getEntity());

        JsonDPA read = dpaDal.getDPA(uuid).orElseThrow();
        assertEquals("Renamed DPA", read.getName());
        assertNull(read.getDescription());
        assertEquals("kept", read.getDerivation(), "fields the form does not show are sent back unchanged");
        assertEquals((short) 0, read.getDsaStatusId());
        assertEquals("2024-01-01", read.getStartDate(), "a null date keeps the stored one, as legacy");
        assertEquals("2031-06-30", read.getEndDate());
    }

    @Test
    void postDsaWithUuidUpdatesCoreFields() throws Exception {
        String uuid = createDsa();
        JsonDSA edit = dsaDal.getDSA(uuid).orElseThrow();
        edit.setName("Renamed DSA");
        edit.setDsaStatusId((short) 0);
        edit.setConsentModelId((short) 1);
        edit.setStartDate(null);
        edit.setEndDate("2029-01-01");

        assertEquals(200, dsaEndpoint.postDsa(null, edit).getStatus());
        JsonDSA read = dsaDal.getDSA(uuid).orElseThrow();
        assertEquals("Renamed DSA", read.getName());
        assertEquals((short) 0, read.getDsaStatusId());
        assertEquals((short) 1, read.getConsentModelId());
        assertEquals("2024-01-01", read.getStartDate());
        assertEquals("2029-01-01", read.getEndDate());
    }

    @Test
    void updateOfUnknownUuidIs404AndInsertsNothing() throws Exception {
        JsonDPA dpa = new JsonDPA();
        dpa.setUuid(UUID.randomUUID().toString());
        dpa.setName("Nobody");
        dpa.setDsaStatusId((short) 0);
        assertEquals(404, dpaEndpoint.postDpa(null, dpa).getStatus());
        assertTrue(dpaDal.getAllDPAs().isEmpty());

        JsonDSA dsa = new JsonDSA();
        dsa.setUuid(UUID.randomUUID().toString());
        dsa.setName("Nobody");
        dsa.setDsaStatusId((short) 0);
        assertEquals(404, dsaEndpoint.postDsa(null, dsa).getStatus());
        assertTrue(dsaDal.getAllDSAs().isEmpty());
        assertEquals(404, dsaEndpoint.updateMappings(null, dsa).getStatus());
    }

    @Test
    void dsaUpdateMappingsReplacesOnlyTheRelationshipsSent() throws Exception {
        String uuid = createDsa();
        short dsa = MapType.DATASHARINGAGREEMENT.getMapType();

        JsonDSA first = new JsonDSA();
        first.setUuid(uuid);
        first.setPublishers(Map.of(UUID.fromString(ORG_A), "A"));
        first.setSubscribers(Map.of(UUID.fromString(ORG_A), "A", UUID.fromString(ORG_B), "B"));
        first.setRegions(Map.of(UUID.fromString(REGION), "R"));
        assertEquals(200, dsaEndpoint.updateMappings(null, first).getStatus());

        assertEquals(List.of(ORG_A), mappings.getChildMappings(uuid, dsa, MapType.PUBLISHER.getMapType()));
        assertEquals(2, mappings.getChildMappings(uuid, dsa, MapType.SUBSCRIBER.getMapType()).size());
        assertEquals(List.of(REGION), mappings.getParentMappings(uuid, dsa, MapType.REGION.getMapType()),
                "a DSA is the child of its region");

        JsonDSA second = new JsonDSA();
        second.setUuid(uuid);
        second.setSubscribers(Map.of(UUID.fromString(ORG_B), "B"));
        assertEquals(200, dsaEndpoint.updateMappings(null, second).getStatus());

        assertEquals(List.of(ORG_B), mappings.getChildMappings(uuid, dsa, MapType.SUBSCRIBER.getMapType()));
        assertEquals(List.of(ORG_A), mappings.getChildMappings(uuid, dsa, MapType.PUBLISHER.getMapType()),
                "publishers were not sent, so they are unchanged");
        assertEquals(List.of(REGION), mappings.getParentMappings(uuid, dsa, MapType.REGION.getMapType()));
    }

    @Test
    void writesRequireAnAdminRoleAndReadsDoNot() throws Exception {
        Method[] writes = {
                DpaEndpoint.class.getMethod("postDpa", SecurityContext.class, JsonDPA.class),
                DpaEndpoint.class.getMethod("updateMappings", SecurityContext.class, JsonDPA.class),
                DsaEndpoint.class.getMethod("postDsa", SecurityContext.class, JsonDSA.class),
                DsaEndpoint.class.getMethod("updateMappings", SecurityContext.class, JsonDSA.class),
        };
        for (Method m : writes) {
            RequiresAdmin ra = m.getAnnotation(RequiresAdmin.class);
            assertNotNull(ra, m.getDeclaringClass().getSimpleName() + "." + m.getName() + " must be admin-only, as legacy");
            assertArrayEquals(new String[]{"vhp_ui_admin", "datasteward_admin"}, ra.value(), m.getName());
        }
        for (Class<?> c : new Class<?>[]{DpaEndpoint.class, DsaEndpoint.class}) {
            for (Method m : c.getMethods()) {
                if (m.isAnnotationPresent(jakarta.ws.rs.GET.class)) {
                    assertNull(m.getAnnotation(RequiresAdmin.class), m.getName() + ": reads stay open to signed-in users");
                }
            }
        }
    }
}
