package full.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

public class PurchaseDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int purchaseId;
    private final int cityId;
    private final String cityName;
    private final String purchaseType; // ONETIME | SUBSCRIPTION
    private final double amount;
    private final LocalDateTime purchaseDate;
    private final LocalDateTime subscriptionEndDate; // null for one-time

    public PurchaseDTO(int purchaseId, int cityId, String cityName, String purchaseType,
                       double amount, LocalDateTime purchaseDate, LocalDateTime subscriptionEndDate) {
        this.purchaseId = purchaseId;
        this.cityId = cityId;
        this.cityName = cityName;
        this.purchaseType = purchaseType;
        this.amount = amount;
        this.purchaseDate = purchaseDate;
        this.subscriptionEndDate = subscriptionEndDate;
    }

    public int getPurchaseId() { return purchaseId; }
    public int getCityId() { return cityId; }
    public String getCityName() { return cityName; }
    public String getPurchaseType() { return purchaseType; }
    public double getAmount() { return amount; }
    public LocalDateTime getPurchaseDate() { return purchaseDate; }
    public LocalDateTime getSubscriptionEndDate() { return subscriptionEndDate; }
}
