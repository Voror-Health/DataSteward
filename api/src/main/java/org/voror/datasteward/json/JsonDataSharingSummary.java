package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.sql.Date;

/**
 * JSON DTO for a Data Sharing Summary ({@code data_sharing_summary} table) — body of
 * {@code /api/dataSharingSummary}. Ported from
 * {@code ...datasharingmanager.models.JsonDataSharingSummary}. Standalone (no
 * {@code master_mapping} relationships). Dates use {@code java.sql.Date} as in the legacy DTO.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonDataSharingSummary {

    private String uuid;
    private String name;
    private String description;
    private String purpose;
    private Short natureOfInformationId;
    private String schedule2Condition;
    private String benefitToSharing;
    private String overviewOfDataItems;
    private Short formatTypeId;
    private Short dataSubjectTypeId;
    private String natureOfPersonsAccessingData;
    private Short reviewCycleId;
    private Date reviewDate;
    private Date startDate;
    private String evidenceOfAgreement;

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

    public String getPurpose() {
        return purpose;
    }

    public void setPurpose(String purpose) {
        this.purpose = purpose;
    }

    public Short getNatureOfInformationId() {
        return natureOfInformationId;
    }

    public void setNatureOfInformationId(Short natureOfInformationId) {
        this.natureOfInformationId = natureOfInformationId;
    }

    public String getSchedule2Condition() {
        return schedule2Condition;
    }

    public void setSchedule2Condition(String schedule2Condition) {
        this.schedule2Condition = schedule2Condition;
    }

    public String getBenefitToSharing() {
        return benefitToSharing;
    }

    public void setBenefitToSharing(String benefitToSharing) {
        this.benefitToSharing = benefitToSharing;
    }

    public String getOverviewOfDataItems() {
        return overviewOfDataItems;
    }

    public void setOverviewOfDataItems(String overviewOfDataItems) {
        this.overviewOfDataItems = overviewOfDataItems;
    }

    public Short getFormatTypeId() {
        return formatTypeId;
    }

    public void setFormatTypeId(Short formatTypeId) {
        this.formatTypeId = formatTypeId;
    }

    public Short getDataSubjectTypeId() {
        return dataSubjectTypeId;
    }

    public void setDataSubjectTypeId(Short dataSubjectTypeId) {
        this.dataSubjectTypeId = dataSubjectTypeId;
    }

    public String getNatureOfPersonsAccessingData() {
        return natureOfPersonsAccessingData;
    }

    public void setNatureOfPersonsAccessingData(String natureOfPersonsAccessingData) {
        this.natureOfPersonsAccessingData = natureOfPersonsAccessingData;
    }

    public Short getReviewCycleId() {
        return reviewCycleId;
    }

    public void setReviewCycleId(Short reviewCycleId) {
        this.reviewCycleId = reviewCycleId;
    }

    public Date getReviewDate() {
        return reviewDate;
    }

    public void setReviewDate(Date reviewDate) {
        this.reviewDate = reviewDate;
    }

    public Date getStartDate() {
        return startDate;
    }

    public void setStartDate(Date startDate) {
        this.startDate = startDate;
    }

    public String getEvidenceOfAgreement() {
        return evidenceOfAgreement;
    }

    public void setEvidenceOfAgreement(String evidenceOfAgreement) {
        this.evidenceOfAgreement = evidenceOfAgreement;
    }
}
