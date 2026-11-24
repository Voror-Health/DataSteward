package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * JSON DTO for a purpose/benefit ({@code purpose} table). Ported from
 * {@code ...datasharingmanager.models.JsonPurpose} (extends {@link JsonItem} for {@code uuid}).
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonPurpose extends JsonItem {

    private String title;
    private String detail;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }
}
