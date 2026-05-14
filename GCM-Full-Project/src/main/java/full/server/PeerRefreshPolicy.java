package full.server;

import full.protocol.FullRequestType;

/**
 * After a successful RPC, decide whether other connected clients should reload live data.
 * Read-only calls are excluded so we do not spam broadcasts on every browse/search.
 */
final class PeerRefreshPolicy {

    private PeerRefreshPolicy() {}

    static boolean triggersPeerRefresh(FullRequestType type) {
        if (type == null) {
            return false;
        }
        return switch (type) {
            case GET_CITIES, GET_CITY_MAPS, SEARCH_CATALOG, SEARCH_MAP_SITES, GET_APPROVED_CITIES,
                    LOGIN, CUSTOMER_LOGIN, GET_MY_PURCHASES, GET_POIS_FOR_MAP, GET_TOURS_FOR_CITY,
                    GET_MAPS_WITH_IMAGE, LIST_STAFF_USERS, GET_ALL_CUSTOMERS, GET_CITY_COORDS,
                    GET_ACTIVITY_REPORT, GET_ALL_PURCHASES, GET_SUPPORT_TICKETS, GET_MY_TICKETS,
                    ASSISTANT_CHAT, GET_SUBSCRIPTION_REMINDERS, GET_PENDING_REMINDERS,
                    LIST_PENDING_MAP_CHANGES, LIST_PENDING_CITY_CHANGES, LIST_PENDING_CITY_PRICE_CHANGES,
                    GET_MY_MAP_NOTICES, GET_CITY_PRICES ->
                    false;
            default -> true;
        };
    }
}
