package full.dto;

import java.io.Serializable;

/** One ordered stop on a city tour (links a place to its site/map). */
public class TourStopDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int orderIdx;
    private final int recommendedMinutes;
    private final String placeName;
    private final String siteName;
    private final String category;

    public TourStopDTO(int orderIdx, int recommendedMinutes, String placeName, String siteName, String category) {
        this.orderIdx = orderIdx;
        this.recommendedMinutes = recommendedMinutes;
        this.placeName = placeName != null ? placeName : "";
        this.siteName = siteName != null ? siteName : "";
        this.category = category != null ? category : "";
    }

    public int getOrderIdx() { return orderIdx; }
    public int getRecommendedMinutes() { return recommendedMinutes; }
    public String getPlaceName() { return placeName; }
    public String getSiteName() { return siteName; }
    public String getCategory() { return category; }
}
