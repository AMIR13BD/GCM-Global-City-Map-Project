package full.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Subscription ending within 7 days – for renewal reminder. */
public class SubscriptionReminderDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int purchaseId;
    private final String cityName;
    private final LocalDateTime endDate;

    public SubscriptionReminderDTO(int purchaseId, String cityName, LocalDateTime endDate) {
        this.purchaseId = purchaseId;
        this.cityName = cityName;
        this.endDate = endDate;
    }

    public int getPurchaseId() { return purchaseId; }
    public String getCityName() { return cityName; }
    public LocalDateTime getEndDate() { return endDate; }
}
