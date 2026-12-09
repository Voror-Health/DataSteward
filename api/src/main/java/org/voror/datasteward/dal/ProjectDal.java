package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.enums.MapType;
import org.voror.datasteward.json.JsonProject;

import java.sql.Connection;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for the {@code project} (data-sharing project) table. Read-path port of
 * {@code RdbmsCoreProjectDal} core methods, plus the distribution-project lookup the Queue Reader's
 * protocol step needs ({@link #getProjectsForPublisher} + {@link #isValidDistributionProject}). The
 * composite {@code getFullProjectJson} and the publisher-active-check methods are a later increment;
 * relationship data is served via the endpoint sub-resources.
 *
 * <p>Writes ({@link #createProject}, {@link #updateProject}, {@link #updateProjectMappings}) port legacy
 * {@code ProjectDAL.saveProject/updateProject} and {@code MasterMappingDAL.updateProjectMappings}; each runs in
 * one transaction. The legacy UI audit trail ({@code addToAuditTrail}) is not ported.</p>
 */
public class ProjectDal {

    private static final String COLS =
            "uuid, name, lead_user, technical_lead_user, consent_model_id, deidentification_level, "
            + "project_type_id, security_infrastructure_id, ip_address, summary, business_case, "
            + "business_case_status, objectives, security_architecture_id, storage_protocol_id, "
            + "flow_schedule_id, project_status_id, start_date, end_date, "
            + "config_name, authorised_by, authorised_date";

    /** {@code project_type} of a distribution project (legacy DSM value). */
    static final short DISTRIBUTION_PROJECT_TYPE = 4;
    /** {@code dsa_status} "Active" (legacy DSM value, as used for DPAs). */
    static final short ACTIVE_STATUS = 0;

    private static Short shortOrNull(ResultSet rs, String col) throws SQLException {
        return rs.getObject(col) == null ? null : rs.getShort(col);
    }

    static final RowMapper<JsonProject> CORE = rs -> {
        JsonProject p = new JsonProject();
        p.setUuid(rs.getString("uuid"));
        p.setName(rs.getString("name"));
        p.setLeadUser(rs.getString("lead_user"));
        p.setTechnicalLeadUser(rs.getString("technical_lead_user"));
        p.setConsentModelId(shortOrNull(rs, "consent_model_id"));
        p.setDeidentificationLevel(shortOrNull(rs, "deidentification_level"));
        p.setProjectTypeId(shortOrNull(rs, "project_type_id"));
        p.setSecurityInfrastructureId(shortOrNull(rs, "security_infrastructure_id"));
        p.setIpAddress(rs.getString("ip_address"));
        p.setSummary(rs.getString("summary"));
        p.setBusinessCase(rs.getString("business_case"));
        p.setBusinessCaseStatus(shortOrNull(rs, "business_case_status"));
        p.setObjectives(rs.getString("objectives"));
        p.setSecurityArchitectureId(shortOrNull(rs, "security_architecture_id"));
        p.setStorageProtocolId(shortOrNull(rs, "storage_protocol_id"));
        p.setFlowScheduleId(shortOrNull(rs, "flow_schedule_id"));
        p.setProjectStatusId(shortOrNull(rs, "project_status_id"));
        Date start = rs.getDate("start_date");
        Date end = rs.getDate("end_date");
        p.setStartDate(start == null ? null : start.toString());
        p.setEndDate(end == null ? null : end.toString());
        p.setConfigName(rs.getString("config_name"));
        p.setAuthorisedBy(rs.getString("authorised_by"));
        Timestamp authorised = rs.getTimestamp("authorised_date");
        p.setAuthorisedDate(authorised == null ? null : authorised.toLocalDateTime().toString());
        return p;
    };

    public Optional<JsonProject> getProject(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM project WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    public List<JsonProject> getProjectsFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM project WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }

    public List<JsonProject> getAllProjects() throws SQLException {
        String sql = "SELECT " + COLS + " FROM project ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE);
        }
    }

    public List<JsonProject> search(String expression) throws SQLException {
        String like = "%" + (expression == null ? "" : expression) + "%";
        String sql = "SELECT " + COLS + " FROM project WHERE name LIKE ? OR summary LIKE ? ORDER BY name";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, like, like);
        }
    }

    /**
     * Projects an organisation publishes to (master_mapping PUBLISHER -> PROJECT), as legacy
     * {@code RdbmsCoreProjectDal.getValidDistributionProjectsForPublisher} reads them before filtering.
     */
    public List<JsonProject> getProjectsForPublisher(String organisationUuid, short publisherMapType,
                                                     short projectMapType) throws SQLException {
        String sql = "SELECT " + COLS + " FROM project WHERE uuid IN ("
                + "SELECT parent_uuid FROM master_mapping"
                + " WHERE child_uuid = ? AND child_map_type_id = ? AND parent_map_type_id = ?)";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, organisationUuid, publisherMapType, projectMapType);
        }
    }

    /**
     * The legacy DSM rule for a project the protocol step distributes to (same checks as
     * {@code RdbmsCoreProjectDal.getValidDistributionProjectsForPublisher}): a distribution project, active,
     * started on or before {@code today}, ending after {@code today} (or open-ended), and authorised.
     */
    public static boolean isValidDistributionProject(JsonProject p, LocalDate today) {
        if (p.getProjectTypeId() == null || p.getProjectTypeId() != DISTRIBUTION_PROJECT_TYPE) {
            return false;
        }
        return isActiveProject(p, today);
    }

    /**
     * The legacy DSM rule for an active project of any type ({@code RdbmsCoreProjectDal.isProjectActive}, used by
     * {@code getPublishersForProjectWithActiveCheck}; added for vhp-getrecord-api 2026-12-07): active status,
     * started on or before {@code today}, ending after {@code today} (or open-ended), and authorised.
     */
    public static boolean isActiveProject(JsonProject p, LocalDate today) {
        if (p.getProjectStatusId() == null || p.getProjectStatusId() != ACTIVE_STATUS) {
            return false;
        }
        if (p.getStartDate() == null || LocalDate.parse(p.getStartDate()).isAfter(today)) {
            return false;
        }
        if (p.getEndDate() != null && !LocalDate.parse(p.getEndDate()).isAfter(today)) {
            return false;
        }
        return p.getAuthorisedBy() != null && p.getAuthorisedDate() != null;
    }

    // ---------------------------------------------------------------- writes

    /** Width of {@code project.authorised_by} after {@code deploy/migrations/2026-11-17_project_authorised_by_username.sql}. */
    public static final int AUTHORISED_BY_MAX_LENGTH = 100;

    private static final String INSERT = "INSERT INTO project (" + COLS + ") VALUES ("
            + "?, ".repeat((int) COLS.chars().filter(ch -> ch == ',').count()) + "?)";

    private static final String UPDATE = "UPDATE project SET "
            + "name = ?, lead_user = ?, technical_lead_user = ?, consent_model_id = ?, deidentification_level = ?, "
            + "project_type_id = ?, security_infrastructure_id = ?, ip_address = ?, summary = ?, business_case = ?, "
            + "business_case_status = ?, objectives = ?, security_architecture_id = ?, storage_protocol_id = ?, "
            + "flow_schedule_id = ?, project_status_id = ?, start_date = ?, end_date = ?, "
            + "config_name = ?, authorised_by = ?, authorised_date = ? WHERE uuid = ?";

    @FunctionalInterface
    private interface SqlWork<T> {
        T run(SqlExecutor sql) throws SQLException;
    }

    private static <T> T inTransaction(SqlWork<T> work) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            boolean autoCommit = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                T result = work.run(new SqlExecutor(c));
                c.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(autoCommit);
            }
        }
    }

    /** Column values in {@link #COLS} order, without {@code uuid}. */
    private static Object[] coreValues(JsonProject p) {
        return new Object[]{
                p.getName(),
                p.getLeadUser(),
                p.getTechnicalLeadUser(),
                p.getConsentModelId(),
                p.getDeidentificationLevel(),
                p.getProjectTypeId(),
                p.getSecurityInfrastructureId(),
                p.getIpAddress(),
                p.getSummary(),
                p.getBusinessCase(),
                p.getBusinessCaseStatus(),
                p.getObjectives(),
                // NOT NULL in the schema; legacy ProjectEntity held these two as primitive shorts, so a missing
                // value was saved as 0 ("TLS/MA", "Audit Only").
                p.getSecurityArchitectureId() == null ? (short) 0 : p.getSecurityArchitectureId(),
                p.getStorageProtocolId() == null ? (short) 0 : p.getStorageProtocolId(),
                p.getFlowScheduleId(),
                p.getProjectStatusId(),
                p.getStartDate() == null ? null : Date.valueOf(LocalDate.parse(p.getStartDate())),
                p.getEndDate() == null ? null : Date.valueOf(LocalDate.parse(p.getEndDate())),
                p.getConfigName(),
                p.getAuthorisedBy(),
                p.getAuthorisedDate() == null ? null : Timestamp.valueOf(LocalDateTime.parse(p.getAuthorisedDate()))
        };
    }

    /**
     * Insert a new project (a uuid is assigned if it has none) and any relationship maps it carries, as legacy
     * {@code ProjectDAL.saveProject} did. Returns the uuid.
     */
    public String createProject(JsonProject p) throws SQLException {
        if (p.getUuid() == null || p.getUuid().isBlank()) {
            p.setUuid(UUID.randomUUID().toString());
        }
        Object[] core = coreValues(p);
        Object[] params = new Object[core.length + 1];
        params[0] = p.getUuid();
        System.arraycopy(core, 0, params, 1, core.length);
        return inTransaction(sql -> {
            sql.update(INSERT, params);
            writeMappings(sql, p);
            return p.getUuid();
        });
    }

    /**
     * Replace the core columns of an existing project (as legacy {@code ProjectEntity.updateFromJson}: every
     * column is written, so callers send the whole project). Relationship maps are ignored. Returns false if
     * there is no project with that uuid.
     */
    public boolean updateProject(JsonProject p) throws SQLException {
        Object[] core = coreValues(p);
        Object[] params = new Object[core.length + 1];
        System.arraycopy(core, 0, params, 0, core.length);
        params[core.length] = p.getUuid();
        return inTransaction(sql -> sql.update(UPDATE, params) > 0);
    }

    /**
     * Set the project's relationships from the maps it carries (a null map is left alone, an empty one clears
     * that relationship). Core columns are not touched. Returns false if there is no project with that uuid.
     */
    public boolean updateProjectMappings(JsonProject p) throws SQLException {
        return inTransaction(sql -> {
            if (sql.queryOne("SELECT uuid FROM project WHERE uuid = ?", rs -> rs.getString(1), p.getUuid()).isEmpty()) {
                return false;
            }
            writeMappings(sql, p);
            return true;
        });
    }

    /**
     * The legacy {@code MasterMappingDAL.updateProjectMappings} map types: the project (PROJECT=14) is the parent
     * of its publishers (8), subscribers (9), cohorts (6) and data sets (7), and the child of its DSAs (3).
     */
    private static void writeMappings(SqlExecutor sql, JsonProject p) throws SQLException {
        short project = MapType.PROJECT.getMapType();
        String uuid = p.getUuid();
        if (p.getPublishers() != null) {
            MasterMappingDal.replaceChildMappings(sql, uuid, project, MapType.PUBLISHER.getMapType(), keys(p.getPublishers()));
        }
        if (p.getSubscribers() != null) {
            MasterMappingDal.replaceChildMappings(sql, uuid, project, MapType.SUBSCRIBER.getMapType(), keys(p.getSubscribers()));
        }
        if (p.getCohorts() != null) {
            MasterMappingDal.replaceChildMappings(sql, uuid, project, MapType.COHORT.getMapType(), keys(p.getCohorts()));
        }
        if (p.getDataSets() != null) {
            MasterMappingDal.replaceChildMappings(sql, uuid, project, MapType.DATASET.getMapType(), keys(p.getDataSets()));
        }
        if (p.getDsas() != null) {
            MasterMappingDal.replaceParentMappings(sql, uuid, project, MapType.DATASHARINGAGREEMENT.getMapType(), keys(p.getDsas()));
        }
    }

    private static List<String> keys(Map<UUID, String> map) {
        return map.keySet().stream().map(UUID::toString).toList();
    }

    /**
     * Config name as the legacy editor stored it: spaces become underscores (legacy replaced them as you typed;
     * here the server does it too, for every run of whitespace). Blank becomes null.
     */
    public static String normaliseConfigName(String configName) {
        if (configName == null) {
            return null;
        }
        String trimmed = configName.trim();
        return trimmed.isEmpty() ? null : trimmed.replaceAll("\\s+", "_");
    }

    /**
     * Decide {@code authorised_by}/{@code authorised_date} on save. The client only says whether the project is
     * authorised (either field set means yes); the server fills in who and when, so they can't be forged:
     * <ul>
     *   <li>not authorised: both cleared (legacy: unticking "authorised?" cleared both);</li>
     *   <li>authorised and already authorised in the database: the stored values are kept;</li>
     *   <li>newly authorised: {@code currentUser} (the Casdoor user name) and {@code now}.</li>
     * </ul>
     */
    public static void applyAuthorisation(JsonProject incoming, JsonProject existing, String currentUser,
                                          LocalDateTime now) {
        boolean wantsAuthorised = incoming.getAuthorisedBy() != null || incoming.getAuthorisedDate() != null;
        if (!wantsAuthorised) {
            incoming.setAuthorisedBy(null);
            incoming.setAuthorisedDate(null);
        } else if (existing != null && existing.getAuthorisedBy() != null && existing.getAuthorisedDate() != null) {
            incoming.setAuthorisedBy(existing.getAuthorisedBy());
            incoming.setAuthorisedDate(existing.getAuthorisedDate());
        } else {
            incoming.setAuthorisedBy(currentUser);
            incoming.setAuthorisedDate(now.truncatedTo(ChronoUnit.SECONDS).toString());
        }
    }
}
