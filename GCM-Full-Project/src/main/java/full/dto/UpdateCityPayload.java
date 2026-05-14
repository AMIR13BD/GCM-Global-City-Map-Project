package full.dto;

import java.io.Serializable;

/** Proposed edits to an existing city (name and/or coordinates). */
public class UpdateCityPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int cityId;
    /** New display name (required; send current name if only changing coordinates). */
    private final String newName;
    /** Optional coordinates for map preview; omit both to leave unchanged. */
    private final Double latitude;
    private final Double longitude;
    private final int submittedByUserId;

    public UpdateCityPayload(int cityId, String newName, Double latitude, Double longitude, int submittedByUserId) {
        this.cityId = cityId;
        this.newName = newName;
        this.latitude = latitude;
        this.longitude = longitude;
        this.submittedByUserId = submittedByUserId;
    }

    public int getCityId() { return cityId; }
    public String getNewName() { return newName; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public int getSubmittedByUserId() { return submittedByUserId; }
}
