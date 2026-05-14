package full.dto;

import java.io.Serializable;

public class AddCityPayload implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String cityName;
    private final int submittedByUserId;
    /** Optional catalogue map coordinates when creating a city */
    private final Double latitude;
    private final Double longitude;

    /** Prefer {@link #AddCityPayload(String, int)} with staff actor id. */
    public AddCityPayload(String cityName) {
        this(cityName, 0, null, null);
    }

    public AddCityPayload(String cityName, int submittedByUserId) {
        this(cityName, submittedByUserId, null, null);
    }

    public AddCityPayload(String cityName, int submittedByUserId, Double latitude, Double longitude) {
        this.cityName = cityName;
        this.submittedByUserId = submittedByUserId;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public String getCityName() { return cityName; }
    public int getSubmittedByUserId() { return submittedByUserId; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
}
