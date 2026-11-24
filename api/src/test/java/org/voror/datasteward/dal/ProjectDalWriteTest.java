package org.voror.datasteward.dal;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonProject;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** ProjectDal writes against an in-memory H2 (MySQL mode) copy of the project / master_mapping tables. */
class ProjectDalWriteTest {

    private static final UUID ORG_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID ORG_B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID ORG_C = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    private static final UUID DSA = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final UUID COHORT = UUID.fromString("00000000-0000-0000-0000-0000000000c1");
    private static final UUID DATASET = UUID.fromString("00000000-0000-0000-0000-0000000000e1");

    private final ProjectDal dal = new ProjectDal();

    @BeforeEach
    void setUp() throws SQLException {
        H2DataSteward.install();
    }

    @AfterEach
    void tearDown() {
        H2DataSteward.uninstall();
    }

    private static JsonProject distribution() {
        JsonProject p = new JsonProject();
        p.setName("Feed to subscriber X");
        p.setProjectTypeId((short) 4);
        p.setProjectStatusId((short) 0);
        p.setStartDate("2026-01-01");
        p.setConfigName("subscriber_x");
        p.setAuthorisedBy("test.admin");
        p.setAuthorisedDate("2026-11-17T10:15:30");
        return p;
    }

    /** master_mapping rows as "child:childType->parent:parentType". */
    private static List<String> mappings() throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query("SELECT child_uuid, child_map_type_id, parent_uuid, parent_map_type_id"
                            + " FROM master_mapping ORDER BY child_map_type_id, child_uuid, parent_uuid",
                    rs -> rs.getString(1) + ":" + rs.getShort(2) + "->" + rs.getString(3) + ":" + rs.getShort(4));
        }
    }

    @Test
    void createInsertsEveryColumnAndAssignsUuid() throws SQLException {
        JsonProject p = distribution();
        p.setSummary("summary");
        p.setEndDate("2027-01-01");
        p.setLeadUser("lead");
        p.setBusinessCaseStatus((short) 1);
        String uuid = dal.createProject(p);

        assertNotNull(UUID.fromString(uuid));
        JsonProject read = dal.getProject(uuid).orElseThrow();
        assertEquals("Feed to subscriber X", read.getName());
        assertEquals("summary", read.getSummary());
        assertEquals("lead", read.getLeadUser());
        assertEquals((short) 4, read.getProjectTypeId());
        assertEquals((short) 0, read.getProjectStatusId());
        assertEquals((short) 1, read.getBusinessCaseStatus());
        assertEquals("2026-01-01", read.getStartDate());
        assertEquals("2027-01-01", read.getEndDate());
        assertEquals("subscriber_x", read.getConfigName());
        assertEquals("test.admin", read.getAuthorisedBy());
        assertEquals(LocalDateTime.of(2026, 11, 17, 10, 15, 30), LocalDateTime.parse(read.getAuthorisedDate()));
        // NOT NULL columns the legacy entity defaulted to 0
        assertEquals((short) 0, read.getSecurityArchitectureId());
        assertEquals((short) 0, read.getStorageProtocolId());
    }

    @Test
    void createWritesMappingsWithLegacyMapTypes() throws SQLException {
        JsonProject p = distribution();
        p.setPublishers(Map.of(ORG_A, "A"));
        p.setSubscribers(Map.of(ORG_B, "B"));
        p.setDsas(Map.of(DSA, "dsa"));
        p.setCohorts(Map.of(COHORT, "cohort"));
        p.setDataSets(Map.of(DATASET, "ds"));
        String uuid = dal.createProject(p);

        List<String> rows = mappings();
        assertTrue(rows.contains(uuid + ":14->" + DSA + ":3"), "project is the child of its DSA: " + rows);
        assertTrue(rows.contains(COHORT + ":6->" + uuid + ":14"), rows.toString());
        assertTrue(rows.contains(DATASET + ":7->" + uuid + ":14"), rows.toString());
        assertTrue(rows.contains(ORG_A + ":8->" + uuid + ":14"), "PUBLISHER(8) -> PROJECT(14): " + rows);
        assertTrue(rows.contains(ORG_B + ":9->" + uuid + ":14"), "SUBSCRIBER(9) -> PROJECT(14): " + rows);
        assertEquals(5, rows.size());
    }

    @Test
    void queueReaderLookupFindsAProjectCreatedHere() throws SQLException {
        JsonProject p = distribution();
        p.setPublishers(Map.of(ORG_A, "A"));
        String uuid = dal.createProject(p);

        List<JsonProject> found = dal.getProjectsForPublisher(ORG_A.toString(), (short) 8, (short) 14);
        assertEquals(1, found.size());
        assertEquals(uuid, found.get(0).getUuid());
        assertTrue(ProjectDal.isValidDistributionProject(found.get(0), LocalDate.of(2026, 11, 17)));
    }

    @Test
    void updateReplacesCoreColumnsButNotMappings() throws SQLException {
        JsonProject p = distribution();
        p.setPublishers(Map.of(ORG_A, "A"));
        String uuid = dal.createProject(p);

        JsonProject edit = distribution();
        edit.setUuid(uuid);
        edit.setName("Renamed");
        edit.setConfigName("subscriber_y");
        edit.setAuthorisedBy(null);
        edit.setAuthorisedDate(null);
        edit.setPublishers(Map.of(ORG_B, "B")); // ignored by updateProject
        assertTrue(dal.updateProject(edit));

        JsonProject read = dal.getProject(uuid).orElseThrow();
        assertEquals("Renamed", read.getName());
        assertEquals("subscriber_y", read.getConfigName());
        assertNull(read.getAuthorisedBy());
        assertNull(read.getAuthorisedDate());
        assertEquals(List.of(ORG_A + ":8->" + uuid + ":14"), mappings());
    }

    @Test
    void updateOfUnknownProjectReturnsFalse() throws SQLException {
        JsonProject p = distribution();
        p.setUuid(UUID.randomUUID().toString());
        assertFalse(dal.updateProject(p));
        assertTrue(dal.getAllProjects().isEmpty());
    }

    @Test
    void updateMappingsAddsRemovesAndKeeps() throws SQLException {
        JsonProject p = distribution();
        p.setPublishers(Map.of(ORG_A, "A", ORG_B, "B"));
        p.setSubscribers(Map.of(ORG_C, "C"));
        String uuid = dal.createProject(p);
        try (Connection c = DataStewardDb.getConnection(); Statement s = c.createStatement()) {
            s.execute("UPDATE master_mapping SET inserted_at = '2020-01-01 00:00:00'");
        }

        JsonProject maps = new JsonProject();
        maps.setUuid(uuid);
        maps.setPublishers(Map.of(ORG_B, "B", ORG_C, "C")); // drop A, keep B, add C
        // subscribers not sent: unchanged
        maps.setDsas(Map.of(DSA, "dsa"));
        assertTrue(dal.updateProjectMappings(maps));

        List<String> rows = mappings();
        assertEquals(Set.of(
                uuid + ":14->" + DSA + ":3",
                ORG_B + ":8->" + uuid + ":14",
                ORG_C + ":8->" + uuid + ":14",
                ORG_C + ":9->" + uuid + ":14"), Set.copyOf(rows));
        assertEquals(4, rows.size());

        try (Connection c = DataStewardDb.getConnection()) {
            String keptAt = new SqlExecutor(c).queryOne("SELECT inserted_at FROM master_mapping WHERE child_uuid = ?"
                    + " AND child_map_type_id = 8", rs -> rs.getString(1), ORG_B.toString()).orElseThrow();
            assertTrue(keptAt.startsWith("2020-01-01"), "an unchanged mapping is not re-inserted: " + keptAt);
        }

        JsonProject clear = new JsonProject();
        clear.setUuid(uuid);
        clear.setSubscribers(Map.of());
        assertTrue(dal.updateProjectMappings(clear));
        assertFalse(mappings().contains(ORG_C + ":9->" + uuid + ":14"), "an empty map clears the relationship");

        // core columns untouched
        assertEquals("Feed to subscriber X", dal.getProject(uuid).orElseThrow().getName());
    }

    @Test
    void updateMappingsOfUnknownProjectReturnsFalseAndWritesNothing() throws SQLException {
        JsonProject maps = new JsonProject();
        maps.setUuid(UUID.randomUUID().toString());
        maps.setPublishers(Map.of(ORG_A, "A"));
        assertFalse(dal.updateProjectMappings(maps));
        assertTrue(mappings().isEmpty());
    }

    @Test
    void failedCreateRollsBack() {
        JsonProject p = distribution();
        p.setProjectStatusId(null); // NOT NULL column
        p.setPublishers(Map.of(ORG_A, "A"));
        assertThrows(SQLException.class, () -> dal.createProject(p));
        assertDoesNotThrow(() -> assertTrue(mappings().isEmpty()));
    }

    // ------------------------------------------------------------ pure helpers

    @Test
    void configNameSpacesBecomeUnderscores() {
        assertEquals("subscriber_x", ProjectDal.normaliseConfigName("subscriber x"));
        assertEquals("a_b_c", ProjectDal.normaliseConfigName("  a b   c "));
        assertNull(ProjectDal.normaliseConfigName("   "));
        assertNull(ProjectDal.normaliseConfigName(null));
    }

    @Test
    void authorisingRecordsCurrentUserAndTimeNotTheClientsValues() {
        JsonProject in = distribution();
        in.setAuthorisedBy("someone-else");
        in.setAuthorisedDate("1999-01-01T00:00");
        ProjectDal.applyAuthorisation(in, null, "test.admin", LocalDateTime.of(2026, 11, 17, 12, 0, 1, 999));
        assertEquals("test.admin", in.getAuthorisedBy());
        assertEquals("2026-11-17T12:00:01", in.getAuthorisedDate());
    }

    @Test
    void stayingAuthorisedKeepsTheStoredAuthoriser() {
        JsonProject existing = distribution();
        existing.setAuthorisedBy("original");
        existing.setAuthorisedDate("2026-01-02T03:04:05");
        JsonProject in = distribution();
        in.setAuthorisedBy("test.admin");
        ProjectDal.applyAuthorisation(in, existing, "test.admin", LocalDateTime.now());
        assertEquals("original", in.getAuthorisedBy());
        assertEquals("2026-01-02T03:04:05", in.getAuthorisedDate());
    }

    @Test
    void unauthorisingClearsBoth() {
        JsonProject existing = distribution();
        JsonProject in = distribution();
        in.setAuthorisedBy(null);
        in.setAuthorisedDate(null);
        ProjectDal.applyAuthorisation(in, existing, "test.admin", LocalDateTime.now());
        assertNull(in.getAuthorisedBy());
        assertNull(in.getAuthorisedDate());
    }

    @Test
    void reAuthorisingAnUnauthorisedProjectUsesCurrentUser() {
        JsonProject existing = distribution();
        existing.setAuthorisedBy(null);
        existing.setAuthorisedDate(null);
        JsonProject in = distribution();
        in.setAuthorisedBy("x");
        ProjectDal.applyAuthorisation(in, existing, "test.admin", LocalDateTime.of(2026, 11, 17, 9, 0));
        assertEquals("test.admin", in.getAuthorisedBy());
        assertEquals("2026-11-17T09:00", in.getAuthorisedDate());
    }
}
