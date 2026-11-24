package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;

/**
 * A user's assignment to a (DSM) project at an organisation: a {@code user_project} row, with names for display and,
 * in the signed-in user's profile, the access profiles it grants in DataSteward (legacy
 * {@code JsonUserProject} + {@code applicationPolicyAttributes}).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonUserProject {

    /** user_project.id; null for a new assignment. */
    private String id;
    private String userId;
    private String organisationId;
    private String organisationName;
    private String projectId;
    private String projectName;
    private boolean isDefault;
    /** Only in the profile: access profile names this assignment grants for DataSteward's application. */
    private List<String> accessProfiles;
    /** Only in the profile: one of those profiles is flagged super user. */
    private Boolean superUser;
    /** Only in "users assigned to a project": the user's label and Casdoor name. */
    private String userLabel;
    private String userName;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getOrganisationId() {
        return organisationId;
    }

    public void setOrganisationId(String organisationId) {
        this.organisationId = organisationId;
    }

    public String getOrganisationName() {
        return organisationName;
    }

    public void setOrganisationName(String organisationName) {
        this.organisationName = organisationName;
    }

    public String getProjectId() {
        return projectId;
    }

    public void setProjectId(String projectId) {
        this.projectId = projectId;
    }

    public String getProjectName() {
        return projectName;
    }

    public void setProjectName(String projectName) {
        this.projectName = projectName;
    }

    public boolean isDefault() {
        return isDefault;
    }

    public void setDefault(boolean isDefault) {
        this.isDefault = isDefault;
    }

    public List<String> getAccessProfiles() {
        return accessProfiles;
    }

    public void setAccessProfiles(List<String> accessProfiles) {
        this.accessProfiles = accessProfiles;
    }

    public Boolean getSuperUser() {
        return superUser;
    }

    public void setSuperUser(Boolean superUser) {
        this.superUser = superUser;
    }

    public String getUserLabel() {
        return userLabel;
    }

    public void setUserLabel(String userLabel) {
        this.userLabel = userLabel;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }
}
