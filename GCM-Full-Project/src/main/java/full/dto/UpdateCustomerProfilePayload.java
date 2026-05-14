package full.dto;

import java.io.Serializable;

/** Customer edits own contact info, optional new password, optional full card refresh. Empty card digits = leave payment as-is on server. */
public final class UpdateCustomerProfilePayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int customerId;
    private final String fullName;
    private final String phone;
    private final String email;
    private final String newPassword;
    private final String cardNumber;
    private final String cardExpiryMmYy;
    private final String cardCvv;

    public UpdateCustomerProfilePayload(int customerId, String fullName, String phone, String email,
                                        String newPassword,
                                        String cardNumber, String cardExpiryMmYy, String cardCvv) {
        this.customerId = customerId;
        this.fullName = fullName != null ? fullName : "";
        this.phone = phone != null ? phone : "";
        this.email = email != null ? email : "";
        this.newPassword = newPassword != null ? newPassword : "";
        this.cardNumber = cardNumber != null ? cardNumber : "";
        this.cardExpiryMmYy = cardExpiryMmYy != null ? cardExpiryMmYy : "";
        this.cardCvv = cardCvv != null ? cardCvv : "";
    }

    public int getCustomerId() {
        return customerId;
    }

    public String getFullName() {
        return fullName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }

    /** Empty = do not change password. */
    public String getNewPassword() {
        return newPassword;
    }

    /** Empty = keep existing stored card digits. Otherwise full PAN (will be normalized). */
    public String getCardNumber() {
        return cardNumber;
    }

    /** Used only when supplying a new card number. */
    public String getCardExpiryMmYy() {
        return cardExpiryMmYy;
    }

    public String getCardCvv() {
        return cardCvv;
    }
}
