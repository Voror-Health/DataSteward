package org.voror.datasteward.enums;

import java.util.HashMap;
import java.util.Map;

/**
 * Item types used in the {@code master_mapping} table to describe how DSM
 * entities are linked to one another.
 *
 * <p>Ported verbatim (ids unchanged) from
 * {@code org.endeavourhealth.core.database.dal.datasharingmanager.enums.MapType}
 * so the numeric ids continue to match the seeded {@code map_type} lookup rows
 * (see {@code database/mysql/datasteward/03_reference_data.sql}).</p>
 */
public enum MapType {
    SERVICE((short) 0),
    ORGANISATION((short) 1),
    REGION((short) 2),
    DATASHARINGAGREEMENT((short) 3),
    DATAFLOW((short) 4),
    DATAPROCESSINGAGREEMENT((short) 5),
    COHORT((short) 6),
    DATASET((short) 7),
    PUBLISHER((short) 8),
    SUBSCRIBER((short) 9),
    PURPOSE((short) 10),
    BENEFIT((short) 11),
    DOCUMENT((short) 12),
    DATAEXCHANGE((short) 13),
    PROJECT((short) 14),
    EXTRACTTECHNICALDETAILS((short) 15),
    SCHEDULE((short) 16);

    private final short mapType;

    MapType(short mapType) {
        this.mapType = mapType;
    }

    public short getMapType() {
        return mapType;
    }

    private static final Map<Short, String> BY_TYPE_ID = new HashMap<>();

    static {
        for (MapType e : values()) {
            BY_TYPE_ID.put(e.getMapType(), e.name());
        }
    }

    public static String valueOfTypeId(Short typeId) {
        return BY_TYPE_ID.getOrDefault(typeId, "UnknownType");
    }

    public static String valueOfTypeId(Short typeId, boolean spaced) {
        if (typeId.equals(DATASHARINGAGREEMENT.getMapType())) return "DATA SHARING AGREEMENT";
        if (typeId.equals(DATAPROCESSINGAGREEMENT.getMapType())) return "DATA PROCESSING AGREEMENT";
        if (typeId.equals(EXTRACTTECHNICALDETAILS.getMapType())) return "EXTRACT TECHNICAL DETAILS";
        return BY_TYPE_ID.get(typeId);
    }
}
