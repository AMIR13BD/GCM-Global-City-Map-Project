package full.dto;

import java.io.Serializable;

public class RespondToTicketPayload implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int ticketId;
    private final String responseText;

    public RespondToTicketPayload(int ticketId, String responseText) {
        this.ticketId = ticketId;
        this.responseText = responseText;
    }

    public int getTicketId() { return ticketId; }
    public String getResponseText() { return responseText; }
}
