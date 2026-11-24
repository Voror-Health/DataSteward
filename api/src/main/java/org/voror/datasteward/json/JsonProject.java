package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JSON DTO for a data-sharing project ({@code project} table). Ported from
 * {@code ...datasharingmanager.models.JsonProject}.
 *
 * <p>Carries the {@code project} columns plus the {@code master_mapping} relationship maps
 * and the linked schedule / extract-technical-details. The UM-coupled fields
 * ({@code applicationPolicy}, {@code applicationPolicyAttributes}) and other
 * {@code getFullProjectJson}-only fields are omitted here — they are added when that
 * composite read (and the UM slice) land.</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonProject {

    private String uuid;
    private String name;
    private String leadUser;
    private String technicalLeadUser;
    private Short consentModelId;
    private Short deidentificationLevel;
    private Short projectTypeId;
    private Short securityInfrastructureId;
    private String ipAddress;
    private String summary;
    private String businessCase;
    private String objectives;
    private Short securityArchitectureId;
    private Short storageProtocolId;
    private Short businessCaseStatus;
    private Short flowScheduleId;
    private Short projectStatusId;
    private String startDate;
    private String endDate;
    /** Name of the subscriber config record this (distribution) project feeds; read by the Queue Reader. */
    private String configName;
    private String authorisedBy;
    private String authorisedDate;
    private Map<UUID, String> publishers;
    private Map<UUID, String> subscribers;
    private Map<UUID, String> cohorts;
    private Map<UUID, String> dataSets;
    private Map<UUID, String> dsas;
    private Map<UUID, String> schedules;
    private List<JsonDocumentation> documentations;
    private JsonExtractTechnicalDetails extractTechnicalDetails;
    private JsonProjectSchedule schedule;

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

    public String getLeadUser() {
        return leadUser;
    }

    public void setLeadUser(String leadUser) {
        this.leadUser = leadUser;
    }

    public String getTechnicalLeadUser() {
        return technicalLeadUser;
    }

    public void setTechnicalLeadUser(String technicalLeadUser) {
        this.technicalLeadUser = technicalLeadUser;
    }

    public Short getConsentModelId() {
        return consentModelId;
    }

    public void setConsentModelId(Short consentModelId) {
        this.consentModelId = consentModelId;
    }

    public Short getDeidentificationLevel() {
        return deidentificationLevel;
    }

    public void setDeidentificationLevel(Short deidentificationLevel) {
        this.deidentificationLevel = deidentificationLevel;
    }

    public Short getProjectTypeId() {
        return projectTypeId;
    }

    public void setProjectTypeId(Short projectTypeId) {
        this.projectTypeId = projectTypeId;
    }

    public Short getSecurityInfrastructureId() {
        return securityInfrastructureId;
    }

    public void setSecurityInfrastructureId(Short securityInfrastructureId) {
        this.securityInfrastructureId = securityInfrastructureId;
    }

    public String getIpAddress() {
        return ipAddress;
    }

    public void setIpAddress(String ipAddress) {
        this.ipAddress = ipAddress;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getBusinessCase() {
        return businessCase;
    }

    public void setBusinessCase(String businessCase) {
        this.businessCase = businessCase;
    }

    public String getObjectives() {
        return objectives;
    }

    public void setObjectives(String objectives) {
        this.objectives = objectives;
    }

    public Short getSecurityArchitectureId() {
        return securityArchitectureId;
    }

    public void setSecurityArchitectureId(Short securityArchitectureId) {
        this.securityArchitectureId = securityArchitectureId;
    }

    public Short getStorageProtocolId() {
        return storageProtocolId;
    }

    public void setStorageProtocolId(Short storageProtocolId) {
        this.storageProtocolId = storageProtocolId;
    }

    public Short getBusinessCaseStatus() {
        return businessCaseStatus;
    }

    public void setBusinessCaseStatus(Short businessCaseStatus) {
        this.businessCaseStatus = businessCaseStatus;
    }

    public Short getFlowScheduleId() {
        return flowScheduleId;
    }

    public void setFlowScheduleId(Short flowScheduleId) {
        this.flowScheduleId = flowScheduleId;
    }

    public Short getProjectStatusId() {
        return projectStatusId;
    }

    public void setProjectStatusId(Short projectStatusId) {
        this.projectStatusId = projectStatusId;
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

    public String getConfigName() {
        return configName;
    }

    public void setConfigName(String configName) {
        this.configName = configName;
    }

    public String getAuthorisedBy() {
        return authorisedBy;
    }

    public void setAuthorisedBy(String authorisedBy) {
        this.authorisedBy = authorisedBy;
    }

    public String getAuthorisedDate() {
        return authorisedDate;
    }

    public void setAuthorisedDate(String authorisedDate) {
        this.authorisedDate = authorisedDate;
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

    public Map<UUID, String> getDsas() {
        return dsas;
    }

    public void setDsas(Map<UUID, String> dsas) {
        this.dsas = dsas;
    }

    public Map<UUID, String> getSchedules() {
        return schedules;
    }

    public void setSchedules(Map<UUID, String> schedules) {
        this.schedules = schedules;
    }

    public List<JsonDocumentation> getDocumentations() {
        return documentations;
    }

    public void setDocumentations(List<JsonDocumentation> documentations) {
        this.documentations = documentations;
    }

    public JsonExtractTechnicalDetails getExtractTechnicalDetails() {
        return extractTechnicalDetails;
    }

    public void setExtractTechnicalDetails(JsonExtractTechnicalDetails extractTechnicalDetails) {
        this.extractTechnicalDetails = extractTechnicalDetails;
    }

    public JsonProjectSchedule getSchedule() {
        return schedule;
    }

    public void setSchedule(JsonProjectSchedule schedule) {
        this.schedule = schedule;
    }
}
