package full.server.assistant;

import java.util.Collections;
import java.util.List;

/** One topic block parsed from assistant/knowledge-base.txt */
public final class KbArticle {

    private final String id;
    private final boolean ticketForward;
    private final boolean fallbackOnly;
    private final int priority;
    private final List<String> keywords;
    private final String response;

    public KbArticle(String id, boolean ticketForward, boolean fallbackOnly, int priority,
                     List<String> keywords, String response) {
        this.id = id;
        this.ticketForward = ticketForward;
        this.fallbackOnly = fallbackOnly;
        this.priority = priority;
        this.keywords = Collections.unmodifiableList(keywords);
        this.response = response;
    }

    public String id() {
        return id;
    }

    public boolean ticketForward() {
        return ticketForward;
    }

    public boolean fallbackOnly() {
        return fallbackOnly;
    }

    public int priority() {
        return priority;
    }

    public List<String> keywords() {
        return keywords;
    }

    public String response() {
        return response;
    }
}
