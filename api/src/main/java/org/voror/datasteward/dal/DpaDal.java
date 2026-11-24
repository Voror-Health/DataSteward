package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonDPA;

import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for {@code data_processing_agreement}. Read-path port of
 * {@code RdbmsCoreDataProcessingAgreementDal}. Relationship data (regions, publishers,
 * cohorts, dataSets, purposes/benefits, documents) is served via the endpoint sub-resources
 * using {@code master_mapping}; writes are a later increment.
 */
public class DpaDal {

    private static final String COLS =
            "uuid, name, description, derivation, publisher_information, publisher_contract_information, "
            + "publisher_dataset, dsa_status_id, return_to_sender_policy, start_date, end_date";

    static final RowMapper<JsonDPA> CORE = rs -> {
        JsonDPA d = new JsonDPA();
        d.setUuid(rs.getString("uuid"));
        d.setName(rs.getString("name"));
        d.setDescription(rs.getString("description"));
        d.setDerivation(rs.getString("derivation"));
        d.setPublisherInformation(rs.getString("publisher_information"));
        d.setPublisherContractInformation(rs.getString("publisher_contract_information"));
        d.setPublisherDataset(rs.getString("publisher_dataset"));
        d.setDsaStatusId(rs.getShort("dsa_status_id"));
        d.setReturnToSenderPolicy(rs.getString("return_to_sender_policy"));
        Date start = rs.getDate("start_date");
        Date end = rs.getDate("end_date");
        d.setStartDate(start == null ? null : start.toString());
        d.setEndDate(end == null ? null : end.toString());
        return d;
    };

    public Optional<JsonDPA> getDPA(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM data_processing_agreement WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    public List<JsonDPA> getDPAsFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM data_processing_agreement WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }

    public List<JsonDPA> getAllDPAs() throws SQLException {
        String sql = "SELECT " + COLS + " FROM data_processing_agreement ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE);
        }
    }

    public List<JsonDPA> search(String expression) throws SQLException {
        String like = "%" + (expression == null ? "" : expression) + "%";
        String sql = "SELECT " + COLS + " FROM data_processing_agreement"
                + " WHERE name LIKE ? OR description LIKE ? ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, like, like);
        }
    }

    /** Insert a new DPA row. Generates a UUID if not already set. */
    public String saveDpa(JsonDPA dpa) throws SQLException {
        if (dpa.getUuid() == null || dpa.getUuid().isEmpty()) {
            dpa.setUuid(UUID.randomUUID().toString());
        }
        String sql = "INSERT INTO data_processing_agreement ("
                + "uuid, name, description, derivation, publisher_information, "
                + "publisher_contract_information, publisher_dataset, dsa_status_id, "
                + "return_to_sender_policy, start_date, end_date) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql,
                    dpa.getUuid(),
                    dpa.getName(),
                    dpa.getDescription(),
                    dpa.getDerivation(),
                    dpa.getPublisherInformation(),
                    dpa.getPublisherContractInformation(),
                    dpa.getPublisherDataset(),
                    dpa.getDsaStatusId() != null ? dpa.getDsaStatusId().shortValue() : null,
                    dpa.getReturnToSenderPolicy(),
                    dpa.getStartDate() != null ? Date.valueOf(dpa.getStartDate()) : null,
                    dpa.getEndDate() != null ? Date.valueOf(dpa.getEndDate()) : null
            );
        }
        return dpa.getUuid();
    }

    /**
     * Replace an existing DPA's core columns (not its relationships). Port of legacy
     * {@code DataProcessingAgreementEntity.updateFromJson}: every column is taken from {@code dpa}, except that a
     * null start or end date keeps the stored one. Returns false if there is no DPA with that uuid.
     */
    public boolean updateDpa(JsonDPA dpa) throws SQLException {
        String sql = "UPDATE data_processing_agreement SET "
                + "name = ?, description = ?, derivation = ?, publisher_information = ?, "
                + "publisher_contract_information = ?, publisher_dataset = ?, dsa_status_id = ?, "
                + "return_to_sender_policy = ?, start_date = COALESCE(?, start_date), end_date = COALESCE(?, end_date) "
                + "WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).update(sql,
                    dpa.getName(),
                    dpa.getDescription(),
                    dpa.getDerivation(),
                    dpa.getPublisherInformation(),
                    dpa.getPublisherContractInformation(),
                    dpa.getPublisherDataset(),
                    dpa.getDsaStatusId() != null ? dpa.getDsaStatusId().shortValue() : null,
                    dpa.getReturnToSenderPolicy(),
                    dpa.getStartDate() != null ? Date.valueOf(dpa.getStartDate()) : null,
                    dpa.getEndDate() != null ? Date.valueOf(dpa.getEndDate()) : null,
                    dpa.getUuid()
            ) > 0;
        }
    }
}
