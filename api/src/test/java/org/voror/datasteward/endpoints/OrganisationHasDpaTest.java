package org.voror.datasteward.endpoints;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.dal.DataStewardDb;
import org.voror.datasteward.dal.H2DataSteward;

import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * {@code GET /organisation/hasDPA} follows the legacy DSM rule
 * ({@code RdbmsCoreDataProcessingAgreementDal.getDataProcessingAgreementsForOrganisation}): a PUBLISHER mapping to an
 * active DPA (status 0) whose dates cover today. The organisation's own active flag is not part of it.
 */
class OrganisationHasDpaTest {

    private static final String ORG = "00000000-0000-0000-0000-0000000000a1";
    private static final String DPA = "00000000-0000-0000-0000-0000000000a2";

    private final OrganisationEndpoint endpoint = new OrganisationEndpoint();

    @BeforeEach
    void setUp() throws SQLException {
        H2DataSteward.install();
        exec("INSERT INTO organisation (uuid, name, ods_code, is_service, type, active) VALUES (?, 'Emis 99', 'EMIS99', 0, 0, 1)", ORG);
        // child = organisation as PUBLISHER (8), parent = DPA (5)
        exec("INSERT INTO master_mapping (child_uuid, child_map_type_id, parent_uuid, parent_map_type_id, is_default)"
                + " VALUES (?, 8, ?, 5, 0)", ORG, DPA);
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

    private static void dpa(int status, LocalDate start, LocalDate end) throws SQLException {
        exec("INSERT INTO data_processing_agreement (uuid, dsa_status_id, start_date, end_date) VALUES (?, ?, ?, ?)",
                DPA, status, start == null ? null : Date.valueOf(start), end == null ? null : Date.valueOf(end));
    }

    private String hasDpa(String id) throws Exception {
        return (String) endpoint.hasDPA(null, id).getEntity();
    }

    @Test
    void activeDpaInDateIsTrueByOdsCodeAndUuid() throws Exception {
        dpa(0, LocalDate.now().minusYears(1), null);
        assertEquals("true", hasDpa("EMIS99"));
        assertEquals("true", hasDpa(ORG));
        assertEquals("true", hasDpa("{EMIS99}"));
        assertEquals("true", hasDpa("EMIS99_ABC"));
    }

    @Test
    void inactiveOrganisationStillHasItsDpaAsLegacy() throws Exception {
        dpa(0, null, null);
        exec("UPDATE organisation SET active = 0 WHERE uuid = ?", ORG);
        assertEquals("true", hasDpa("EMIS99"));
    }

    @Test
    void dpaIsValidOnItsEndDate() throws Exception {
        dpa(0, LocalDate.now().minusDays(10), LocalDate.now());
        assertEquals("true", hasDpa("EMIS99"));
    }

    @Test
    void inactiveExpiredOrFutureDpaIsFalse() throws Exception {
        dpa(1, null, null);
        assertEquals("false", hasDpa("EMIS99"));
        exec("UPDATE data_processing_agreement SET dsa_status_id = 0, end_date = ?", Date.valueOf(LocalDate.now().minusDays(1)));
        assertEquals("false", hasDpa("EMIS99"));
        exec("UPDATE data_processing_agreement SET end_date = NULL, start_date = ?", Date.valueOf(LocalDate.now().plusDays(1)));
        assertEquals("false", hasDpa("EMIS99"));
        assertEquals("false", hasDpa("OTHER1"));
    }
}
