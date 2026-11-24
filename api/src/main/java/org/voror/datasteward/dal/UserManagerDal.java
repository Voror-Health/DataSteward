package org.voror.datasteward.dal;

import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonUserProject;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Raw-SQL DAL for the User Manager tables in the DataSteward database: {@code user_project}, {@code user_region},
 * {@code user_application_policy}, the application policy tables, and DSM {@code project_application_policy}. Port of
 * legacy {@code UserProjectDAL}, {@code UserCache.getUserRegion/getUserApplicationPolicy},
 * {@code ApplicationPolicyCache} and {@code ProjectApplicationPolicyDAL}. Users are keyed by their Casdoor user id
 * (see {@code UserDirectory}).
 */
public class UserManagerDal {

    /** An access profile granted by an application policy (legacy {@code JsonApplicationPolicyAttribute}). */
    public record PolicyAttribute(String applicationAccessProfileId, String applicationAccessProfileName,
                                  String application, boolean superUser) {
    }

    public record ApplicationPolicy(String id, String name, String description) {
    }

    private static final String USER_PROJECT_SELECT = "SELECT up.id, up.user_id, up.organisation_id, o.name AS org_name,"
            + " up.project_id, p.name AS project_name, up.is_default FROM user_project up"
            + " LEFT JOIN organisation o ON o.uuid = up.organisation_id"
            + " LEFT JOIN project p ON p.uuid = up.project_id"
            + " WHERE (up.is_deleted IS NULL OR up.is_deleted = 0)";

    private static JsonUserProject userProject(java.sql.ResultSet rs) throws SQLException {
        JsonUserProject p = new JsonUserProject();
        p.setId(rs.getString("id"));
        p.setUserId(rs.getString("user_id"));
        p.setOrganisationId(rs.getString("organisation_id"));
        p.setOrganisationName(rs.getString("org_name"));
        p.setProjectId(rs.getString("project_id"));
        p.setProjectName(rs.getString("project_name"));
        p.setDefault(rs.getInt("is_default") == 1);
        return p;
    }

    private static <T> T read(Tx.Work<T> work) throws SQLException {
        try (Connection c = DataStewardDb.getConnection()) {
            return work.run(new SqlExecutor(c));
        }
    }

    // ------------------------------------------------------------------ user_project

    /** The user's current (not deleted) project assignments, with organisation and project names. */
    public List<JsonUserProject> getUserProjects(String userId) throws SQLException {
        return read(sql -> getUserProjects(sql, userId));
    }

    public List<JsonUserProject> getUserProjects(SqlExecutor sql, String userId) throws SQLException {
        return sql.query(USER_PROJECT_SELECT + " AND up.user_id = ? ORDER BY org_name, project_name",
                UserManagerDal::userProject, userId);
    }

    /** Users assigned to a DSM project (legacy {@code getUsersAssignedToProject}, the "Authority to share" tab). */
    public List<JsonUserProject> getUsersAssignedToProject(String projectUuid) throws SQLException {
        return read(sql -> sql.query(USER_PROJECT_SELECT + " AND up.project_id = ? ORDER BY org_name",
                UserManagerDal::userProject, projectUuid));
    }

