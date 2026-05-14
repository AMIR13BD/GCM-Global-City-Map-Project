package full.dto;

import java.io.Serializable;

public class CustomerMapNoticeDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int noticeId;
    private final int cityId;
    private final String cityName;
    private final String message;
    private final String createdAt;
    private final boolean read;

    public CustomerMapNoticeDTO(int noticeId, int cityId, String cityName, String message, String createdAt, boolean read) {
        this.noticeId = noticeId;
        this.cityId = cityId;
        this.cityName = cityName != null ? cityName : "";
        this.message = message != null ? message : "";
        this.createdAt = createdAt != null ? createdAt : "";
        this.read = read;
    }

    public int getNoticeId() { return noticeId; }
    public int getCityId() { return cityId; }
    public String getCityName() { return cityName; }
    public String getMessage() { return message; }
    public String getCreatedAt() { return createdAt; }
    public boolean isRead() { return read; }
}
