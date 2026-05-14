package full.dto;

import java.io.Serializable;

/** Payload for SEARCH_CATALOG: by city name, POI name, or description text. */
public class SearchPayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String query;

    public SearchPayload(String query) {
        this.query = query == null ? "" : query.trim();
    }

    public String getQuery() {
        return query;
    }
}
