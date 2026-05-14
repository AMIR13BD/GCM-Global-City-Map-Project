package full.dto;

import java.io.Serializable;

public class SupportMessagePayload implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int customerId;
    private final String message;

    public SupportMessagePayload(int customerId, String message) {
        this.customerId = customerId;
        this.message = message;
    }

    public int getCustomerId() { return customerId; }
    public String getMessage() { return message; }
}
