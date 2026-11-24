package org.voror.datasteward.dal;

import org.voror.common.db.SqlExecutor;
import org.voror.datasteward.enums.MapType;

import java.sql.SQLException;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Display names for the items at either end of a {@code master_mapping} row, for the audit trail
 * (legacy {@code AuditCompareLogic.generateListDifferenceAuditJson} also listed names, not bare uuids).
 */
final class NameLookup {

    private NameLookup() {
    }

    /** {@code table.column} holding the name of an item of this map type, or null if there is none. */
    static String[] source(short mapType) {
        MapType type = null;
        for (MapType t : MapType.values()) {
            if (t.getMapType() == mapType) {
                type = t;
            }
        }
        if (type == null) {
            return null;
        }
        return switch (type) {
            case SERVICE, ORGANISATION, PUBLISHER, SUBSCRIBER -> new String[]{"organisation", "name"};
            case REGION -> new String[]{"region", "name"};
            case DATASHARINGAGREEMENT -> new String[]{"data_sharing_agreement", "name"};
            case DATAPROCESSINGAGREEMENT -> new String[]{"data_processing_agreement", "name"};
            case COHORT -> new String[]{"cohort", "name"};
            case DATASET -> new String[]{"dataset", "name"};
            case PROJECT -> new String[]{"project", "name"};
            case PURPOSE, BENEFIT -> new String[]{"purpose", "title"};
            case DOCUMENT -> new String[]{"documentation", "filename"};
            default -> null;
        };
    }

    /** "name (uuid)" for each uuid, or just the uuid when the item no longer exists. */
    static List<String> describe(SqlExecutor sql, short mapType, Collection<String> uuids) throws SQLException {
        Map<String, String> names = new HashMap<>();
        String[] src = source(mapType);
        if (src != null && !uuids.isEmpty()) {
            String placeholders = uuids.stream().map(u -> "?").collect(Collectors.joining(", "));
            for (String[] row : sql.query("SELECT uuid, " + src[1] + " FROM " + src[0] + " WHERE uuid IN (" + placeholders + ")",
                    rs -> new String[]{rs.getString(1), rs.getString(2)}, uuids.toArray())) {
                names.put(row[0], row[1]);
            }
        }
        return uuids.stream().map(u -> names.containsKey(u) ? names.get(u) + " (" + u + ")" : u).toList();
    }
}
