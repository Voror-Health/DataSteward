package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * A user as DataSteward's User Manager shows it: the Casdoor account fields DataSteward edits, plus the Casdoor user
 * {@code id} ({@code userId}), which keys every UM table and can't be changed. {@code password} is write-only: it is accepted on
 * save (new user, or a reset) and never returned.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonUmUser {

    /** Casdoor user name (what the valve puts on each request). Fixed once created. */
    private String name;
    private String userId;
    private String displayName;
    private String firstName;
    private String lastName;
    private String email;
    private String phone;
    private Boolean enabled;
    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String password;

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getUserId() {
        return userId;
    }

    public void setUserId(String userId) {
        this.userId = userId;
    }

    public String getDisplayName() {
        return displayName;
    }

    public void setDisplayName(String displayName) {
        this.displayName = displayName;
    }

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public Boolean getEnabled() {
        return enabled;
    }

    public void setEnabled(Boolean enabled) {
        this.enabled = enabled;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    /** Label for pickers and lists: display name, else first + last name, else the user name. */
    public String label() {
        if (displayName != null && !displayName.isBlank()) {
            return displayName;
        }
        String full = ((firstName == null ? "" : firstName) + " " + (lastName == null ? "" : lastName)).trim();
        return full.isEmpty() ? name : full;
    }
}
