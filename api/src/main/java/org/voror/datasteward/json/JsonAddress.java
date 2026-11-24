package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * JSON DTO for an organisation address ({@code address} table).
 * Ported from {@code org.endeavourhealth.core.database.dal.datasharingmanager.models.JsonAddress}
 * (the JPA {@code AddressEntity} constructor is dropped — the DAL maps rows directly).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonAddress {

    private String uuid;
    private String organisationUuid;
    private String buildingName;
    private String numberAndStreet;
    private String locality;
    private String city;
    private String county;
    private String postcode;
    private Double lat;
    private Double lng;
    private boolean geolocationReprocess = false;

    public JsonAddress() {
    }

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    public String getOrganisationUuid() {
        return organisationUuid;
    }

    public void setOrganisationUuid(String organisationUuid) {
        this.organisationUuid = organisationUuid;
    }

    public String getBuildingName() {
        return buildingName;
    }

    public void setBuildingName(String buildingName) {
        this.buildingName = buildingName;
    }

    public String getNumberAndStreet() {
        return numberAndStreet;
    }

    public void setNumberAndStreet(String numberAndStreet) {
        this.numberAndStreet = numberAndStreet;
    }

    public String getLocality() {
        return locality;
    }

    public void setLocality(String locality) {
        this.locality = locality;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getCounty() {
        return county;
    }

    public void setCounty(String county) {
        this.county = county;
    }

    public String getPostcode() {
        return postcode;
    }

    public void setPostcode(String postcode) {
        this.postcode = postcode;
    }

    public Double getLat() {
        return lat;
    }

    public void setLat(Double lat) {
        this.lat = lat;
    }

    public Double getLng() {
        return lng;
    }

    public void setLng(Double lng) {
        this.lng = lng;
    }

    public boolean isGeolocationReprocess() {
        return geolocationReprocess;
    }

    public void setGeolocationReprocess(boolean geolocationReprocess) {
        this.geolocationReprocess = geolocationReprocess;
    }

    /** On save, default the org link and generate a uuid if the caller omitted them. */
    public void setUuidsIfRequired(String organisationUuid) {
        if (this.organisationUuid == null) {
            this.organisationUuid = organisationUuid;
        }
        if (this.uuid == null) {
            this.uuid = UUID.randomUUID().toString();
        }
    }

    @Override
    public String toString() {
        List<String> parts = new ArrayList<>();
        if (buildingName != null && !buildingName.isEmpty()) parts.add(buildingName);
        if (numberAndStreet != null && !numberAndStreet.isEmpty()) parts.add(numberAndStreet);
        if (locality != null && !locality.isEmpty()) parts.add(locality);
        if (city != null && !city.isEmpty()) parts.add(city);
        if (county != null && !county.isEmpty()) parts.add(county);
        if (postcode != null && !postcode.isEmpty()) parts.add(postcode);
        return String.join(", ", parts);
    }
}
