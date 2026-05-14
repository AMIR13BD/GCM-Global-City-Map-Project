package full.dto;

import java.io.Serializable;

/** Payload for one-time or subscription purchase. customerId from session; cityId + months (for subscription). */
public class PurchasePayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int customerId;
    private final int cityId;
    private final String purchaseType; // ONETIME | SUBSCRIPTION
    private final int subscriptionMonths; // 1..6 for SUBSCRIPTION, ignored for ONETIME

    public PurchasePayload(int customerId, int cityId, String purchaseType, int subscriptionMonths) {
        this.customerId = customerId;
        this.cityId = cityId;
        this.purchaseType = purchaseType;
        this.subscriptionMonths = subscriptionMonths;
    }

    public int getCustomerId() { return customerId; }
    public int getCityId() { return cityId; }
    public String getPurchaseType() { return purchaseType; }
    public int getSubscriptionMonths() { return subscriptionMonths; }
}