    /**
     * Make the user's assignments exactly {@code wanted}, in the caller's transaction. Rows not sent are marked
     * deleted (as legacy {@code saveUserProject} with {@code deleted}), new ones (no id, or an id that isn't this
     * user's) are inserted, and is_default is set from the list; if none is flagged default, the first one is.
     * Returns a description of each change, for the audit.
     */
    public List<String> replaceUserProjects(SqlExecutor sql, String userId, List<JsonUserProject> wanted)
            throws SQLException {
        List<JsonUserProject> current = getUserProjects(sql, userId);
        Map<String, JsonUserProject> byId = new HashMap<>();
        current.forEach(p -> byId.put(p.getId(), p));
        List<JsonUserProject> list = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (JsonUserProject p : wanted) {
            String key = p.getOrganisationId() + "/" + p.getProjectId();
            if (seen.add(key)) {
                list.add(p);
            }
        }
        boolean anyDefault = list.stream().anyMatch(JsonUserProject::isDefault);
        List<String> changes = new ArrayList<>();
        Set<String> kept = new LinkedHashSet<>();
        for (int i = 0; i < list.size(); i++) {
            JsonUserProject p = list.get(i);
            boolean isDefault = anyDefault ? p.isDefault() : i == 0;
            JsonUserProject old = p.getId() == null ? null : byId.get(p.getId());
            if (old != null && Objects.equals(old.getOrganisationId(), p.getOrganisationId())
                    && Objects.equals(old.getProjectId(), p.getProjectId())) {
                kept.add(old.getId());
                if (old.isDefault() != isDefault) {
                    sql.update("UPDATE user_project SET is_default = ? WHERE id = ?", isDefault ? 1 : 0, old.getId());
                }
                continue;
            }
            String id = UUID.randomUUID().toString();
            sql.update("INSERT INTO user_project (id, user_id, organisation_id, project_id, is_default, is_deleted)"
                    + " VALUES (?, ?, ?, ?, ?, 0)", id, userId, p.getOrganisationId(), p.getProjectId(), isDefault ? 1 : 0);
            changes.add("added " + NameLookup.describe(sql, org.voror.datasteward.enums.MapType.ORGANISATION.getMapType(),
                    List.of(p.getOrganisationId())).get(0) + " / " + NameLookup.describe(sql,
                    org.voror.datasteward.enums.MapType.PROJECT.getMapType(), List.of(p.getProjectId())).get(0));
        }
        for (JsonUserProject old : current) {
            if (!kept.contains(old.getId())) {
                sql.update("UPDATE user_project SET is_deleted = 1, is_default = 0 WHERE id = ?", old.getId());
                changes.add("removed " + describe(old));
            }
        }
        return changes;
    }

    /** Make {@code userProjectId} the user's default (legacy {@code changeDefaultProject}). False if it isn't theirs. */
    public boolean setDefaultProject(String userId, String userProjectId) throws SQLException {
        return Tx.run(sql -> {
            if (sql.queryOne("SELECT id FROM user_project WHERE id = ? AND user_id = ? AND (is_deleted IS NULL OR is_deleted = 0)",
                    rs -> rs.getString(1), userProjectId, userId).isEmpty()) {
                return false;
            }
            sql.update("UPDATE user_project SET is_default = 0 WHERE user_id = ?", userId);
            sql.update("UPDATE user_project SET is_default = 1 WHERE id = ?", userProjectId);
            return true;
        });
    }

    // ------------------------------------------------------------------ user_region / user_application_policy

    public Optional<String> getUserRegion(String userId) throws SQLException {
        return read(sql -> sql.queryOne("SELECT region_id FROM user_region WHERE user_id = ?", rs -> rs.getString(1), userId));
    }

    /** Set (or with null, clear) the user's region. Returns true if it changed. */
    public boolean setUserRegion(SqlExecutor sql, String userId, String regionId) throws SQLException {
        Optional<String> old = sql.queryOne("SELECT region_id FROM user_region WHERE user_id = ?", rs -> rs.getString(1), userId);
        if (Objects.equals(old.orElse(null), blankToNull(regionId))) {
            return false;
        }
        sql.update("DELETE FROM user_region WHERE user_id = ?", userId);
        if (blankToNull(regionId) != null) {
            sql.update("INSERT INTO user_region (user_id, region_id) VALUES (?, ?)", userId, regionId);
        }
        return true;
    }

    public Optional<String> getUserApplicationPolicy(String userId) throws SQLException {
        return read(sql -> sql.queryOne("SELECT application_policy_id FROM user_application_policy WHERE user_id = ?",
                rs -> rs.getString(1), userId));
    }

    /** Set (or with null, clear) the user's application policy. Returns true if it changed. */
    public boolean setUserApplicationPolicy(SqlExecutor sql, String userId, String policyId) throws SQLException {
        Optional<String> old = sql.queryOne("SELECT application_policy_id FROM user_application_policy WHERE user_id = ?",
                rs -> rs.getString(1), userId);
        if (Objects.equals(old.orElse(null), blankToNull(policyId))) {
            return false;
        }
        sql.update("DELETE FROM user_application_policy WHERE user_id = ?", userId);
        if (blankToNull(policyId) != null) {
            sql.update("INSERT INTO user_application_policy (user_id, application_policy_id) VALUES (?, ?)", userId, policyId);
        }
        return true;
    }

