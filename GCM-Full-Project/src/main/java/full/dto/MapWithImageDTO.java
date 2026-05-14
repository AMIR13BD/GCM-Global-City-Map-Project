package full.dto;

import java.io.Serializable;

public class MapWithImageDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int mapId;
    private final String title;
    private final String shortDescription;
    private final String imagePath;
    /** Employee submitting image change (>0 participates in CM approval workflow) */
    private final int submittedByUserId;

    public MapWithImageDTO(int mapId, String title, String shortDescription, String imagePath) {
        this(mapId, title, shortDescription, imagePath, 0);
    }

    public MapWithImageDTO(int mapId, String title, String shortDescription, String imagePath, int submittedByUserId) {
        this.mapId = mapId;
        this.title = title;
        this.shortDescription = shortDescription;
        this.imagePath = imagePath;
        this.submittedByUserId = submittedByUserId;
    }

    public int getMapId() { return mapId; }
    public String getTitle() { return title; }
    public String getShortDescription() { return shortDescription; }
    public String getImagePath() { return imagePath; }
    public int getSubmittedByUserId() { return submittedByUserId; }
}
