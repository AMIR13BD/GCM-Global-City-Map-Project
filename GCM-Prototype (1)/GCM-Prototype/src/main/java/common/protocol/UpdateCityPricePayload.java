package common.protocol;

import java.io.Serializable;

public class UpdateCityPricePayload implements Serializable {
    private final int cityId;
    private final double newPrice;

    public UpdateCityPricePayload(int cityId, double newPrice) {
        this.cityId = cityId;
        this.newPrice = newPrice;
    }

    public int getCityId() {
        return cityId;
    }

    public double getNewPrice() {
        return newPrice;
    }
}
