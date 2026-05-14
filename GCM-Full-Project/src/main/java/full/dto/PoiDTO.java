package full.dto;

import java.io.Serializable;

/** Point of interest on a map (e.g. restaurant, landmark) for catalog / guides. */
public class PoiDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int poiId;
    private final int mapId;
    private final String name;
    private final double locationX;
    private final double locationY;
    private final String category;
    private final String description;
    private final boolean accessible;

    public PoiDTO(int poiId, int mapId, String name, double locationX, double locationY,
                  String category, String description, boolean accessible) {
        this.poiId = poiId;
        this.mapId = mapId;
        this.name = name != null ? name : "";
        this.locationX = locationX;
        this.locationY = locationY;
        this.category = category != null ? category : "";
        this.description = description != null ? description : "";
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
