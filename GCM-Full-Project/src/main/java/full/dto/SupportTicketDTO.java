package full.dto;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Support ticket for admin list or customer history. */
public class SupportTicketDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int ticketId;
    private final int customerId;
    private final String customerName;
    private final String message;
    private final String botResponse;
    private final boolean forwardedToRep;
    private final String adminResponse;
    private final LocalDateTime respondedAt;
    private final LocalDateTime createdAt;

    public SupportTicketDTO(int ticketId, int customerId, String customerName, String message,
                            String botResponse, boolean forwardedToRep, String adminResponse,
                            LocalDateTime respondedAt, LocalDateTime createdAt) {
        this.ticketId = ticketId;
        this.customerId = customerId;
        this.customerName = customerName;
        this.message = message;
        this.botResponse = botResponse;
        this.forwardedToRep = forwardedToRep;
        this.adminResponse = adminResponse;
        this.respondedAt = respondedAt;
        this.createdAt = createdAt;
    }

    public int getTicketId() { return ticketId; }
    public int getCustomerId() { return customerId; }
    public String getCustomerName() { return customerName; }
    public String getMessage() { return message; }
    public String getBotResponse() { return botResponse; }
    public boolean isForwardedToRep() { return forwardedToRep; }
    public String getAdminResponse() { return adminResponse; }
    public LocalDateTime getRespondedAt() { return respondedAt; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
