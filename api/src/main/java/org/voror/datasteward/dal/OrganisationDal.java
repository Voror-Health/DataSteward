package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonOrganisation;

import java.sql.Connection;
import java.sql.Date;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for the {@code organisation} table (organisations and services).
 *
 * <p>Read-path port of {@code RdbmsCoreOrganisationDal}. The legacy search used a static
 * per-user in-memory cache with in-JVM sort/paginate; here the ordering and pagination are
 * pushed into SQL ({@code ORDER BY ... LIMIT ... OFFSET ...}), which is simpler and correct.
 * Writes (save/update/delete + {@code master_mapping} reconciliation) and the CCG/stats
 * queries are later increments.</p>
 */
public class OrganisationDal {

    private final AddressDal addressDal = new AddressDal();

    private static final String COLS =
            "uuid, name, alternative_name, ods_code, ico_code, ig_toolkit_status, "
            + "date_of_registration, registration_person, evidence_of_registration, "
            + "is_service, type, active, bulk_imported, bulk_item_updated, bulk_conflicted_with, "
            + "system_supplier_system_id, system_supplier_reference, system_supplier_sharing_activated";

    /** One organisation-type lookup row ({@code /organisationTypes}). */
    public record OrganisationTypeRow(short id, String organisationType) {
    }

    static final RowMapper<JsonOrganisation> CORE = rs -> {
        JsonOrganisation o = new JsonOrganisation();
        o.setUuid(rs.getString("uuid"));
        o.setName(rs.getString("name"));
        o.setAlternativeName(rs.getString("alternative_name"));
        o.setOdsCode(rs.getString("ods_code"));
        o.setIcoCode(rs.getString("ico_code"));
        o.setIgToolkitStatus(rs.getString("ig_toolkit_status"));
        Date reg = rs.getDate("date_of_registration");
        o.setDateOfRegistration(reg == null ? null : reg.toString());
        o.setRegistrationPerson(rs.getString("registration_person"));
        o.setEvidenceOfRegistration(rs.getString("evidence_of_registration"));
        // Legacy wire format keeps these boolean-ish flags as "1"/"0" strings.
        o.setIsService(String.valueOf(rs.getInt("is_service")));
        o.setBulkImported(String.valueOf(rs.getInt("bulk_imported")));
        o.setBulkItemUpdated(String.valueOf(rs.getInt("bulk_item_updated")));
        o.setBulkConflictedWith(rs.getString("bulk_conflicted_with"));
        o.setType(rs.getByte("type"));
        o.setActive(rs.getBoolean("active"));
        o.setSystemSupplierSystemId(
                rs.getObject("system_supplier_system_id") == null ? null : rs.getShort("system_supplier_system_id"));
        o.setSystemSupplierReference(rs.getString("system_supplier_reference"));
        o.setSystemSupplierSharingActivated(
                rs.getObject("system_supplier_sharing_activated") == null
                        ? null : (byte) rs.getInt("system_supplier_sharing_activated"));
        return o;
    };

    /** A single organisation with its addresses populated. */
    public Optional<JsonOrganisation> getOrganisation(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM organisation WHERE uuid = ?";
        JsonOrganisation org;
        try (Connection c = DataStewardDb.getConnection()) {
            Optional<JsonOrganisation> found = new SqlExecutor(c).queryOne(sql, CORE, uuid);
            if (found.isEmpty()) {
                return found;
            }
            org = found.get();
        }
        org.setAddresses(addressDal.getAddressesForOrganisation(uuid));
        return Optional.of(org);
    }

