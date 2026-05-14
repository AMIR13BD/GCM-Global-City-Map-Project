package common.protocol;

import java.io.Serializable;

public class GetCityMapsPayload implements Serializable {
    private final int cityId;

    public GetCityMapsPayload(int cityId) {
        this.cityId = cityId;
    }

    public int getCityId() {
        return cityId;
    }
}
