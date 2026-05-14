package common.dto;

import java.io.Serializable;

public class CityDTO implements Serializable {

    private final int cityId;
    private final String cityName;
    private final int mapsCount;
    private final double oneTimePrice;

    public CityDTO(int cityId, String cityName, int mapsCount, double oneTimePrice) {
        this.cityId = cityId;
        this.cityName = cityName;
        this.mapsCount = mapsCount;
        this.oneTimePrice = oneTimePrice;
    }

    public int getCityId() {
        return cityId;
    }

    public String getCityName() {
        return cityName;
    }

    public int getMapsCount() {
        return mapsCount;
    }

    public double getOneTimePrice() {
        return oneTimePrice;
    }

    @Override
    public String toString() {
        return "CityDTO{" +
                "cityId=" + cityId +
                ", cityName='" + cityName + '\'' +
                ", mapsCount=" + mapsCount +
                ", oneTimePrice=" + oneTimePrice +
                '}';
    }
}
