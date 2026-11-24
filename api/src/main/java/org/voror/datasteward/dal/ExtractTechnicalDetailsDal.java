package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonExtractTechnicalDetails;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Optional;

/**
 * Raw-SQL DAL for the {@code extract_technical_details} table. Port of
 * {@code RdbmsCoreExtractTechnicalDetailsDal}.
 */
public class ExtractTechnicalDetailsDal {

    private static final String COLS =
            "uuid, name, sftp_host_name, sftp_host_directory, sftp_host_port, sftp_client_username, "
            + "sftp_client_private_key_password, sftp_host_public_key_filename, sftp_host_public_key_filedata, "
            + "sftp_client_private_key_filename, sftp_client_private_key_filedata, "
            + "pgp_customer_public_key_filename, pgp_customer_public_key_filedata, "
            + "pgp_internal_public_key_filename, pgp_internal_public_key_filedata, "
            + "output_format, security_infrastructure, security_architecture";

    static final RowMapper<JsonExtractTechnicalDetails> CORE = rs -> {
        JsonExtractTechnicalDetails e = new JsonExtractTechnicalDetails();
        e.setUuid(rs.getString("uuid"));
        e.setName(rs.getString("name"));
        e.setSftpHostName(rs.getString("sftp_host_name"));
        e.setSftpHostDirectory(rs.getString("sftp_host_directory"));
        e.setSftpHostPort(rs.getString("sftp_host_port"));
        e.setSftpClientUsername(rs.getString("sftp_client_username"));
        e.setSftpClientPrivateKeyPassword(rs.getString("sftp_client_private_key_password"));
        e.setSftpHostPublicKeyFilename(rs.getString("sftp_host_public_key_filename"));
        e.setSftpHostPublicKeyFileData(rs.getString("sftp_host_public_key_filedata"));
        e.setSftpClientPrivateKeyFilename(rs.getString("sftp_client_private_key_filename"));
        e.setSftpClientPrivateKeyFileData(rs.getString("sftp_client_private_key_filedata"));
        e.setPgpCustomerPublicKeyFilename(rs.getString("pgp_customer_public_key_filename"));
        e.setPgpCustomerPublicKeyFileData(rs.getString("pgp_customer_public_key_filedata"));
        e.setPgpInternalPublicKeyFilename(rs.getString("pgp_internal_public_key_filename"));
        e.setPgpInternalPublicKeyFileData(rs.getString("pgp_internal_public_key_filedata"));
        e.setOutputFormat(rs.getObject("output_format") == null ? null : rs.getShort("output_format"));
        e.setSecurityInfrastructure(
                rs.getObject("security_infrastructure") == null ? null : rs.getShort("security_infrastructure"));
        e.setSecurityArchitecture(
                rs.getObject("security_architecture") == null ? null : rs.getShort("security_architecture"));
        return e;
    };

    public Optional<JsonExtractTechnicalDetails> getExtractTechnicalDetails(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM extract_technical_details WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }
}
