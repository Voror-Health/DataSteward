package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonDataSharingSummary;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for {@code data_sharing_summary}. There is no core {@code *DalI} for this
 * standalone entity (no {@code master_mapping} relationships), so this is built fresh from
 * the DSM {@code DataSharingSummaryEndpoint} behaviour. Writes are a later increment.
 */
public class DataSharingSummaryDal {

    private static final String COLS =
            "uuid, name, description, purpose, nature_of_information_id, schedule2_condition, "
            + "benefit_to_sharing, overview_of_data_items, format_type_id, data_subject_type_id, "
            + "nature_of_persons_accessing_data, review_cycle_id, review_date, start_date, "
            + "evidence_of_agreement";

    static final RowMapper<JsonDataSharingSummary> CORE = rs -> {
        JsonDataSharingSummary s = new JsonDataSharingSummary();
        s.setUuid(rs.getString("uuid"));
        s.setName(rs.getString("name"));
        s.setDescription(rs.getString("description"));
        s.setPurpose(rs.getString("purpose"));
        s.setNatureOfInformationId(rs.getShort("nature_of_information_id"));
        s.setSchedule2Condition(rs.getString("schedule2_condition"));
        s.setBenefitToSharing(rs.getString("benefit_to_sharing"));
        s.setOverviewOfDataItems(rs.getString("overview_of_data_items"));
        s.setFormatTypeId(rs.getShort("format_type_id"));
        s.setDataSubjectTypeId(rs.getShort("data_subject_type_id"));
        s.setNatureOfPersonsAccessingData(rs.getString("nature_of_persons_accessing_data"));
        s.setReviewCycleId(rs.getShort("review_cycle_id"));
        s.setReviewDate(rs.getDate("review_date"));
        s.setStartDate(rs.getDate("start_date"));
        s.setEvidenceOfAgreement(rs.getString("evidence_of_agreement"));
        return s;
    };

    public Optional<JsonDataSharingSummary> getSummary(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM data_sharing_summary WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    public List<JsonDataSharingSummary> getSummariesFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM data_sharing_summary WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }

    public List<JsonDataSharingSummary> getAllSummaries() throws SQLException {
        String sql = "SELECT " + COLS + " FROM data_sharing_summary ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE);
        }
    }
}
