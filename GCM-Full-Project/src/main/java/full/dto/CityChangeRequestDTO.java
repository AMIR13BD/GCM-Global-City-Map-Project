package full.dto;

import java.io.Serializable;

public class CityChangeRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int requestId;
    private final String actionType;
    /** Null when action is ADD_CITY (no existing row yet). */
    private final Integer targetCityId;
    /** Existing city label for UPDATE; may be blank for ADD. */
    private final String previousCityName;
    private final String proposedCityName;
    private final Double latitude;
    private final Double longitude;
    private final int requestedByUserId;
    private final String requestedByEmail;
    private final String createdAt;

    public CityChangeRequestDTO(int requestId, String actionType, Integer targetCityId, String previousCityName,
                               String proposedCityName, Double latitude, Double longitude,
                               int requestedByUserId, String requestedByEmail, String createdAt) {
        this.requestId = requestId;
        this.actionType = actionType != null ? actionType : "";
        this.targetCityId = targetCityId;
        this.previousCityName = previousCityName != null ? previousCityName : "";
        this.proposedCityName = proposedCityName != null ? proposedCityName : "";
        this.latitude = latitude;
        this.longitude = longitude;
        this.requestedByUserId = requestedByUserId;
        this.requestedByEmail = requestedByEmail != null ? requestedByEmail : "";
        this.createdAt = createdAt != null ? createdAt : "";
    }

    public int getRequestId() { return requestId; }
    public String getActionType() { return actionType; }
    public Integer getTargetCityId() { return targetCityId; }
    public String getPreviousCityName() { return previousCityName; }
    public String getProposedCityName() { return proposedCityName; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
    public int getRequestedByUserId() { return requestedByUserId; }
    public String getRequestedByEmail() { return requestedByEmail; }
    public String getCreatedAt() { return createdAt; }
}
