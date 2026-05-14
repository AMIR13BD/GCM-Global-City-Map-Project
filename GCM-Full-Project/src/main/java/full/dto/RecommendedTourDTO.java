package full.dto;

import java.io.Serializable;
import java.util.Collections;
import java.util.List;

/**
 * One recommended itinerary for a city (first tour row for that city in DB).
 */
public class RecommendedTourDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int tourId;
    private final int cityId;
    private final String description;
    private final List<TourStopDTO> stops;

    public RecommendedTourDTO(int tourId, int cityId, String description, List<TourStopDTO> stops) {
        this.tourId = tourId;
        this.cityId = cityId;
        this.description = description != null ? description : "";
        this.stops = stops != null ? stops : Collections.emptyList();
    }

    public int getTourId() { return tourId; }
    public int getCityId() { return cityId; }
    public String getDescription() { return description; }
    public List<TourStopDTO> getStops() { return stops; }
}
