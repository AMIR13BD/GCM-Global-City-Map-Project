package common.dto;

import java.io.Serializable;

public class MapDTO implements Serializable {

    private final int mapId;
    private final String title;
    private final String shortDescription;

    public MapDTO(int mapId, String title, String shortDescription) {
        this.mapId = mapId;
        this.title = title;
        this.shortDescription = shortDescription;
    }

    public int getMapId() {
        return mapId;
    }

    public String getTitle() {
        return title;
    }

    public String getShortDescription() {
        return shortDescription;
    }

    @Override
    public String toString() {
        return "MapDTO{" +
                "mapId=" + mapId +
                ", title='" + title + '\'' +
                ", shortDescription='" + shortDescription + '\'' +
                '}';
    }
}
