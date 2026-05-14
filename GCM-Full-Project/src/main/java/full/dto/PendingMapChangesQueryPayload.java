package full.dto;

import java.io.Serializable;

/** cityId null means all cities (content manager only). */
public class PendingMapChangesQueryPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final Integer cityId;
    private final int queryingUserId;

    public PendingMapChangesQueryPayload(Integer cityId, int queryingUserId) {
        this.cityId = cityId;
        this.queryingUserId = queryingUserId;
    }

    public Integer getCityId() { return cityId; }
    public int getQueryingUserId() { return queryingUserId; }
}
