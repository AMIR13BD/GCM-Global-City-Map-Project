package full.dto;

import java.io.Serializable;

/** One map/site row for catalog search-by-section (includes parent city). */
public class MapSearchHitDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int mapId;
    private final int cityId;
    private final String cityName;
    private final String title;
    private final String shortDescription;
    private final String imagePath;

    public MapSearchHitDTO(int mapId, int cityId, String cityName, String title,
                           String shortDescription, String imagePath) {
        this.mapId = mapId;
        this.cityId = cityId;
        this.cityName = cityName != null ? cityName : "";
        this.title = title != null ? title : "";
        this.shortDescription = shortDescription != null ? shortDescription : "";
        this.imagePath = imagePath != null ? imagePath : "";
    }

    public int getMapId() { return mapId; }
    public int getCityId() { return cityId; }
    public String getCityName() { return cityName; }
    public String getTitle() { return title; }
    public String getShortDescription() { return shortDescription; }
    public String getImagePath() { return imagePath; }
}
