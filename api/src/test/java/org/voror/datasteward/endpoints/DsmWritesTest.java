package org.voror.datasteward.endpoints;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.ws.rs.DELETE;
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
import org.voror.datasteward.dal.MasterMappingDal;
import org.voror.datasteward.enums.MapType;
import org.voror.datasteward.json.JsonAuditEntry;
import org.voror.datasteward.json.JsonCohort;
import org.voror.datasteward.json.JsonDPA;
import org.voror.datasteward.json.JsonDataSet;
import org.voror.datasteward.json.JsonDocumentation;
import org.voror.datasteward.json.JsonPurpose;
import org.voror.datasteward.json.JsonRegion;

import java.lang.reflect.Method;
import java.security.Principal;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The 2026-11-18 DSM write gaps: deletes, cohort/data set create/edit/links, purposes and benefits, documents, admin-only
 * region writes and the audit trail.
 */
class DsmWritesTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();
    private static final String ORG = "00000000-0000-0000-0000-0000000000c1";
    private static final String REGION = "00000000-0000-0000-0000-0000000000c2";
    private static final String PROJECT = "00000000-0000-0000-0000-0000000000c3";
    private static final short DPA_TYPE = MapType.DATAPROCESSINGAGREEMENT.getMapType();

    private static final SecurityContext ALICE = new SecurityContext() {
        public Principal getUserPrincipal() {
            return () -> "alice";
        }

        public boolean isUserInRole(String role) {
            return true;
        }

        public boolean isSecure() {
            return true;
        }

        public String getAuthenticationScheme() {
            return "test";
        }
    };

    private final DpaEndpoint dpas = new DpaEndpoint();
    private final DsaEndpoint dsas = new DsaEndpoint();
    private final CohortEndpoint cohorts = new CohortEndpoint();
    private final DataSetEndpoint dataSets = new DataSetEndpoint();
    private final RegionEndpoint regions = new RegionEndpoint();
    private final AuditEndpoint audit = new AuditEndpoint();
    private final MasterMappingDal mappings = new MasterMappingDal();

    @BeforeEach
    void setUp() throws SQLException {
        H2DataSteward.install();
        exec("INSERT INTO organisation (uuid, name, ods_code, is_service, type, active) VALUES (?, 'Org C', 'ORGC', 0, 0, 1)", ORG);
        exec("INSERT INTO region (uuid, name) VALUES (?, 'Region C')", REGION);
        exec("INSERT INTO project (uuid, name, security_architecture_id, storage_protocol_id, project_status_id)"
                + " VALUES (?, 'Project C', 0, 0, 0)", PROJECT);
    }

    @AfterEach
    void tearDown() {
        H2DataSteward.uninstall();
    }

    // ------------------------------------------------------------------ helpers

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

    private String createDpa(String name) throws Exception {
        JsonDPA d = new JsonDPA();
        d.setName(name);
        d.setDsaStatusId((short) 0);
        Response r = dpas.postDpa(ALICE, d);
        assertEquals(201, r.getStatus());
        return (String) r.getEntity();
    }

    private static JsonPurpose purpose(String uuid, String title, String detail) {
        JsonPurpose p = new JsonPurpose();
        p.setUuid(uuid);
        p.setTitle(title);
        p.setDetail(detail);
        return p;
    }

    private static JsonDocumentation document(String filename, String data) {
        JsonDocumentation d = new JsonDocumentation();
        d.setFilename(filename);
        d.setFileData(data);
        return d;
    }

    private List<JsonPurpose> purposesOf(String dpaUuid) throws Exception {
        @SuppressWarnings("unchecked")
        List<JsonPurpose> list = (List<JsonPurpose>) dpas.getPurposes(ALICE, dpaUuid).getEntity();
        return list;
    }

    @SuppressWarnings("unchecked")
    private List<JsonAuditEntry> auditEntries() throws Exception {
        Map<String, Object> body = (Map<String, Object>) audit.list(ALICE, 1, 100, null, null, null).getEntity();
        return (List<JsonAuditEntry>) body.get("entries");
    }

    private JsonNode auditJson(JsonAuditEntry e) throws Exception {
        return MAPPER.readTree(((JsonAuditEntry) audit.detail(ALICE, e.getId()).getEntity()).getAuditJson());
    }

    // ------------------------------------------------------------------ deletes

    @Test
    void deleteDpaRemovesItsLinksPurposesAndUnsharedDocuments() throws Exception {
        String dpa = createDpa("Doomed");
        String other = createDpa("Survivor");
        JsonDPA links = new JsonDPA();
        links.setUuid(dpa);
        links.setPublishers(Map.of(UUID.fromString(ORG), "Org C"));
        links.setRegions(Map.of(UUID.fromString(REGION), "Region C"));
        links.setPurposes(List.of(purpose(null, "Care", "Direct care")));
        links.setBenefits(List.of(purpose(null, "Faster", "")));
        assertEquals(200, dpas.updateMappings(ALICE, links).getStatus());
        String onlyHere = (String) dpas.addDocument(ALICE, dpa, document("a.pdf", "data:application/pdf;base64,QQ==")).getEntity();
        String shared = (String) dpas.addDocument(ALICE, dpa, document("b.pdf", "data:application/pdf;base64,Qg==")).getEntity();
        exec("INSERT INTO master_mapping (child_uuid, child_map_type_id, parent_uuid, parent_map_type_id, is_default) VALUES (?, 12, ?, 5, 0)",
                shared, other);

        assertEquals(200, dpas.deleteDpas(ALICE, List.of(dpa)).getStatus());

        assertEquals(0, count("SELECT COUNT(*) FROM data_processing_agreement WHERE uuid = ?", dpa));
        assertEquals(0, count("SELECT COUNT(*) FROM master_mapping WHERE child_uuid = ? OR parent_uuid = ?", dpa, dpa));
        assertEquals(0, count("SELECT COUNT(*) FROM purpose"), "the DPA's purposes and benefits go with it");
        assertEquals(0, count("SELECT COUNT(*) FROM documentation WHERE uuid = ?", onlyHere));
        assertEquals(1, count("SELECT COUNT(*) FROM documentation WHERE uuid = ?", shared), "still attached to another DPA");
        assertEquals(1, count("SELECT COUNT(*) FROM data_processing_agreement WHERE uuid = ?", other));

        JsonAuditEntry entry = auditEntries().get(0);
        assertEquals(2, entry.getAuditType());
        assertEquals(17, entry.getItemType());
        assertEquals("alice", entry.getUserId());
        JsonNode json = auditJson(entry);
        assertEquals("Data processing agreement deleted", json.get("title").asText());
        assertEquals("Doomed", json.get("item").get("name").asText());
        String linksRemoved = json.get("Links removed").toString();
        assertTrue(linksRemoved.contains("PUBLISHER Org C (" + ORG + ")"), linksRemoved);
        assertTrue(linksRemoved.contains("REGION Region C (" + REGION + ")"), linksRemoved);
    }

    @Test
    void deleteValidatesAndReports404WhenNothingExists() throws Exception {
        assertEquals(400, dpas.deleteDpas(ALICE, List.of()).getStatus());
        assertEquals(400, dpas.deleteDpas(ALICE, null).getStatus());
        assertEquals(404, dsas.deleteDsas(ALICE, List.of(UUID.randomUUID().toString())).getStatus());
        assertEquals(404, regions.deleteRegions(ALICE, List.of(UUID.randomUUID().toString())).getStatus());
        assertTrue(auditEntries().isEmpty());
    }

    // ------------------------------------------------------------------ purposes and benefits

    @Test
    void purposesAreAddedEditedAndRemovedAndCannotBeTakenFromAnotherAgreement() throws Exception {
        String dpa = createDpa("P");
        String other = createDpa("Other");
        JsonDPA first = new JsonDPA();
        first.setUuid(other);
        first.setPurposes(List.of(purpose(null, "Theirs", "x")));
        dpas.updateMappings(ALICE, first);
        String theirs = purposesOf(other).get(0).getUuid();

        JsonDPA add = new JsonDPA();
        add.setUuid(dpa);
        add.setPurposes(List.of(purpose(null, "One", "first"), purpose(null, "Two", null), purpose(theirs, "Stolen", "")));
        assertEquals(200, dpas.updateMappings(ALICE, add).getStatus());
        List<JsonPurpose> mine = purposesOf(dpa);
        assertEquals(3, mine.size());
        assertTrue(mine.stream().noneMatch(p -> p.getUuid().equals(theirs)), "a uuid from another DPA makes a new purpose");
        assertEquals("Theirs", purposesOf(other).get(0).getTitle(), "the other DPA's purpose is untouched");
        assertEquals("", mine.stream().filter(p -> p.getTitle().equals("Two")).findFirst().orElseThrow().getDetail(),
                "a null detail is stored as '' (NOT NULL column)");

        String one = mine.stream().filter(p -> p.getTitle().equals("One")).findFirst().orElseThrow().getUuid();
        JsonDPA edit = new JsonDPA();
        edit.setUuid(dpa);
        edit.setPurposes(List.of(purpose(one, "One", "changed")));
        assertEquals(200, dpas.updateMappings(ALICE, edit).getStatus());
        mine = purposesOf(dpa);
        assertEquals(1, mine.size());
        assertEquals(one, mine.get(0).getUuid(), "edited in place");
        assertEquals("changed", mine.get(0).getDetail());
        assertEquals(2, count("SELECT COUNT(*) FROM purpose"), "removed purposes are deleted (one left here, one on the other DPA)");

        JsonNode json = auditJson(auditEntries().get(0));
        assertEquals("[\"One: first -> One: changed\"]", json.get("Purposes edited").toString());
        assertEquals(2, json.get("Purposes removed").size());
    }

    @Test
    void benefitsAreSeparateFromPurposesAndAreValidated() throws Exception {
        String dpa = createDpa("B");
        JsonDPA b = new JsonDPA();
        b.setUuid(dpa);
        b.setBenefits(List.of(purpose(null, "Better outcomes", "y")));
        assertEquals(200, dpas.updateMappings(ALICE, b).getStatus());
        assertTrue(purposesOf(dpa).isEmpty());
        assertEquals(1, mappings.getChildMappings(dpa, DPA_TYPE, MapType.BENEFIT.getMapType()).size());

        JsonDPA tooLong = new JsonDPA();
        tooLong.setUuid(dpa);
        tooLong.setPurposes(List.of(purpose(null, "x".repeat(51), "")));
        assertEquals(400, dpas.updateMappings(ALICE, tooLong).getStatus());
        JsonDPA noTitle = new JsonDPA();
        noTitle.setUuid(dpa);
        noTitle.setPurposes(List.of(purpose(null, " ", "")));
        assertEquals(400, dpas.updateMappings(ALICE, noTitle).getStatus());
    }

    // ------------------------------------------------------------------ documents

    @Test
    void documentsAreUploadedAndRemovedAndTheirDataIsNeverAudited() throws Exception {
        String dsa;
        org.voror.datasteward.json.JsonDSA d = new org.voror.datasteward.json.JsonDSA();
        d.setName("Doc DSA");
        d.setDsaStatusId((short) 0);
        dsa = (String) dsas.postDsa(ALICE, d).getEntity();

        Response r = dsas.addDocument(ALICE, dsa, document("plan.pdf", "data:application/pdf;base64,U0VDUkVU"));
        assertEquals(200, r.getStatus());
        String doc = (String) r.getEntity();
        assertEquals(1, count("SELECT COUNT(*) FROM documentation WHERE uuid = ? AND title = 'plan.pdf'", doc),
                "title defaults to the filename");
        assertEquals(List.of(doc), mappings.getChildMappings(dsa, MapType.DATASHARINGAGREEMENT.getMapType(), MapType.DOCUMENT.getMapType()));

        assertEquals(400, dsas.addDocument(ALICE, dsa, document("empty.pdf", "")).getStatus());
        assertEquals(400, dsas.addDocument(ALICE, dsa, document(" ", "data:,x")).getStatus());
        assertEquals(404, dsas.addDocument(ALICE, UUID.randomUUID().toString(), document("x.pdf", "data:,x")).getStatus());

        org.voror.datasteward.json.JsonDSA remove = new org.voror.datasteward.json.JsonDSA();
        remove.setUuid(dsa);
        remove.setDocumentations(new ArrayList<>());
        assertEquals(200, dsas.updateMappings(ALICE, remove).getStatus());
        assertEquals(0, count("SELECT COUNT(*) FROM documentation"));

        for (JsonAuditEntry e : auditEntries()) {
            String json = ((JsonAuditEntry) audit.detail(ALICE, e.getId()).getEntity()).getAuditJson();
            assertFalse(json.contains("U0VDUkVU"), "file data must not be copied into the audit trail");
        }
    }

    // ------------------------------------------------------------------ cohorts, data sets, regions

    @Test
    void cohortIsCreatedEditedLinkedAndDeleted() throws Exception {
        JsonCohort c = new JsonCohort();
        c.setName("  Diabetics ");
        c.setTechnicalDefinition("HbA1c > 48");
        Response created = cohorts.postCohort(ALICE, c);
        assertEquals(201, created.getStatus());
        String uuid = (String) created.getEntity();

        JsonCohort edit = new JsonCohort();
        edit.setUuid(uuid);
        edit.setName("Diabetics (T2)");
        edit.setDescription("Type 2");
        assertEquals(200, cohorts.postCohort(ALICE, edit).getStatus());
        JsonCohort read = (JsonCohort) cohorts.getCohort(ALICE, uuid, null).getEntity();
        assertEquals("Diabetics (T2)", read.getName());
        assertNull(read.getTechnicalDefinition(), "the whole row is replaced, as legacy updateFromJson");

        String dpa = createDpa("Linked DPA");
        JsonCohort links = new JsonCohort();
        links.setUuid(uuid);
        links.setDpas(Map.of(UUID.fromString(dpa), "Linked DPA"));
        links.setProjects(Map.of(UUID.fromString(PROJECT), "Project C"));
        links.setRegions(Map.of(UUID.fromString(REGION), "Region C"));
        assertEquals(200, cohorts.updateMappings(ALICE, links).getStatus());
        assertEquals(List.of(uuid), mappings.getChildMappings(dpa, DPA_TYPE, MapType.COHORT.getMapType()),
                "the cohort is the DPA's child, as on the DPA page");
        assertEquals(List.of(uuid), mappings.getChildMappings(PROJECT, MapType.PROJECT.getMapType(), MapType.COHORT.getMapType()));

        assertEquals(200, cohorts.deleteCohorts(ALICE, List.of(uuid)).getStatus());
        assertEquals(0, count("SELECT COUNT(*) FROM cohort"));
        assertEquals(0, count("SELECT COUNT(*) FROM master_mapping WHERE child_uuid = ?", uuid));

        assertEquals(400, cohorts.postCohort(ALICE, new JsonCohort()).getStatus());
        JsonCohort unknown = new JsonCohort();
        unknown.setUuid(UUID.randomUUID().toString());
        unknown.setName("x");
        assertEquals(404, cohorts.postCohort(ALICE, unknown).getStatus());
        assertEquals(404, cohorts.updateMappings(ALICE, unknown).getStatus());
    }

    @Test
    void dataSetIsCreatedAndDeleted() throws Exception {
        JsonDataSet d = new JsonDataSet();
        d.setName("Demographics");
        String uuid = (String) dataSets.postDataSet(ALICE, d).getEntity();
        assertEquals(1, count("SELECT COUNT(*) FROM dataset WHERE uuid = ?", uuid));
        assertEquals(200, dataSets.deleteDataSets(ALICE, List.of(uuid)).getStatus());
        assertEquals(0, count("SELECT COUNT(*) FROM dataset"));
    }

    @Test
    void regionIsUpdatedWithItsUuid() throws Exception {
        JsonRegion r = new JsonRegion();
        r.setUuid(REGION);
        r.setName("Region C renamed");
        r.setDescription("North");
        assertEquals(200, regions.postRegion(ALICE, r).getStatus());
        assertEquals(1, count("SELECT COUNT(*) FROM region WHERE name = 'Region C renamed' AND description = 'North'"));
        assertEquals(1, count("SELECT COUNT(*) FROM region"), "no second row");

        JsonRegion unknown = new JsonRegion();
        unknown.setUuid(UUID.randomUUID().toString());
        unknown.setName("x");
        assertEquals(404, regions.postRegion(ALICE, unknown).getStatus());
    }

    // ------------------------------------------------------------------ audit

    @Test
    void createEditAndLinksAreAuditedAndANoChangeEditIsNot() throws Exception {
        String dpa = createDpa("Audited");
        JsonDPA same = new JsonDPA();
        same.setUuid(dpa);
        same.setName("Audited");
        same.setDsaStatusId((short) 0);
        assertEquals(200, dpas.postDpa(ALICE, same).getStatus());
        assertEquals(1, auditEntries().size(), "saving without changes writes no audit row");

        same.setName("Audited 2");
        dpas.postDpa(ALICE, same);
        JsonDPA links = new JsonDPA();
        links.setUuid(dpa);
        links.setPublishers(Map.of(UUID.fromString(ORG), "Org C"));
        dpas.updateMappings(ALICE, links);
        dpas.updateMappings(ALICE, links);

        List<JsonAuditEntry> entries = auditEntries();
        assertEquals(3, entries.size(), "add, edit, links (the repeated link update changed nothing)");
        JsonNode linked = null;
        JsonNode edited = null;
        for (JsonAuditEntry e : entries) {
            JsonNode j = auditJson(e);
            if (j.has("Publishers added")) {
                linked = j;
            } else if (j.has("changes")) {
                edited = j;
            }
            assertEquals(dpa, e.getItemUuid());
        }
        assertNotNull(linked);
        assertEquals("[\"Org C (" + ORG + ")\"]", linked.get("Publishers added").toString());
        assertNotNull(edited);
        assertEquals("Audited", edited.get("changes").get("name").get("before").asText());
        assertEquals("Audited 2", edited.get("changes").get("name").get("after").asText());

        @SuppressWarnings("unchecked")
        Map<String, Object> filtered = (Map<String, Object>) audit.list(ALICE, 1, 10, 13, null, null).getEntity();
        assertEquals(0, filtered.get("count"), "item type filter");
        @SuppressWarnings("unchecked")
        Map<String, Object> byUser = (Map<String, Object>) audit.list(ALICE, 1, 2, null, "ali", null).getEntity();
        assertEquals(3, byUser.get("count"));
        assertEquals(2, ((List<?>) byUser.get("entries")).size(), "page size");
        assertNull(((List<JsonAuditEntry>) byUser.get("entries")).get(0).getAuditJson(), "list leaves the JSON out");
        assertEquals(404, audit.detail(ALICE, "nope").getStatus());
    }

    @Test
    void aMissingAuditTableDoesNotFailTheWrite() throws Exception {
        exec("DROP TABLE audit");
        assertNotNull(createDpa("Still saved"));
    }

    // ------------------------------------------------------------------ admin

    @Test
    void everyDsmWriteAndTheAuditTrailAreAdminOnly() {
        List<String> missing = new ArrayList<>();
        for (Class<?> c : List.of(CohortEndpoint.class, DataSetEndpoint.class, DpaEndpoint.class, DsaEndpoint.class,
                OrganisationEndpoint.class, ProjectEndpoint.class, RegionEndpoint.class, AuditEndpoint.class)) {
            for (Method m : c.getDeclaredMethods()) {
                boolean write = m.isAnnotationPresent(POST.class) || m.isAnnotationPresent(DELETE.class);
                boolean auditRead = c == AuditEndpoint.class && m.isAnnotationPresent(jakarta.ws.rs.GET.class);
                if ((write || auditRead)) {
                    RequiresAdmin ra = m.getAnnotation(RequiresAdmin.class);
                    if (ra == null || !List.of(ra.value()).containsAll(List.of("vhp_ui_admin", "datasteward_admin"))) {
                        missing.add(c.getSimpleName() + "." + m.getName());
                    }
                }
            }
        }
        assertEquals(List.of(), missing);
    }
}
