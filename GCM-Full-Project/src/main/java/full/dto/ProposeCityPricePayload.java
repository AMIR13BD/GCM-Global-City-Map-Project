package full.dto;

import java.io.Serializable;

/** Content manager proposes new catalog prices; null field means leave that price unchanged on approval. */
public class ProposeCityPricePayload implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int cityId;
    private final int submittedByUserId;
    private final Double newOneTimePrice;
    private final Double newSubscriptionPrice;

    public ProposeCityPricePayload(int cityId, int submittedByUserId,
                                   Double newOneTimePrice, Double newSubscriptionPrice) {
        this.cityId = cityId;
        this.submittedByUserId = submittedByUserId;
        this.newOneTimePrice = newOneTimePrice;
        this.newSubscriptionPrice = newSubscriptionPrice;
    }

    public int getCityId() {
        return cityId;
    }

    public int getSubmittedByUserId() {
        return submittedByUserId;
    }

    /** May be null when only subscription is proposed. */
    public Double getNewOneTimePrice() {
        return newOneTimePrice;
    }

    /** May be null when only one-time is proposed. */
    public Double getNewSubscriptionPrice() {
        return newSubscriptionPrice;
    }
}
