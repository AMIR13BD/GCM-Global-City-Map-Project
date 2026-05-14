package full.dto;

import java.io.Serializable;

public class AddMapPayload implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int cityId;
    private final String title;
    private final String shortDescription;
    private final String mapImagePath;
    /** Submitting employee user_id (from login); used for approval workflow */
    private final int submittedByUserId;

    public AddMapPayload(int cityId, String title, String shortDescription, String mapImagePath, int submittedByUserId) {
        this.cityId = cityId;
        this.title = title;
        this.shortDescription = shortDescription;
        this.mapImagePath = mapImagePath;
        this.submittedByUserId = submittedByUserId;
    }

    public int getCityId() { return cityId; }
    public String getTitle() { return title; }
    public String getShortDescription() { return shortDescription; }
    public String getMapImagePath() { return mapImagePath; }
    public int getSubmittedByUserId() { return submittedByUserId; }
}
