package full.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Purchase row for admin list (includes customer name). */
public class PurchaseWithCustomerDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int purchaseId;
    private final String customerName;
    private final String cityName;
    private final String purchaseType;
    private final double amount;
    private final LocalDateTime purchaseDate;

    public PurchaseWithCustomerDTO(int purchaseId, String customerName, String cityName,
                                   String purchaseType, double amount, LocalDateTime purchaseDate) {
        this.purchaseId = purchaseId;
        this.customerName = customerName;
        this.cityName = cityName;
        this.purchaseType = purchaseType;
        this.amount = amount;
        this.purchaseDate = purchaseDate;
    }

    public int getPurchaseId() { return purchaseId; }
    public String getCustomerName() { return customerName; }
    public String getCityName() { return cityName; }
    public String getPurchaseType() { return purchaseType; }
    public double getAmount() { return amount; }
    public LocalDateTime getPurchaseDate() { return purchaseDate; }
}
