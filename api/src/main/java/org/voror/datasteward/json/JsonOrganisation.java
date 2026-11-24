package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * JSON DTO for an organisation or service ({@code organisation} table) — the
 * request/response body of {@code /api/organisation}. Ported from
 * {@code org.endeavourhealth.core.database.dal.datasharingmanager.models.JsonOrganisation}.
 *
 * <p>Note the legacy string-typed flags ({@code isService}, {@code bulkImported},
 * {@code bulkItemUpdated} are {@code "1"}/{@code "0"} strings) kept for wire
 * compatibility. The relationship maps are derived from {@code master_mapping} and are
 * populated by the DAL/endpoint layer when present. In the merged {@code datasteward}
 * database, UM users are <em>members</em> of an organisation via
 * {@code user_role.organisation_id} / {@code user_project.organisation_id} referencing
 * this table (surfaced by the UM user endpoints in P3, not here).</p>
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonOrganisation {

    private String uuid;
    private String name;
    private String alternativeName;
    private String odsCode;
    private String icoCode;
    private String igToolkitStatus;
    private String dateOfRegistration;
    private String registrationPerson;
    private String evidenceOfRegistration;
    private String IsService;
    private String bulkImported;
    private String bulkItemUpdated;
    private String bulkConflictedWith;
    private byte type;
    /** Defaults to true so a create that omits it matches the column default (organisation.active default 1). */
    private boolean active = true;
    private Short systemSupplierSystemId;
    private String systemSupplierReference;
    private Byte systemSupplierSharingActivated;
    private Map<UUID, String> regions;
    private Map<UUID, String> parentOrganisations;
    private Map<UUID, String> childOrganisations;
    private Map<UUID, String> services;
    private Map<UUID, String> dpaPublishing;
    private Map<UUID, String> dsaPublishing;
    private Map<UUID, String> dsaSubscribing;
    private List<JsonAddress> addresses = new ArrayList<>();

    public JsonOrganisation() {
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

    public String getAlternativeName() {
        return alternativeName;
    }

    public void setAlternativeName(String alternativeName) {
        this.alternativeName = alternativeName;
    }

    public String getOdsCode() {
        return odsCode;
    }

    public void setOdsCode(String odsCode) {
        this.odsCode = odsCode;
    }

    public String getIcoCode() {
        return icoCode;
    }

    public void setIcoCode(String icoCode) {
        this.icoCode = icoCode;
    }

    public String getIgToolkitStatus() {
        return igToolkitStatus;
    }

    public void setIgToolkitStatus(String igToolkitStatus) {
        this.igToolkitStatus = igToolkitStatus;
    }

    public String getDateOfRegistration() {
        return dateOfRegistration;
    }

    public void setDateOfRegistration(String dateOfRegistration) {
        this.dateOfRegistration = dateOfRegistration;
    }

    public String getRegistrationPerson() {
        return registrationPerson;
    }

    public void setRegistrationPerson(String registrationPerson) {
        this.registrationPerson = registrationPerson;
    }

    public String getEvidenceOfRegistration() {
        return evidenceOfRegistration;
    }

    public void setEvidenceOfRegistration(String evidenceOfRegistration) {
        this.evidenceOfRegistration = evidenceOfRegistration;
    }

    public String getIsService() {
        return IsService;
    }

    public void setIsService(String isService) {
        IsService = isService;
    }

    public String getBulkImported() {
        return bulkImported;
    }

    public void setBulkImported(String bulkImported) {
        this.bulkImported = bulkImported;
    }

    public String getBulkItemUpdated() {
        return bulkItemUpdated;
    }

    public void setBulkItemUpdated(String bulkItemUpdated) {
        this.bulkItemUpdated = bulkItemUpdated;
    }

    public String getBulkConflictedWith() {
        return bulkConflictedWith;
    }

    public void setBulkConflictedWith(String bulkConflictedWith) {
        this.bulkConflictedWith = bulkConflictedWith;
    }

    public byte getType() {
        return type;
    }

    public void setType(byte type) {
        this.type = type;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public Short getSystemSupplierSystemId() {
        return systemSupplierSystemId;
    }

    public void setSystemSupplierSystemId(Short systemSupplierSystemId) {
        this.systemSupplierSystemId = systemSupplierSystemId;
    }

    public String getSystemSupplierReference() {
        return systemSupplierReference;
    }

    public void setSystemSupplierReference(String systemSupplierReference) {
        this.systemSupplierReference = systemSupplierReference;
    }

    public Byte getSystemSupplierSharingActivated() {
        return systemSupplierSharingActivated;
    }

    public void setSystemSupplierSharingActivated(Byte systemSupplierSharingActivated) {
        this.systemSupplierSharingActivated = systemSupplierSharingActivated;
    }

    public Map<UUID, String> getRegions() {
        return regions;
    }

    public void setRegions(Map<UUID, String> regions) {
        this.regions = regions;
    }

    public Map<UUID, String> getParentOrganisations() {
        return parentOrganisations;
    }

    public void setParentOrganisations(Map<UUID, String> parentOrganisations) {
        this.parentOrganisations = parentOrganisations;
    }

    public Map<UUID, String> getChildOrganisations() {
        return childOrganisations;
    }

    public void setChildOrganisations(Map<UUID, String> childOrganisations) {
        this.childOrganisations = childOrganisations;
    }

    public Map<UUID, String> getServices() {
        return services;
    }

    public void setServices(Map<UUID, String> services) {
        this.services = services;
    }

    public Map<UUID, String> getDpaPublishing() {
        return dpaPublishing;
    }

    public void setDpaPublishing(Map<UUID, String> dpaPublishing) {
        this.dpaPublishing = dpaPublishing;
    }

    public Map<UUID, String> getDsaPublishing() {
        return dsaPublishing;
    }

    public void setDsaPublishing(Map<UUID, String> dsaPublishing) {
        this.dsaPublishing = dsaPublishing;
    }

    public Map<UUID, String> getDsaSubscribing() {
        return dsaSubscribing;
    }

    public void setDsaSubscribing(Map<UUID, String> dsaSubscribing) {
        this.dsaSubscribing = dsaSubscribing;
    }

    public List<JsonAddress> getAddresses() {
        return addresses;
    }

    public void setAddresses(List<JsonAddress> addresses) {
        this.addresses = addresses;
    }
}
