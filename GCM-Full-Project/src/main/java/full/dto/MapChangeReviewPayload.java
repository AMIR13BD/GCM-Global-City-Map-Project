package full.dto;

import java.io.Serializable;

public class MapChangeReviewPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int requestId;
    private final int reviewerUserId;

    public MapChangeReviewPayload(int requestId, int reviewerUserId) {
        this.requestId = requestId;
        this.reviewerUserId = reviewerUserId;
    }

    public int getRequestId() { return requestId; }
    public int getReviewerUserId() { return reviewerUserId; }
}
