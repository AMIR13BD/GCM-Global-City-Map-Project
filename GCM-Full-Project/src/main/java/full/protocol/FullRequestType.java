package full.protocol;

/**
 * All request types for the full GCM system.
 * Original prototype types are delegated to GCM-Prototype; rest handled here.
 */
public enum FullRequestType {
    // --- Delegated to GCM-Prototype ---
    GET_CITIES,
    GET_CITY_MAPS,
    UPDATE_CITY_PRICE,
    LOGIN,

    // --- Full project ---
    /** Customer login (username+password) returns CustomerDTO with customerId for session */
    CUSTOMER_LOGIN,
    /** Search catalog by city name, POI name, or description text (no login required) */
    SEARCH_CATALOG,
    /** Search map sites/sections by title or description (returns MapSearchHitDTO list) */
    SEARCH_MAP_SITES,
    /** Register new customer */
    REGISTER_CUSTOMER,
    /** Get purchase history for logged-in customer */
    GET_MY_PURCHASES,
    /** One-time purchase of city maps */
    PURCHASE_ONETIME,
    /** Subscribe to city maps for a period (up to 6 months) */
    PURCHASE_SUBSCRIPTION,
    /** Get approved cities for customer view / catalog */
    GET_APPROVED_CITIES,
    /** Content: create/update city version, approve (manager) */
    SAVE_CITY_VERSION,
    APPROVE_CITY_VERSION,
    /** Content: create or update POI on a map/site (restaurant, landmark, etc.) */
    SAVE_POI,
    SAVE_TOUR,
    /** Get POIs for a map; get tours for a city */
    GET_POIS_FOR_MAP,
    /** Delete POI by id */
    DELETE_POI,
    GET_TOURS_FOR_CITY,
    /** Content: add new city */
    ADD_CITY,
    /** Content: add new map to city (with optional image path) */
    ADD_MAP,
    /** Content: delete a map (site) from a city */
    DELETE_MAP,
    /** Content: change image of an existing map/site */
    UPDATE_MAP_IMAGE,
    /** Get maps for city including image path */
    GET_MAPS_WITH_IMAGE,
    /** Add employee (insert into user table for login) */
    ADD_EMPLOYEE,
    /** Manager: list internal staff accounts (user table) */
    LIST_STAFF_USERS,
    /** Manager: set another user's role */
    SET_STAFF_ROLE,
    /** List all customers (employee only) */
    GET_ALL_CUSTOMERS,
    /** Get latitude/longitude for a city (for map display) */
    GET_CITY_COORDS,
    /** Reserved / unused — use PROPOSE_CITY_PRICE_CHANGE and catalog price approvals instead. */
    UPDATE_SUBSCRIPTION_PRICE,
    /** Daily stats and activity report */
    GET_ACTIVITY_REPORT,
    /** All purchases for admin */
    GET_ALL_PURCHASES,
    /** All support tickets for admin */
    GET_SUPPORT_TICKETS,
    /** Admin respond to ticket */
    RESPOND_TO_TICKET,
    /** Customer: my support tickets (with admin response) */
    GET_MY_TICKETS,
    /** Customer support: send message, get bot response or forward */
    SEND_SUPPORT_MESSAGE,
    /** Casual chat with local FAQ assistant (does not create a ticket; same payload as support message). */
    ASSISTANT_CHAT,
    /** Subscriptions ending within 7 days – remind customer to renew */
    GET_SUBSCRIPTION_REMINDERS,
    /** Mark reminder as sent (so we don't show again) */
    MARK_REMINDER_SENT,
    /** Reserved: simulate reminder (not wired in handler) */
    GET_PENDING_REMINDERS,

    /** List pending map add/update/delete (see PendingMapChangesQueryPayload) */
    LIST_PENDING_MAP_CHANGES,
    /** Content manager approve pending map change */
    APPROVE_MAP_CHANGE,
    /** Content manager reject pending map change */
    REJECT_MAP_CHANGE,
    /** Propose edits to city name/coordinates (employees queue; managers apply live) */
    UPDATE_CITY,
    /** Pending city add/update rows (manager or content manager) */
    LIST_PENDING_CITY_CHANGES,
    APPROVE_CITY_CHANGE,
    REJECT_CITY_CHANGE,
    /** Customer: notices when purchased cities' maps update */
    GET_MY_MAP_NOTICES,
    /** Customer mark map-update notice read */
    MARK_MAP_NOTICE_READ,

    /** Customer: update own profile (contact, optional password, optional payment card replace) */
    UPDATE_MY_PROFILE,

    /** Staff: fetch city_price one-time + subscription amounts (payload: city id as Integer). */
    GET_CITY_PRICES,
    /** Content manager: queue catalog price change for manager approval. */
    PROPOSE_CITY_PRICE_CHANGE,
    /** Manager: list pending catalog price proposals. */
    LIST_PENDING_CITY_PRICE_CHANGES,
    /** Manager: apply selected proposal to {@code city_price}. */
    APPROVE_CITY_PRICE_CHANGE,
    /** Manager: reject selected proposal without changing prices. */
    REJECT_CITY_PRICE_CHANGE
}
