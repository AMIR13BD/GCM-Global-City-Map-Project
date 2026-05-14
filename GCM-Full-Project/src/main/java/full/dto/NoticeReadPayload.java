package full.dto;

import java.io.Serializable;

public class NoticeReadPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int noticeId;
    private final int customerId;

    public NoticeReadPayload(int noticeId, int customerId) {
        this.noticeId = noticeId;
        this.customerId = customerId;
    }

    public int getNoticeId() { return noticeId; }
    public int getCustomerId() { return customerId; }
}
