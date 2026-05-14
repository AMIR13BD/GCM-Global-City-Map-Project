package full.dto;

import java.io.Serializable;

/** Pending catalog price proposal for manager approval. */
public class CityPriceChangeRequestDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    private final int requestId;
    private final int cityId;
    private final String cityName;
    private final double currentOneTimePrice;
    private final double currentSubscriptionPrice;
    /** Null when proposal does not change one-time price. */
    private final Double proposedOneTimePrice;
    /** Null when proposal does not change subscription price. */
    private final Double proposedSubscriptionPrice;
    private final int requestedByUserId;
    private final String requestedByEmail;
    private final String createdAt;

    public CityPriceChangeRequestDTO(int requestId, int cityId, String cityName,
                                     double currentOneTimePrice, double currentSubscriptionPrice,
                                     Double proposedOneTimePrice, Double proposedSubscriptionPrice,
                                     int requestedByUserId, String requestedByEmail, String createdAt) {
        this.requestId = requestId;
        this.cityId = cityId;
        this.cityName = cityName;
        this.currentOneTimePrice = currentOneTimePrice;
        this.currentSubscriptionPrice = currentSubscriptionPrice;
        this.proposedOneTimePrice = proposedOneTimePrice;
        this.proposedSubscriptionPrice = proposedSubscriptionPrice;
        this.requestedByUserId = requestedByUserId;
        this.requestedByEmail = requestedByEmail != null ? requestedByEmail : "";
        this.createdAt = createdAt != null ? createdAt : "";
    }

    public int getRequestId() {
        return requestId;
    }

    public int getCityId() {
        return cityId;
    }

    public String getCityName() {
        return cityName;
    }

    public double getCurrentOneTimePrice() {
        return currentOneTimePrice;
    }

    public double getCurrentSubscriptionPrice() {
        return currentSubscriptionPrice;
    }

    public Double getProposedOneTimePrice() {
        return proposedOneTimePrice;
    }

    public Double getProposedSubscriptionPrice() {
        return proposedSubscriptionPrice;
    }

    public int getRequestedByUserId() {
        return requestedByUserId;
    }

    public String getRequestedByEmail() {
        return requestedByEmail;
    }

    public String getCreatedAt() {
        return createdAt;
    }
}
