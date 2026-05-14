package full.dto;

import java.io.Serializable;

public class PendingCityChangesQueryPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int queryingUserId;

    public PendingCityChangesQueryPayload(int queryingUserId) {
        this.queryingUserId = queryingUserId;
    }

    public int getQueryingUserId() { return queryingUserId; }
}
