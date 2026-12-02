package org.voror.datasteward.dal;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.voror.common.db.DataSourceManager;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

/**
 * Registers an in-memory H2 database (MySQL mode) as the DataSteward pool, with the {@code project},
 * {@code master_mapping}, {@code organisation} and {@code address} columns the DALs use (the organisation and address
 * column sizes are approximate: the live DDL is not in this workspace) plus the 2026-11-17 migrations. Foreign keys to the
 * reference tables are left out: these tests are about the DAL's SQL, not the reference data.
 */
public final class H2DataSteward {

    private H2DataSteward() {
    }

    public static void install() throws SQLException {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl("jdbc:h2:mem:ds" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        cfg.setMaximumPoolSize(2);
        DataSourceManager.setDataSourceForTest(DataStewardDb.POOL, new HikariDataSource(cfg));
        try (Connection c = DataStewardDb.getConnection(); Statement s = c.createStatement()) {
            s.execute("CREATE TABLE project ("
                    + " uuid VARCHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(100) NOT NULL,"
                    + " lead_user VARCHAR(255), technical_lead_user VARCHAR(255), consent_model_id SMALLINT,"
                    + " deidentification_level SMALLINT, project_type_id SMALLINT, security_infrastructure_id SMALLINT,"
                    + " ip_address VARCHAR(50), summary VARCHAR(500), business_case VARCHAR(500),"
                    + " business_case_status SMALLINT, objectives VARCHAR(500), security_architecture_id SMALLINT NOT NULL,"
                    + " storage_protocol_id SMALLINT NOT NULL, flow_schedule_id SMALLINT, project_status_id SMALLINT NOT NULL,"
                    + " start_date DATE, end_date DATE, config_name VARCHAR(200), authorised_by VARCHAR(100),"
                    + " authorised_date DATETIME)");
            s.execute("CREATE TABLE master_mapping ("
                    + " child_uuid VARCHAR(36) NOT NULL, child_map_type_id SMALLINT NOT NULL,"
                    + " parent_uuid VARCHAR(36) NOT NULL, parent_map_type_id SMALLINT NOT NULL,"
                    + " is_default TINYINT NOT NULL, inserted_at DATETIME DEFAULT CURRENT_TIMESTAMP,"
                    + " PRIMARY KEY (child_uuid, child_map_type_id, parent_uuid, parent_map_type_id))");
            s.execute("CREATE TABLE organisation ("
                    + " uuid VARCHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(255) NOT NULL, alternative_name VARCHAR(255),"
                    + " ods_code VARCHAR(10), ico_code VARCHAR(10), ig_toolkit_status VARCHAR(10),"
                    + " date_of_registration DATE, registration_person VARCHAR(36), evidence_of_registration VARCHAR(500),"
                    + " is_service TINYINT NOT NULL, type TINYINT, active TINYINT NOT NULL DEFAULT 1,"
                    + " bulk_imported TINYINT NOT NULL DEFAULT 0, bulk_item_updated TINYINT NOT NULL DEFAULT 0,"
                    + " bulk_conflicted_with VARCHAR(36), system_supplier_system_id SMALLINT,"
                    + " system_supplier_reference VARCHAR(100), system_supplier_sharing_activated TINYINT)");
            s.execute("CREATE TABLE address ("
                    + " uuid VARCHAR(36) NOT NULL PRIMARY KEY, organisation_uuid VARCHAR(36) NOT NULL,"
                    + " building_name VARCHAR(100), number_and_street VARCHAR(100), locality VARCHAR(100),"
                    + " city VARCHAR(100), county VARCHAR(100), postcode VARCHAR(100), lat DOUBLE, lng DOUBLE,"
                    + " geolocation_reprocess TINYINT NOT NULL DEFAULT 0)");
            // Legacy DSM "Tables create scripts.sql" (name defaults to '' so tests may insert only the columns they need).
            s.execute("CREATE TABLE data_processing_agreement (uuid VARCHAR(36) NOT NULL PRIMARY KEY,"
                    + " name VARCHAR(100) NOT NULL DEFAULT '', description VARCHAR(10000), derivation VARCHAR(100),"
                    + " publisher_information VARCHAR(100), publisher_contract_information VARCHAR(100),"
                    + " publisher_dataset VARCHAR(100), dsa_status_id SMALLINT NOT NULL,"
                    + " return_to_sender_policy VARCHAR(100), start_date DATE, end_date DATE)");
            s.execute("CREATE TABLE data_sharing_agreement (uuid VARCHAR(36) NOT NULL PRIMARY KEY,"
                    + " name VARCHAR(100) NOT NULL DEFAULT '', description VARCHAR(10000), derivation VARCHAR(100),"
                    + " dsa_status_id SMALLINT NOT NULL, consent_model_id SMALLINT, start_date DATE, end_date DATE)");
            s.execute("CREATE TABLE region (uuid VARCHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(100) NOT NULL,"
                    + " description VARCHAR(10000))");
            s.execute("CREATE TABLE cohort (uuid VARCHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(100) NOT NULL,"
                    + " consent_model_id SMALLINT, description VARCHAR(10000), technical_definition MEDIUMTEXT)");
            s.execute("CREATE TABLE dataset (uuid VARCHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(100) NOT NULL,"
                    + " description VARCHAR(10000), technical_definition MEDIUMTEXT)");
            s.execute("CREATE TABLE purpose (uuid VARCHAR(36) NOT NULL PRIMARY KEY, title VARCHAR(50) NOT NULL,"
                    + " detail VARCHAR(10000) NOT NULL)");
            s.execute("CREATE TABLE documentation (uuid VARCHAR(36) NOT NULL PRIMARY KEY, title VARCHAR(200) NOT NULL,"
                    + " filename VARCHAR(200) NOT NULL, fileData MEDIUMTEXT NOT NULL)");
            // deploy/migrations/2026-11-18_user_manager.sql (without ENGINE/COMMENT)
            s.execute("CREATE TABLE job_category (id CHAR(36) NOT NULL PRIMARY KEY, code VARCHAR(5) NOT NULL,"
                    + " name VARCHAR(100) NOT NULL, is_deleted TINYINT)");
            s.execute("CREATE TABLE application (id CHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(100) NOT NULL,"
                    + " description VARCHAR(500) NOT NULL, application_tree TEXT NOT NULL, is_deleted TINYINT)");
            s.execute("CREATE TABLE application_access_profile (id CHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(100) NOT NULL,"
                    + " description VARCHAR(500) NOT NULL, application_id CHAR(36) NOT NULL REFERENCES application (id),"
                    + " is_deleted TINYINT, super_user TINYINT NOT NULL DEFAULT 0)");
            s.execute("CREATE TABLE application_policy (id CHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(100) NOT NULL,"
                    + " description VARCHAR(1000) NOT NULL, job_category_id CHAR(36) NOT NULL REFERENCES job_category (id),"
                    + " is_deleted TINYINT)");
            s.execute("CREATE TABLE application_policy_attribute (id CHAR(36) NOT NULL PRIMARY KEY,"
                    + " application_policy_id CHAR(36) NOT NULL REFERENCES application_policy (id),"
                    + " application_access_profile_id CHAR(36) NOT NULL REFERENCES application_access_profile (id),"
                    + " is_deleted TINYINT)");
            s.execute("CREATE TABLE user_project (id CHAR(36) NOT NULL PRIMARY KEY, user_id VARCHAR(255) NOT NULL,"
                    + " organisation_id CHAR(36) NOT NULL, project_id CHAR(36), is_default TINYINT DEFAULT 0, is_deleted TINYINT)");
            s.execute("CREATE TABLE user_region (user_id VARCHAR(255) NOT NULL PRIMARY KEY, region_id CHAR(36) NOT NULL)");
            s.execute("CREATE TABLE user_application_policy (user_id VARCHAR(255) NOT NULL PRIMARY KEY,"
                    + " application_policy_id CHAR(36) NOT NULL REFERENCES application_policy (id))");
            s.execute("CREATE TABLE project_application_policy (project_uuid CHAR(36) NOT NULL PRIMARY KEY,"
                    + " application_policy_id CHAR(36) NOT NULL)");
            // deploy/migrations/2026-11-25_um_applications_delegations.sql
            s.execute("CREATE TABLE delegation (uuid CHAR(36) NOT NULL PRIMARY KEY, name VARCHAR(100) NOT NULL,"
                    + " root_organisation CHAR(36), is_deleted TINYINT)");
            s.execute("CREATE TABLE delegation_relationship (uuid CHAR(36) NOT NULL PRIMARY KEY,"
                    + " delegation CHAR(36) NOT NULL REFERENCES delegation (uuid), parent_uuid CHAR(36) NOT NULL,"
                    + " parent_type SMALLINT NOT NULL, child_uuid CHAR(36) NOT NULL, child_type SMALLINT NOT NULL,"
                    + " include_all_children TINYINT NOT NULL, create_super_users TINYINT NOT NULL,"
                    + " create_users TINYINT NOT NULL, is_deleted TINYINT)");
            // deploy/migrations/2026-11-18_audit.sql
            s.execute("CREATE TABLE audit (id VARCHAR(36) NOT NULL, user_id VARCHAR(255) NOT NULL,"
                    + " organisation_id VARCHAR(36), project_id VARCHAR(36), timestamp DATETIME NOT NULL,"
                    + " audit_type TINYINT, item_before VARCHAR(255), item_after VARCHAR(255), item_type TINYINT,"
                    + " audit_json MEDIUMTEXT, PRIMARY KEY (id, user_id, timestamp))");
        }
    }

    public static void uninstall() {
        DataSourceManager.setDataSourceForTest(DataStewardDb.POOL, null);
    }
}
