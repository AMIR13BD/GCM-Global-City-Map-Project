package full.dto;

import java.io.Serializable;

public class CustomerDTO implements Serializable {

    private static final long serialVersionUID = 2L;

    private final int customerId;
    private final String fullName;
    private final String username;
    private final String phone;
    private final String email;
    /** Display-only masking of stored card digits (never full PAN). */
    private final String maskedCard;
    /** Expiry MM/YY as stored after registration/update. */
    private final String cardExpiryMmYy;

    public CustomerDTO(int customerId, String fullName, String username, String phone, String email,
                       String maskedCard, String cardExpiryMmYy) {
        this.customerId = customerId;
        this.fullName = fullName;
        this.username = username;
        this.phone = phone;
        this.email = email;
        this.maskedCard = maskedCard != null ? maskedCard : "—";
        this.cardExpiryMmYy = cardExpiryMmYy != null ? cardExpiryMmYy : "";
    }

    public int getCustomerId() {
        return customerId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getUsername() {
        return username;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    public String getMaskedCard() {
        return maskedCard;
    }

    public String getCardExpiryMmYy() {
        return cardExpiryMmYy;
    }
}
