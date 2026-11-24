package org.voror.datasteward.json;

import java.util.UUID;

/**
 * Base for DTOs that carry a {@code uuid}. Ported from
 * {@code org.endeavourhealth.core.database.dal.datasharingmanager.models.JsonItem}.
 */
public abstract class JsonItem {

    private String uuid;

    public String getUuid() {
        return uuid;
    }

    public void setUuid(String uuid) {
        this.uuid = uuid;
    }

    /** Generate a uuid if the caller omitted one (on save). */
    public void setUuidIfRequired() {
        if (this.uuid == null) {
            this.uuid = UUID.randomUUID().toString();
        }
    }
}
