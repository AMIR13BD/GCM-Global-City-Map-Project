package full.server;

import full.server.assistant.AssistantBrain;
import full.server.assistant.KbArticle;

/**
 * Virtual assistant entry point. Actual answers live in assistant/knowledge-base.txt and are scored
 * by {@link AssistantBrain} — add topics there instead of growing this class.
 */
public final class AssistantBot {

    public static final class TicketAnalysis {
        private final String botReply;
        private final boolean forwardToRep;

        public TicketAnalysis(String botReply, boolean forwardToRep) {
            this.botReply = botReply;
            this.forwardToRep = forwardToRep;
        }

        public String getBotReply() {
            return botReply;
        }

        public boolean isForwardToRep() {
            return forwardToRep;
        }
    }

    private AssistantBot() {}

    public static String casualChatReply(String raw) {
        return AssistantBrain.instance().matchChat(raw).article().response();
    }

    public static TicketAnalysis analyzeTicketSubmission(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            throw new IllegalArgumentException("Message required");
        }
        AssistantBrain.Match match = AssistantBrain.instance().matchTicket(raw.trim());
        KbArticle article = match.article();
        if (article.ticketForward()) {
            String txt = article.response();
            if (txt == null || txt.isBlank()) {
                return new TicketAnalysis(null, true);
            }
            return new TicketAnalysis(txt, true);
        }
        return new TicketAnalysis(article.response(), false);
    }
}
