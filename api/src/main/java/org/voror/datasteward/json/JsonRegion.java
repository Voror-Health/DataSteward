package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;
import java.util.UUID;

/**
 * JSON DTO for a DSM region — the request/response body of {@code /api/region}.
 *
 * <p>Ported from
 * {@code org.endeavourhealth.core.database.dal.datasharingmanager.models.JsonRegion}.
 * {@code uuid}/{@code name}/{@code description} map to the {@code region} table; the
 * relationship maps ({@code organisations}, {@code parentRegions}, {@code childRegions},
 * {@code sharingAgreements}, {@code processingAgreements}) are derived from
 * {@code master_mapping} and are keyed by the related item's UUID.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonRegion {

    private String uuid;
    private String name;
    private String description;
    private Integer organisationCount;
    private Map<UUID, String> organisations;
    private Map<UUID, String> parentRegions;
    private Map<UUID, String> childRegions;
    private Map<UUID, String> sharingAgreements;
    private Map<UUID, String> processingAgreements;

    public JsonRegion() {
    }

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Integer getOrganisationCount() {
        return organisationCount;
    }

    public void setOrganisationCount(Integer organisationCount) {
        this.organisationCount = organisationCount;
    }

    public Map<UUID, String> getOrganisations() {
        return organisations;
    }

    public void setOrganisations(Map<UUID, String> organisations) {
        this.organisations = organisations;
    }

    public Map<UUID, String> getParentRegions() {
        return parentRegions;
    }

    public void setParentRegions(Map<UUID, String> parentRegions) {
        this.parentRegions = parentRegions;
    }

    public Map<UUID, String> getChildRegions() {
        return childRegions;
    }

    public void setChildRegions(Map<UUID, String> childRegions) {
        this.childRegions = childRegions;
    }

    public Map<UUID, String> getSharingAgreements() {
        return sharingAgreements;
    }

    public void setSharingAgreements(Map<UUID, String> sharingAgreements) {
        this.sharingAgreements = sharingAgreements;
    }

    public Map<UUID, String> getProcessingAgreements() {
        return processingAgreements;
    }

    public void setProcessingAgreements(Map<UUID, String> processingAgreements) {
        this.processingAgreements = processingAgreements;
    }
}
