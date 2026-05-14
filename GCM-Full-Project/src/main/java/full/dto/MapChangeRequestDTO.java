package full.dto;

import java.io.Serializable;

public class MapChangeRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int requestId;
    private final String actionType;
    private final int cityId;
    private final String cityName;
    private final Integer mapId;
    private final String title;
    private final String shortDescription;
    private final String mapImagePath;
    private final int requestedByUserId;
    private final String requestedByEmail;
    private final String status;
    private final String createdAt;

    public MapChangeRequestDTO(int requestId, String actionType, int cityId, String cityName, Integer mapId,
                               String title, String shortDescription, String mapImagePath,
                               int requestedByUserId, String requestedByEmail, String status, String createdAt) {
        this.requestId = requestId;
        this.actionType = actionType != null ? actionType : "";
        this.cityId = cityId;
        this.cityName = cityName != null ? cityName : "";
        this.mapId = mapId;
        this.title = title != null ? title : "";
        this.shortDescription = shortDescription != null ? shortDescription : "";
        this.mapImagePath = mapImagePath != null ? mapImagePath : "";
        this.requestedByUserId = requestedByUserId;
        this.requestedByEmail = requestedByEmail != null ? requestedByEmail : "";
        this.status = status != null ? status : "";
        this.createdAt = createdAt != null ? createdAt : "";
    }

    public int getRequestId() { return requestId; }
    public String getActionType() { return actionType; }
    public int getCityId() { return cityId; }
    public String getCityName() { return cityName; }
    public Integer getMapId() { return mapId; }
    public String getTitle() { return title; }
    public String getShortDescription() { return shortDescription; }
    public String getMapImagePath() { return mapImagePath; }
    public int getRequestedByUserId() { return requestedByUserId; }
    public String getRequestedByEmail() { return requestedByEmail; }
    public String getStatus() { return status; }
    public String getCreatedAt() { return createdAt; }
}
