package full.dto;

import java.io.Serializable;

/** City info for catalog search (approved cities only for public). */
public class CityCatalogDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int cityId;
    private final String cityName;
    private final int mapsCount;
    private final String mapDescriptions; // concatenated or main description
    private final int poiCount;
    private final int tourCount;
    private final double oneTimePrice;
    private final double subscriptionPrice;
    private final Double latitude;
    private final Double longitude;

    public CityCatalogDTO(int cityId, String cityName, int mapsCount, String mapDescriptions,
                          int poiCount, int tourCount, double oneTimePrice, double subscriptionPrice,
                          Double latitude, Double longitude) {
        this.cityId = cityId;
        this.cityName = cityName;
        this.mapsCount = mapsCount;
        this.mapDescriptions = mapDescriptions;
        this.poiCount = poiCount;
        this.tourCount = tourCount;
        this.oneTimePrice = oneTimePrice;
        this.subscriptionPrice = subscriptionPrice;
        this.latitude = latitude;
        this.longitude = longitude;
    }

    public int getCityId() { return cityId; }
    public String getCityName() { return cityName; }
    public int getMapsCount() { return mapsCount; }
    public String getMapDescriptions() { return mapDescriptions; }
    public int getPoiCount() { return poiCount; }
    public int getTourCount() { return tourCount; }
    public double getOneTimePrice() { return oneTimePrice; }
    public double getSubscriptionPrice() { return subscriptionPrice; }
    public Double getLatitude() { return latitude; }
    public Double getLongitude() { return longitude; }
}