    // ------------------------------------------------------------------ application policies

    public List<ApplicationPolicy> getApplicationPolicies() throws SQLException {
        return read(sql -> sql.query("SELECT id, name, description FROM application_policy"
                        + " WHERE is_deleted IS NULL OR is_deleted = 0 ORDER BY name",
                rs -> new ApplicationPolicy(rs.getString(1), rs.getString(2), rs.getString(3))));
    }

    public boolean applicationPolicyExists(String id) throws SQLException {
        return read(sql -> sql.queryOne("SELECT id FROM application_policy WHERE id = ? AND (is_deleted IS NULL OR is_deleted = 0)",
                rs -> rs.getString(1), id).isPresent());
    }

    /** The access profiles a policy grants, with their application's name (legacy {@code getApplicationPolicyAttributes}). */
    public List<PolicyAttribute> getPolicyAttributes(String policyId) throws SQLException {
        return read(sql -> sql.query("SELECT aap.id, aap.name, a.name, aap.super_user FROM application_policy_attribute apa"
                        + " JOIN application_access_profile aap ON aap.id = apa.application_access_profile_id"
                        + " JOIN application a ON a.id = aap.application_id"
                        + " WHERE apa.application_policy_id = ?"
                        + " AND (apa.is_deleted IS NULL OR apa.is_deleted = 0)"
                        + " AND (aap.is_deleted IS NULL OR aap.is_deleted = 0)"
                        + " AND (a.is_deleted IS NULL OR a.is_deleted = 0)",
                rs -> new PolicyAttribute(rs.getString(1), rs.getString(2), rs.getString(3), rs.getInt(4) == 1), policyId));
    }

    // ------------------------------------------------------------------ project_application_policy (DSM)

    public Optional<String> getProjectApplicationPolicy(String projectUuid) throws SQLException {
        return read(sql -> sql.queryOne("SELECT application_policy_id FROM project_application_policy WHERE project_uuid = ?",
                rs -> rs.getString(1), projectUuid));
    }

    /** Set (or with null, clear) the project's application policy. Returns the previous one. */
    public Optional<String> setProjectApplicationPolicy(String projectUuid, String policyId) throws SQLException {
        return Tx.run(sql -> {
            Optional<String> old = sql.queryOne("SELECT application_policy_id FROM project_application_policy WHERE project_uuid = ?",
                    rs -> rs.getString(1), projectUuid);
            sql.update("DELETE FROM project_application_policy WHERE project_uuid = ?", projectUuid);
            if (blankToNull(policyId) != null) {
                sql.update("INSERT INTO project_application_policy (project_uuid, application_policy_id) VALUES (?, ?)",
                        projectUuid, policyId);
            }
            return old;
        });
    }

    // ------------------------------------------------------------------ access

    /**
     * The access profiles a user's project assignment grants: the project's policy attributes that the user's own
     * policy also has (legacy {@code processProjectPolicyAttributes}; the same policy on both means all of the
     * project's). No project policy or no user policy grants nothing.
     */
    public List<PolicyAttribute> grantedAttributes(String userPolicyId, String projectPolicyId) throws SQLException {
        if (userPolicyId == null || projectPolicyId == null) {
            return List.of();
        }
        List<PolicyAttribute> project = getPolicyAttributes(projectPolicyId);
        if (userPolicyId.equals(projectPolicyId)) {
            return project;
        }
        Set<String> userProfiles = new LinkedHashSet<>();
        getPolicyAttributes(userPolicyId).forEach(a -> userProfiles.add(a.applicationAccessProfileId()));
        return project.stream().filter(a -> userProfiles.contains(a.applicationAccessProfileId())).toList();
    }

    private static String describe(JsonUserProject p) {
        return (p.getOrganisationName() == null ? p.getOrganisationId() : p.getOrganisationName()) + " / "
                + (p.getProjectName() == null ? p.getProjectId() : p.getProjectName());
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}