    /** Organisations whose UUID is in the supplied list (core fields, no addresses). */
    public List<JsonOrganisation> getOrganisationsFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM organisation WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }

    /**
     * Search organisations (or services) by name / ODS code / alternative name / ICO code,
     * ordered and paginated. Mirrors {@code RdbmsCoreOrganisationDal.searchOrganisations}:
     * the {@code organisationType} argument is accepted for API compatibility but the legacy
     * base search does not filter on it (use {@code /organisationByType} for that).
     */
    public List<JsonOrganisation> searchOrganisations(String expression, boolean searchServices,
                                                      Integer pageNumber, Integer pageSize,
                                                      String orderColumn, boolean descending) throws SQLException {
        String orderCol = "odsCode".equals(orderColumn) ? "ods_code" : "name";
        int page = (pageNumber == null || pageNumber < 1) ? 1 : pageNumber;
        int size = (pageSize == null || pageSize < 1) ? 20 : pageSize;
        int offset = (page - 1) * size;
        String like = "%" + (expression == null ? "" : expression) + "%";

        String sql = "SELECT " + COLS + " FROM organisation"
                + " WHERE is_service = ?"
                + " AND (name LIKE ? OR ods_code LIKE ? OR alternative_name LIKE ? OR ico_code LIKE ?)"
                + " ORDER BY " + orderCol + (descending ? " DESC" : " ASC")
                + " LIMIT " + size + " OFFSET " + offset;   // size/offset are validated ints

        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE,
                    searchServices ? 1 : 0, like, like, like, like);
        }
    }

    /**
     * Row count for the same filter {@link #searchOrganisations} applies — lets the frontend's
     * lazy-loaded DataTable show {@code totalRecords} (mirrors the legacy
     * {@code /organisation/searchCount} endpoint).
     */
    public int searchCount(String expression, boolean searchServices) throws SQLException {
        String like = "%" + (expression == null ? "" : expression) + "%";
        String sql = "SELECT COUNT(*) FROM organisation"
                + " WHERE is_service = ?"
                + " AND (name LIKE ? OR ods_code LIKE ? OR alternative_name LIKE ? OR ico_code LIKE ?)";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, rs -> rs.getInt(1),
                    searchServices ? 1 : 0, like, like, like, like).get(0);
        }
    }

    /** Organisations for a list of ODS codes. */
    public List<JsonOrganisation> getOrganisationsFromOdsList(List<String> odsCodes) throws SQLException {
        if (odsCodes == null || odsCodes.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = odsCodes.stream().map(o -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM organisation WHERE ods_code IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, odsCodes.toArray());
        }
    }

    /** Single organisation by ODS code (first match, or empty). */
    public Optional<JsonOrganisation> getOrganisationFromOdsCode(String odsCode) throws SQLException {
        String sql = "SELECT " + COLS + " FROM organisation WHERE ods_code = ? LIMIT 1";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, odsCode);
        }
    }

    /** Organisations of a given type (core fields, no addresses). */
    public List<JsonOrganisation> getOrganisationsByType(byte type) throws SQLException {
        String sql = "SELECT " + COLS + " FROM organisation WHERE type = ? ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, type);
        }
    }

    /** The organisation-type lookup rows (id + human name). */
    public List<OrganisationTypeRow> getOrganisationTypes() throws SQLException {
        String sql = "SELECT id, organisation_type FROM organisation_type ORDER BY id";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql,
                    rs -> new OrganisationTypeRow(rs.getShort("id"), rs.getString("organisation_type")));
        }
    }

    /** Insert a new organisation row. Generates a UUID if not already set. */
    public String saveOrganisation(JsonOrganisation org) throws SQLException {
        if (org.getUuid() == null || org.getUuid().isEmpty()) {
            org.setUuid(UUID.randomUUID().toString());
        }
        String sql = "INSERT INTO organisation ("
                + "uuid, name, alternative_name, ods_code, ico_code, ig_toolkit_status, "
                + "date_of_registration, registration_person, evidence_of_registration, "
                + "is_service, type, active, bulk_imported, bulk_item_updated, bulk_conflicted_with, "
                + "system_supplier_system_id, system_supplier_reference, system_supplier_sharing_activated) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";
        try (Connection c = DataStewardDb.getConnection()) {
            new SqlExecutor(c).update(sql,
                    org.getUuid(),
                    org.getName(),
                    org.getAlternativeName(),
                    org.getOdsCode(),
                    org.getIcoCode(),
                    org.getIgToolkitStatus(),
                    org.getDateOfRegistration() != null ? Date.valueOf(org.getDateOfRegistration()) : null,
                    org.getRegistrationPerson(),
                    org.getEvidenceOfRegistration(),
                    "1".equals(org.getIsService()) ? 1 : 0,
                    org.getType(),
                    org.isActive(),
                    "1".equals(org.getBulkImported()) ? 1 : 0,
                    "1".equals(org.getBulkItemUpdated()) ? 1 : 0,
                    org.getBulkConflictedWith(),
                    org.getSystemSupplierSystemId(),
                    org.getSystemSupplierReference(),
                    org.getSystemSupplierSharingActivated()
            );
        }
        return org.getUuid();
    }

    /**
     * Replace an existing organisation's core columns (not its addresses or relationships). Port of legacy
     * {@code OrganisationDAL.updateOrganisation(org, …, withMappings=false)} / {@code OrganisationEntity.updateFromJson}:
     * every column is taken from {@code org}, except that a null date of registration keeps the stored one.
     * Returns false if there is no organisation with that uuid.
     */
    public boolean updateOrganisation(JsonOrganisation org) throws SQLException {
        String sql = "UPDATE organisation SET "
                + "name = ?, alternative_name = ?, ods_code = ?, ico_code = ?, ig_toolkit_status = ?, "
                + "date_of_registration = COALESCE(?, date_of_registration), registration_person = ?, "
                + "evidence_of_registration = ?, is_service = ?, type = ?, active = ?, bulk_imported = ?, "
                + "bulk_item_updated = ?, bulk_conflicted_with = ?, system_supplier_system_id = ?, "
                + "system_supplier_reference = ?, system_supplier_sharing_activated = ? "
                + "WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).update(sql,
                    org.getName(),
                    org.getAlternativeName(),
                    org.getOdsCode(),
                    org.getIcoCode(),
                    org.getIgToolkitStatus(),
                    org.getDateOfRegistration() != null ? Date.valueOf(org.getDateOfRegistration()) : null,
                    org.getRegistrationPerson(),
                    org.getEvidenceOfRegistration(),
                    "1".equals(org.getIsService()) ? 1 : 0,
                    org.getType(),
                    org.isActive(),
                    "1".equals(org.getBulkImported()) ? 1 : 0,
                    "1".equals(org.getBulkItemUpdated()) ? 1 : 0,
                    org.getBulkConflictedWith(),
                    org.getSystemSupplierSystemId(),
                    org.getSystemSupplierReference(),
                    org.getSystemSupplierSharingActivated(),
                    org.getUuid()
            ) > 0;
        }
    }

    /**
     * Delete organisations (or services) with their addresses and every {@code master_mapping} row that names
     * them, in one transaction. Legacy {@code OrganisationDAL.deleteOrganisation} deleted the addresses but, through
     * a bug (its mapping clean-up only ran for a non-null new organisation), left the mapping rows behind; DataSteward
     * removes them so no region, DPA, DSA, project or parent/child link points at a missing organisation.
     */
    public void deleteOrganisations(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return;
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        Object[] ids = uuids.toArray();
        Object[] idsTwice = new Object[ids.length * 2];
        System.arraycopy(ids, 0, idsTwice, 0, ids.length);
        System.arraycopy(ids, 0, idsTwice, ids.length, ids.length);
        try (Connection c = DataStewardDb.getConnection()) {
            boolean autoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                SqlExecutor sql = new SqlExecutor(c);
                sql.update("DELETE FROM address WHERE organisation_uuid IN (" + placeholders + ")", ids);
                sql.update("DELETE FROM master_mapping WHERE child_uuid IN (" + placeholders + ")"
                        + " OR parent_uuid IN (" + placeholders + ")", idsTwice);
                sql.update("DELETE FROM organisation WHERE uuid IN (" + placeholders + ")", ids);
                c.commit();
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(autoCommit);
            }
        }
    }
}
