package full.dto;

import java.io.Serializable;

/** Per-city row for activity report (maps, one-time, subscriptions, renewals, views, downloads). */
public class ActivityReportRowDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private final int cityId;
    private final String cityName;
    private final int mapsCount;
    private final int oneTimePurchases;
    private final int subscriptions;
    private final int renewals;
    private final int views;
    private final int downloads;

    public ActivityReportRowDTO(int cityId, String cityName, int mapsCount, int oneTimePurchases,
                                int subscriptions, int renewals, int views, int downloads) {
        this.cityId = cityId;
        this.cityName = cityName;
        this.mapsCount = mapsCount;
        this.oneTimePurchases = oneTimePurchases;
        this.subscriptions = subscriptions;
        this.renewals = renewals;
        this.views = views;
        this.downloads = downloads;
    }

    public int getCityId() { return cityId; }
    public String getCityName() { return cityName; }
    public int getMapsCount() { return mapsCount; }
    public int getOneTimePurchases() { return oneTimePurchases; }
    public int getSubscriptions() { return subscriptions; }
    public int getRenewals() { return renewals; }
    public int getViews() { return views; }
    public int getDownloads() { return downloads; }
}
