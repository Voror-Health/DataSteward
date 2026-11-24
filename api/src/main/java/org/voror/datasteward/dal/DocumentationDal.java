package org.voror.datasteward.dal;

import org.voror.common.db.RowMapper;
import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.json.JsonDocumentation;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Raw-SQL DAL for the {@code documentation} table. Port of {@code RdbmsCoreDocumentationDal}.
 * {@code file_data} is base64-encoded content (included here; a list view may prefer a
 * metadata-only projection later).
 */
public class DocumentationDal {

    private static final String COLS = "uuid, title, filename, filedata";

    static final RowMapper<JsonDocumentation> CORE = rs -> {
        JsonDocumentation d = new JsonDocumentation();
        d.setUuid(rs.getString("uuid"));
        d.setTitle(rs.getString("title"));
        d.setFilename(rs.getString("filename"));
        d.setFileData(rs.getString("filedata"));
        return d;
    };

    public Optional<JsonDocumentation> getDocument(String uuid) throws SQLException {
        String sql = "SELECT " + COLS + " FROM documentation WHERE uuid = ?";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).queryOne(sql, CORE, uuid);
        }
    }

    public List<JsonDocumentation> getDocumentsFromList(List<String> uuids) throws SQLException {
        if (uuids == null || uuids.isEmpty()) {
            return new ArrayList<>();
        }
        String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
        String sql = "SELECT " + COLS + " FROM documentation WHERE uuid IN (" + placeholders + ")";
        try (Connection c = DataStewardDb.getConnection()) {
            return new SqlExecutor(c).query(sql, CORE, uuids.toArray());
        }
    }
}
