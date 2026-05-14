package full.dto;

import java.io.Serializable;

/** Create or update the recommended tour blurb for a city (catalog left panel). */
public class SaveTourPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int cityId;
    private final String description;

    public SaveTourPayload(int cityId, String description) {
        this.cityId = cityId;
        this.description = description == null ? "" : description.trim();
    }

    public int getCityId() { return cityId; }
    public String getDescription() { return description; }
}
