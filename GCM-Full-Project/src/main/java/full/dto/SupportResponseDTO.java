package full.dto;

import java.io.Serializable;

public class SupportResponseDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private final String botResponse;
    private final boolean forwardedToRep;

    public SupportResponseDTO(String botResponse, boolean forwardedToRep) {
        this.botResponse = botResponse;
        this.forwardedToRep = forwardedToRep;
    }

    public String getBotResponse() { return botResponse; }
    public boolean isForwardedToRep() { return forwardedToRep; }
}
