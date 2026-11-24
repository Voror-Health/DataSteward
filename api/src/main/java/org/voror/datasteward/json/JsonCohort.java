package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.Map;
import java.util.UUID;

/**
 * JSON DTO for a cohort ({@code cohort} table). Ported from
 * {@code ...datasharingmanager.models.JsonCohort}. Relationship maps come from
 * {@code master_mapping} (served via sub-resource endpoints).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonCohort {

    private String uuid;
    private String name;
    private Short consentModelId;
    private String description;
    private String technicalDefinition;
    private Map<UUID, String> dpas;
    private Map<UUID, String> dsas;
    private Map<UUID, String> projects;
    private Map<UUID, String> regions;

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

    public Short getConsentModelId() {
        return consentModelId;
    }

    public void setConsentModelId(Short consentModelId) {
        this.consentModelId = consentModelId;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public String getTechnicalDefinition() {
        return technicalDefinition;
    }

    public void setTechnicalDefinition(String technicalDefinition) {
        this.technicalDefinition = technicalDefinition;
    }

    public Map<UUID, String> getDpas() {
        return dpas;
    }

    public void setDpas(Map<UUID, String> dpas) {
        this.dpas = dpas;
    }

    public Map<UUID, String> getDsas() {
        return dsas;
    }

    public void setDsas(Map<UUID, String> dsas) {
        this.dsas = dsas;
    }

    public Map<UUID, String> getProjects() {
        return projects;
    }

    public void setProjects(Map<UUID, String> projects) {
        this.projects = projects;
    }

    public Map<UUID, String> getRegions() {
        return regions;
    }

    public void setRegions(Map<UUID, String> regions) {
        this.regions = regions;
    }
}
