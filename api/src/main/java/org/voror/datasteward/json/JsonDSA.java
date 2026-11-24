package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JSON DTO for a Data Sharing Agreement ({@code data_sharing_agreement} table) — body of
 * {@code /api/dsa}. Ported from {@code ...datasharingmanager.models.JsonDSA}. Relationship
 * maps/lists are derived from {@code master_mapping}; on read they are populated by the
 * endpoint layer (or exposed via the sub-resource endpoints).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JsonDSA {

    private String uuid;
    private String name;
    private String description;
    private String derivation;
    private Short dsaStatusId;
    private Short consentModelId;
    private String startDate;
    private String endDate;
    private Map<UUID, String> dataFlows;
    private Map<UUID, String> regions;
    private Map<UUID, String> publishers;
    private Map<UUID, String> subscribers;
    private Map<UUID, String> projects;
    private List<JsonDocumentation> documentations;
    private List<JsonPurpose> purposes;
    private List<JsonPurpose> benefits;
    private Map<UUID, String> cohorts;
    private Map<UUID, String> dataSets;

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

    public String getDerivation() {
        return derivation;
    }

    public void setDerivation(String derivation) {
        this.derivation = derivation;
    }

    public Short getDsaStatusId() {
        return dsaStatusId;
    }

    public void setDsaStatusId(Short dsaStatusId) {
        this.dsaStatusId = dsaStatusId;
    }

    public Short getConsentModelId() {
        return consentModelId;
    }

    public void setConsentModelId(Short consentModelId) {
        this.consentModelId = consentModelId;
    }

    public String getStartDate() {
        return startDate;
    }

    public void setStartDate(String startDate) {
        this.startDate = startDate;
    }

    public String getEndDate() {
        return endDate;
    }

    public void setEndDate(String endDate) {
        this.endDate = endDate;
    }

    public Map<UUID, String> getDataFlows() {
        return dataFlows;
    }

    public void setDataFlows(Map<UUID, String> dataFlows) {
        this.dataFlows = dataFlows;
    }

    public Map<UUID, String> getRegions() {
        return regions;
    }

    public void setRegions(Map<UUID, String> regions) {
        this.regions = regions;
    }

    public Map<UUID, String> getPublishers() {
        return publishers;
    }

    public void setPublishers(Map<UUID, String> publishers) {
        this.publishers = publishers;
    }

    public Map<UUID, String> getSubscribers() {
        return subscribers;
    }

    public void setSubscribers(Map<UUID, String> subscribers) {
        this.subscribers = subscribers;
    }

    public Map<UUID, String> getProjects() {
        return projects;
    }

    public void setProjects(Map<UUID, String> projects) {
        this.projects = projects;
    }

    public List<JsonDocumentation> getDocumentations() {
        return documentations;
    }

    public void setDocumentations(List<JsonDocumentation> documentations) {
        this.documentations = documentations;
    }

    public List<JsonPurpose> getPurposes() {
        return purposes;
    }

    public void setPurposes(List<JsonPurpose> purposes) {
        this.purposes = purposes;
    }

    public List<JsonPurpose> getBenefits() {
        return benefits;
    }

    public void setBenefits(List<JsonPurpose> benefits) {
        this.benefits = benefits;
    }

    public Map<UUID, String> getCohorts() {
        return cohorts;
    }

    public void setCohorts(Map<UUID, String> cohorts) {
        this.cohorts = cohorts;
    }

    public Map<UUID, String> getDataSets() {
        return dataSets;
    }

    public void setDataSets(Map<UUID, String> dataSets) {
        this.dataSets = dataSets;
    }
}
