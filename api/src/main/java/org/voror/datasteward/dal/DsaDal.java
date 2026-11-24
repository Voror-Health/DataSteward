package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonDSA;

import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for {@code data_sharing_agreement}. Read-path port of
 * {@code RdbmsCoreDataSharingAgreementDal}. Relationship data (regions, publishers,
 * subscribers, projects, cohorts, dataSets, purposes/benefits, documents) is served via
 * the endpoint sub-resources using {@code master_mapping}; writes are a later increment.
 */
public class DsaDal {

    private static final String COLS =
            "uuid, name, description, derivation, dsa_status_id, consent_model_id, start_date, end_date";

    static final RowMapper<JsonDSA> CORE = rs -> {
        JsonDSA d = new JsonDSA();
        d.setUuid(rs.getString("uuid"));
        d.setName(rs.getString("name"));
        d.setDescription(rs.getString("description"));
        d.setDerivation(rs.getString("derivation"));
        d.setDsaStatusId(rs.getShort("dsa_status_id"));
        d.setConsentModelId(rs.getShort("consent_model_id"));
        Date start = rs.getDate("start_date");
        Date end = rs.getDate("end_date");
        d.setStartDate(start == null ? null : start.toString());
        d.setEndDate(end == null ? null : end.toString());
        return d;
    };

    public Optional<JsonDSA> getDSA(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM data_sharing_agreement WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    public List<JsonDSA> getDSAsFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM data_sharing_agreement WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }

    public List<JsonDSA> getAllDSAs() throws SQLException {
        String sql = "SELECT " + COLS + " FROM data_sharing_agreement ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE);
        }
    }

    public List<JsonDSA> search(String expression) throws SQLException {
        String like = "%" + (expression == null ? "" : expression) + "%";
        String sql = "SELECT " + COLS + " FROM data_sharing_agreement"
                + " WHERE name LIKE ? OR description LIKE ? ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, like, like);
        }
    }

    /** Insert a new DSA row. Generates a UUID if not already set. */
    public String saveDsa(JsonDSA dsa) throws SQLException {
        if (dsa.getUuid() == null || dsa.getUuid().isEmpty()) {
            dsa.setUuid(UUID.randomUUID().toString());
        }
        String sql = "INSERT INTO data_sharing_agreement ("
                + "uuid, name, description, derivation, dsa_status_id, consent_model_id, "
                + "start_date, end_date) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql,
                    dsa.getUuid(),
                    dsa.getName(),
                    dsa.getDescription(),
                    dsa.getDerivation(),
                    dsa.getDsaStatusId() != null ? dsa.getDsaStatusId().shortValue() : null,
                    dsa.getConsentModelId() != null ? dsa.getConsentModelId().shortValue() : null,
                    dsa.getStartDate() != null ? Date.valueOf(dsa.getStartDate()) : null,
                    dsa.getEndDate() != null ? Date.valueOf(dsa.getEndDate()) : null
            );
        }
        return dsa.getUuid();
    }

    /**
     * Replace an existing DSA's core columns (not its relationships). Port of legacy
     * {@code DataSharingAgreementEntity.updateFromJson}: every column is taken from {@code dsa}, except that a
     * null start or end date keeps the stored one. Returns false if there is no DSA with that uuid.
     */
    public boolean updateDsa(JsonDSA dsa) throws SQLException {
        String sql = "UPDATE data_sharing_agreement SET "
                + "name = ?, description = ?, derivation = ?, dsa_status_id = ?, consent_model_id = ?, "
                + "start_date = COALESCE(?, start_date), end_date = COALESCE(?, end_date) "
                + "WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).update(sql,
                    dsa.getName(),
                    dsa.getDescription(),
                    dsa.getDerivation(),
                    dsa.getDsaStatusId() != null ? dsa.getDsaStatusId().shortValue() : null,
                    dsa.getConsentModelId() != null ? dsa.getConsentModelId().shortValue() : null,
                    dsa.getStartDate() != null ? Date.valueOf(dsa.getStartDate()) : null,
                    dsa.getEndDate() != null ? Date.valueOf(dsa.getEndDate()) : null,
                    dsa.getUuid()
            ) > 0;
        }
    }
}
