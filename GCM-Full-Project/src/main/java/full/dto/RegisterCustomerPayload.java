package full.dto;

import java.io.Serializable;

public class RegisterCustomerPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String fullName;
    private final String username;
    private final String password;
    private final String phone;
    private final String email;
    private final String cardNumber;
    private final String cardExpiryMmYy;
    private final String cardCvv;

    public RegisterCustomerPayload(String fullName, String username, String password, String phone, String email) {
        this(fullName, username, password, phone, email, "", "", "");
    }

    public RegisterCustomerPayload(String fullName, String username, String password, String phone, String email,
                                   String cardNumber, String cardExpiryMmYy, String cardCvv) {
        this.fullName = fullName;
        this.username = username;
        this.password = password;
        this.phone = phone;
        this.email = email;
        this.cardNumber = cardNumber != null ? cardNumber : "";
        this.cardExpiryMmYy = cardExpiryMmYy != null ? cardExpiryMmYy : "";
        this.cardCvv = cardCvv != null ? cardCvv : "";
    }

    public String getFullName() { return fullName; }
    public String getUsername() { return username; }
    public String getPassword() { return password; }
    public String getPhone() { return phone; }
    public String getEmail() { return email; }
    public String getCardNumber() { return cardNumber; }
    public String getCardExpiryMmYy() { return cardExpiryMmYy; }
    public String getCardCvv() { return cardCvv; }
}
