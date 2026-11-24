package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * JSON DTO for extract technical details ({@code extract_technical_details} table). Ported
 * from {@code ...datasharingmanager.models.JsonExtractTechnicalDetails}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonExtractTechnicalDetails {

    private String uuid;
    private String name;
    private String sftpHostName;
    private String sftpHostDirectory;
    private String sftpHostPort;
    private String sftpClientUsername;
    private String sftpClientPrivateKeyPassword;
    private String sftpHostPublicKeyFilename;
    private String sftpHostPublicKeyFileData;
    private String sftpClientPrivateKeyFilename;
    private String sftpClientPrivateKeyFileData;
    private String pgpCustomerPublicKeyFilename;
    private String pgpCustomerPublicKeyFileData;
    private String pgpInternalPublicKeyFilename;
    private String pgpInternalPublicKeyFileData;
    private Short outputFormat;
    private Short securityInfrastructure;
    private Short securityArchitecture;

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

    public String getSftpHostName() {
        return sftpHostName;
    }

    public void setSftpHostName(String sftpHostName) {
        this.sftpHostName = sftpHostName;
    }

    public String getSftpHostDirectory() {
        return sftpHostDirectory;
    }

    public void setSftpHostDirectory(String sftpHostDirectory) {
        this.sftpHostDirectory = sftpHostDirectory;
    }

    public String getSftpHostPort() {
        return sftpHostPort;
    }

    public void setSftpHostPort(String sftpHostPort) {
        this.sftpHostPort = sftpHostPort;
    }

    public String getSftpClientUsername() {
        return sftpClientUsername;
    }

    public void setSftpClientUsername(String sftpClientUsername) {
        this.sftpClientUsername = sftpClientUsername;
    }

    public String getSftpClientPrivateKeyPassword() {
        return sftpClientPrivateKeyPassword;
    }

    public void setSftpClientPrivateKeyPassword(String sftpClientPrivateKeyPassword) {
        this.sftpClientPrivateKeyPassword = sftpClientPrivateKeyPassword;
    }

    public String getSftpHostPublicKeyFilename() {
        return sftpHostPublicKeyFilename;
    }

    public void setSftpHostPublicKeyFilename(String sftpHostPublicKeyFilename) {
        this.sftpHostPublicKeyFilename = sftpHostPublicKeyFilename;
    }

    public String getSftpHostPublicKeyFileData() {
        return sftpHostPublicKeyFileData;
    }

    public void setSftpHostPublicKeyFileData(String sftpHostPublicKeyFileData) {
        this.sftpHostPublicKeyFileData = sftpHostPublicKeyFileData;
    }

    public String getSftpClientPrivateKeyFilename() {
        return sftpClientPrivateKeyFilename;
    }

    public void setSftpClientPrivateKeyFilename(String sftpClientPrivateKeyFilename) {
        this.sftpClientPrivateKeyFilename = sftpClientPrivateKeyFilename;
    }

    public String getSftpClientPrivateKeyFileData() {
        return sftpClientPrivateKeyFileData;
    }

    public void setSftpClientPrivateKeyFileData(String sftpClientPrivateKeyFileData) {
        this.sftpClientPrivateKeyFileData = sftpClientPrivateKeyFileData;
    }

    public String getPgpCustomerPublicKeyFilename() {
        return pgpCustomerPublicKeyFilename;
    }

    public void setPgpCustomerPublicKeyFilename(String pgpCustomerPublicKeyFilename) {
        this.pgpCustomerPublicKeyFilename = pgpCustomerPublicKeyFilename;
    }

    public String getPgpCustomerPublicKeyFileData() {
        return pgpCustomerPublicKeyFileData;
    }

    public void setPgpCustomerPublicKeyFileData(String pgpCustomerPublicKeyFileData) {
        this.pgpCustomerPublicKeyFileData = pgpCustomerPublicKeyFileData;
    }

    public String getPgpInternalPublicKeyFilename() {
        return pgpInternalPublicKeyFilename;
    }

    public void setPgpInternalPublicKeyFilename(String pgpInternalPublicKeyFilename) {
        this.pgpInternalPublicKeyFilename = pgpInternalPublicKeyFilename;
    }

    public String getPgpInternalPublicKeyFileData() {
        return pgpInternalPublicKeyFileData;
    }

    public void setPgpInternalPublicKeyFileData(String pgpInternalPublicKeyFileData) {
        this.pgpInternalPublicKeyFileData = pgpInternalPublicKeyFileData;
    }

    public Short getOutputFormat() {
        return outputFormat;
    }

    public void setOutputFormat(Short outputFormat) {
        this.outputFormat = outputFormat;
    }

    public Short getSecurityInfrastructure() {
        return securityInfrastructure;
    }

    public void setSecurityInfrastructure(Short securityInfrastructure) {
        this.securityInfrastructure = securityInfrastructure;
    }

    public Short getSecurityArchitecture() {
        return securityArchitecture;
    }

    public void setSecurityArchitecture(Short securityArchitecture) {
        this.securityArchitecture = securityArchitecture;
    }
}
