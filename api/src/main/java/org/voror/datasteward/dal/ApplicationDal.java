package org.voror.datasteward.dal;

import org.voror.common.db.SqlExecutor;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Raw-SQL DAL for the User Manager configuration tables: {@code application}, {@code application_access_profile},
 * {@code application_policy}, {@code application_policy_attribute} and {@code job_category}. Port of legacy
 * {@code ApplicationDAL}, {@code ApplicationAccessProfileDAL}, {@code ApplicationPolicyDAL} and
 * {@code ApplicationPolicyAttributeDAL}.
 *
 * <p>Differences from legacy: an edit updates the row in place (legacy also wrote a deleted copy of the row under a new
 * id as history; the audit trail's before/after replaces that). Deleting an application also deletes its profiles, and
 * deleting a profile also removes it from every policy (legacy left them behind, hidden only by the joins). Deletes stay
 * soft ({@code is_deleted = 1}), as legacy.</p>
 */
public class ApplicationDal {

    static final String LIVE = "(is_deleted IS NULL OR is_deleted = 0)";

    public record Application(String id, String name, String description, String applicationTree, int profileCount) {
    }

    public record Profile(String id, String applicationId, String applicationName, String name, String description,
                          boolean superUser) {
    }

    public record Policy(String id, String name, String description, String jobCategoryId, String jobCategoryName,
                         int profileCount, int userCount, int projectCount) {
    }

    public record JobCategory(String id, String code, String name) {
    }

    private static <T> T read(Tx.Work<T> work) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return work.run(new SqlExecutor(c));
        }
    }

    // ------------------------------------------------------------------ applications

    private static final String APP_SELECT = "SELECT a.id, a.name, a.description, a.application_tree,"
            + " (SELECT COUNT(*) FROM application_access_profile p WHERE p.application_id = a.id"
            + " AND (p.is_deleted IS NULL OR p.is_deleted = 0)) AS profiles"
            + " FROM application a WHERE (a.is_deleted IS NULL OR a.is_deleted = 0)";

    private static Application app(java.sql.ResultSet rs) throws SQLException {
        return new Application(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getInt(5));
    }

    public List<Application> getApplications() throws SQLException {
        return read(sql -> sql.query(APP_SELECT + " ORDER BY a.name", ApplicationDal::app));
    }

    public Optional<Application> getApplication(String id) throws SQLException {
        return read(sql -> sql.queryOne(APP_SELECT + " AND a.id = ?", ApplicationDal::app, id));
    }

    /** The id of another live application with this name (names are what the apps look up), if any. */
    public Optional<String> applicationNamed(String name, String exceptId) throws SQLException {
        return read(sql -> sql.queryOne("SELECT id FROM application WHERE " + LIVE + " AND LOWER(name) = LOWER(?)"
                + " AND id <> ?", rs -> rs.getString(1), name, exceptId == null ? "" : exceptId));
    }

    public String createApplication(String name, String description, String tree) throws SQLException {
        String id = UUID.randomUUID().toString();
        Tx.run(sql -> sql.update("INSERT INTO application (id, name, description, application_tree, is_deleted)"
                + " VALUES (?, ?, ?, ?, 0)", id, name, description, tree));
        return id;
    }

    public boolean updateApplication(String id, String name, String description, String tree) throws SQLException {
        return Tx.run(sql -> sql.update("UPDATE application SET name = ?, description = ?, application_tree = ?"
                + " WHERE id = ? AND " + LIVE, name, description, tree, id)) > 0;
    }

    /** Soft-deletes the application, its profiles and their policy attributes. False if it was not there. */
    public boolean deleteApplication(String id) throws SQLException {
        return Tx.run(sql -> {
            if (sql.update("UPDATE application SET is_deleted = 1 WHERE id = ? AND " + LIVE, id) == 0) {
                return false;
            }
            sql.update("UPDATE application_policy_attribute SET is_deleted = 1 WHERE " + LIVE
                    + " AND application_access_profile_id IN (SELECT id FROM application_access_profile WHERE application_id = ?)", id);
            sql.update("UPDATE application_access_profile SET is_deleted = 1 WHERE application_id = ? AND " + LIVE, id);
            return true;
        });
    }

    // ------------------------------------------------------------------ access profiles

    private static final String PROFILE_SELECT = "SELECT p.id, p.application_id, a.name, p.name, p.description, p.super_user"
            + " FROM application_access_profile p JOIN application a ON a.id = p.application_id"
            + " WHERE (p.is_deleted IS NULL OR p.is_deleted = 0) AND (a.is_deleted IS NULL OR a.is_deleted = 0)";

    private static Profile profile(java.sql.ResultSet rs) throws SQLException {
        return new Profile(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getInt(6) == 1);
    }

    /** Live profiles of live applications; all of them when {@code applicationId} is null. */
    public List<Profile> getProfiles(String applicationId) throws SQLException {
        return read(sql -> applicationId == null
                ? sql.query(PROFILE_SELECT + " ORDER BY a.name, p.name", ApplicationDal::profile)
                : sql.query(PROFILE_SELECT + " AND p.application_id = ? ORDER BY p.name", ApplicationDal::profile, applicationId));
    }

    public Optional<Profile> getProfile(String id) throws SQLException {
        return read(sql -> sql.queryOne(PROFILE_SELECT + " AND p.id = ?", ApplicationDal::profile, id));
    }

    public Optional<String> profileNamed(String applicationId, String name, String exceptId) throws SQLException {
        return read(sql -> sql.queryOne("SELECT id FROM application_access_profile WHERE " + LIVE
                        + " AND application_id = ? AND LOWER(name) = LOWER(?) AND id <> ?",
                rs -> rs.getString(1), applicationId, name, exceptId == null ? "" : exceptId));
    }

    public String createProfile(String applicationId, String name, String description, boolean superUser) throws SQLException {
        String id = UUID.randomUUID().toString();
        Tx.run(sql -> sql.update("INSERT INTO application_access_profile (id, name, description, application_id, is_deleted,"
                + " super_user) VALUES (?, ?, ?, ?, 0, ?)", id, name, description, applicationId, superUser ? 1 : 0));
        return id;
    }

    /** Name, description and super-user flag; a profile can't move to another application. */
    public boolean updateProfile(String id, String name, String description, boolean superUser) throws SQLException {
        return Tx.run(sql -> sql.update("UPDATE application_access_profile SET name = ?, description = ?, super_user = ?"
                + " WHERE id = ? AND " + LIVE, name, description, superUser ? 1 : 0, id)) > 0;
    }

    /** Soft-deletes the profile and removes it from every policy. False if it was not there. */
    public boolean deleteProfile(String id) throws SQLException {
        return Tx.run(sql -> {
            if (sql.update("UPDATE application_access_profile SET is_deleted = 1 WHERE id = ? AND " + LIVE, id) == 0) {
                return false;
            }
            sql.update("UPDATE application_policy_attribute SET is_deleted = 1 WHERE application_access_profile_id = ? AND "
                    + LIVE, id);
            return true;
        });
    }

    /** Names of the live policies that grant the profile (shown before a delete). */
    public List<String> policiesWithProfile(String profileId) throws SQLException {
        return read(sql -> sql.query("SELECT DISTINCT ap.name FROM application_policy_attribute apa"
                + " JOIN application_policy ap ON ap.id = apa.application_policy_id"
                + " WHERE apa.application_access_profile_id = ? AND (apa.is_deleted IS NULL OR apa.is_deleted = 0)"
                + " AND (ap.is_deleted IS NULL OR ap.is_deleted = 0) ORDER BY ap.name", rs -> rs.getString(1), profileId));
    }

    // ------------------------------------------------------------------ policies

    private static final String POLICY_SELECT = "SELECT ap.id, ap.name, ap.description, ap.job_category_id, jc.name,"
            + " (SELECT COUNT(*) FROM application_policy_attribute apa"
            + "   JOIN application_access_profile p ON p.id = apa.application_access_profile_id"
            + "   JOIN application a ON a.id = p.application_id"
            + "   WHERE apa.application_policy_id = ap.id AND (apa.is_deleted IS NULL OR apa.is_deleted = 0)"
            + "   AND (p.is_deleted IS NULL OR p.is_deleted = 0) AND (a.is_deleted IS NULL OR a.is_deleted = 0)),"
            + " (SELECT COUNT(*) FROM user_application_policy uap WHERE uap.application_policy_id = ap.id),"
            + " (SELECT COUNT(*) FROM project_application_policy pap WHERE pap.application_policy_id = ap.id)"
            + " FROM application_policy ap LEFT JOIN job_category jc ON jc.id = ap.job_category_id"
            + " WHERE (ap.is_deleted IS NULL OR ap.is_deleted = 0)";

    private static Policy policy(java.sql.ResultSet rs) throws SQLException {
        return new Policy(rs.getString(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                rs.getInt(6), rs.getInt(7), rs.getInt(8));
    }

    public List<Policy> getPolicies() throws SQLException {
        return read(sql -> sql.query(POLICY_SELECT + " ORDER BY ap.name", ApplicationDal::policy));
    }

    public Optional<Policy> getPolicy(String id) throws SQLException {
        return read(sql -> sql.queryOne(POLICY_SELECT + " AND ap.id = ?", ApplicationDal::policy, id));
    }

    public Optional<String> policyNamed(String name, String exceptId) throws SQLException {
        return read(sql -> sql.queryOne("SELECT id FROM application_policy WHERE " + LIVE
                + " AND LOWER(name) = LOWER(?) AND id <> ?", rs -> rs.getString(1), name, exceptId == null ? "" : exceptId));
    }

    public String createPolicy(String name, String description, String jobCategoryId) throws SQLException {
        String id = UUID.randomUUID().toString();
        Tx.run(sql -> sql.update("INSERT INTO application_policy (id, name, description, job_category_id, is_deleted)"
                + " VALUES (?, ?, ?, ?, 0)", id, name, description, jobCategoryId));
        return id;
    }

    public boolean updatePolicy(String id, String name, String description, String jobCategoryId) throws SQLException {
        return Tx.run(sql -> sql.update("UPDATE application_policy SET name = ?, description = ?, job_category_id = ?"
                + " WHERE id = ? AND " + LIVE, name, description, jobCategoryId, id)) > 0;
    }

    /** Soft-deletes the policy and its attributes. The caller checks it is not in use. False if it was not there. */
    public boolean deletePolicy(String id) throws SQLException {
        return Tx.run(sql -> {
            if (sql.update("UPDATE application_policy SET is_deleted = 1 WHERE id = ? AND " + LIVE, id) == 0) {
                return false;
            }
            sql.update("UPDATE application_policy_attribute SET is_deleted = 1 WHERE application_policy_id = ? AND " + LIVE, id);
            return true;
        });
    }

    /** The live profiles a policy grants (of live applications). */
    public List<Profile> getPolicyProfiles(String policyId) throws SQLException {
        return read(sql -> getPolicyProfiles(sql, policyId));
    }

    private static List<Profile> getPolicyProfiles(SqlExecutor sql, String policyId) throws SQLException {
        return sql.query("SELECT p.id, p.application_id, a.name, p.name, p.description, p.super_user"
                        + " FROM application_policy_attribute apa"
                        + " JOIN application_access_profile p ON p.id = apa.application_access_profile_id"
                        + " JOIN application a ON a.id = p.application_id"
                        + " WHERE apa.application_policy_id = ? AND (apa.is_deleted IS NULL OR apa.is_deleted = 0)"
                        + " AND (p.is_deleted IS NULL OR p.is_deleted = 0) AND (a.is_deleted IS NULL OR a.is_deleted = 0)"
                        + " ORDER BY a.name, p.name", ApplicationDal::profile, policyId);
    }

    /**
     * Make the policy grant exactly {@code profileIds} (legacy {@code saveRoleTypeAccessProfiles} with added and
     * deleted rows). Unknown or deleted profile ids are an error (IllegalArgumentException), checked before anything
     * changes. Returns "added …" / "removed …" lines for the audit.
     */
    public List<String> replacePolicyProfiles(String policyId, List<String> profileIds) throws SQLException {
        return Tx.run(sql -> {
            Set<String> wanted = new LinkedHashSet<>(profileIds);
            List<Profile> wantedProfiles = new ArrayList<>();
            for (String id : wanted) {
                Optional<Profile> p = sql.queryOne(PROFILE_SELECT + " AND p.id = ?", ApplicationDal::profile, id);
                if (p.isEmpty()) {
                    throw new IllegalArgumentException("Unknown access profile " + id);
                }
                wantedProfiles.add(p.get());
            }
            List<Profile> current = getPolicyProfiles(sql, policyId);
            Set<String> currentIds = new LinkedHashSet<>();
            current.forEach(p -> currentIds.add(p.id()));
            List<String> changes = new ArrayList<>();
            for (Profile p : current) {
                if (!wanted.contains(p.id())) {
                    sql.update("UPDATE application_policy_attribute SET is_deleted = 1 WHERE application_policy_id = ?"
                            + " AND application_access_profile_id = ? AND " + LIVE, policyId, p.id());
                    changes.add("removed " + label(p));
                }
            }
            for (Profile p : wantedProfiles) {
                if (!currentIds.contains(p.id())) {
                    sql.update("INSERT INTO application_policy_attribute (id, application_policy_id,"
                            + " application_access_profile_id, is_deleted) VALUES (?, ?, ?, 0)",
                            UUID.randomUUID().toString(), policyId, p.id());
                    changes.add("added " + label(p));
                }
            }
            return changes;
        });
    }

    static String label(Profile p) {
        return p.applicationName() + " / " + p.name() + " (" + p.id() + ")";
    }

    // ------------------------------------------------------------------ job categories

    public List<JobCategory> getJobCategories() throws SQLException {
        return read(sql -> sql.query("SELECT id, code, name FROM job_category WHERE " + LIVE + " ORDER BY name",
                rs -> new JobCategory(rs.getString(1), rs.getString(2), rs.getString(3))));
    }

    public boolean jobCategoryExists(String id) throws SQLException {
        return read(sql -> sql.queryOne("SELECT id FROM job_category WHERE id = ? AND " + LIVE, rs -> rs.getString(1), id)
                .isPresent());
    }
}
