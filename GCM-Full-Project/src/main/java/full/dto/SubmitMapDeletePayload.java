package full.dto;

import java.io.Serializable;

public class SubmitMapDeletePayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int mapId;
    private final int submittedByUserId;

    public SubmitMapDeletePayload(int mapId, int submittedByUserId) {
        this.mapId = mapId;
        this.submittedByUserId = submittedByUserId;
    }

    public int getMapId() { return mapId; }
    public int getSubmittedByUserId() { return submittedByUserId; }
}
