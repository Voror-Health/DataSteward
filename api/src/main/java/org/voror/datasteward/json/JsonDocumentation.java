package org.voror.datasteward.json;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * JSON DTO for a document ({@code documentation} table). Ported from
 * {@code ...datasharingmanager.models.JsonDocumentation} (extends {@link JsonItem}).
 * {@code fileData} is base64-encoded content.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public final class JsonDocumentation extends JsonItem {

    private String title;
    private String filename;
    private String fileData;

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getFilename() {
        return filename;
    }

    public void setFilename(String filename) {
        this.filename = filename;
    }

    public String getFileData() {
        return fileData;
    }

    public void setFileData(String fileData) {
        this.fileData = fileData;
    }
}
