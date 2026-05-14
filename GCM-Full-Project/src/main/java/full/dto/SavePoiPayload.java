package full.dto;

import java.io.Serializable;

/** Create (poiId &lt;= 0) or update POI for a map/site. */
public class SavePoiPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int poiId;
    private final int mapId;
    private final String name;
    private final double locationX;
    private final double locationY;
    private final String category;
    private final String description;
    private final boolean accessible;

    public SavePoiPayload(int poiId, int mapId, String name, double locationX, double locationY,
                          String category, String description, boolean accessible) {
        this.poiId = poiId;
        this.mapId = mapId;
        this.name = name == null ? "" : name.trim();
        this.locationX = locationX;
        this.locationY = locationY;
        this.category = category == null ? "" : category.trim();
        this.description = description == null ? "" : description.trim();
        this.accessible = accessible;
    }

    public int getPoiId() { return poiId; }
    public int getMapId() { return mapId; }
    public String getName() { return name; }
    public double getLocationX() { return locationX; }
    public double getLocationY() { return locationY; }
    public String getCategory() { return category; }
    public String getDescription() { return description; }
    public boolean isAccessible() { return accessible; }
}
