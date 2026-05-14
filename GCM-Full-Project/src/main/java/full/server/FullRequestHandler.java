package full.server;

import common.protocol.*;
import full.dto.*;
import full.protocol.FullRequest;
import full.protocol.FullRequestType;
import full.server.db.ActivityReportRepository;
import full.server.db.CatalogRepository;
import full.server.db.CityMapRepository;
import full.server.db.CityMapRepository.MapSiteContext;
import full.server.db.CustomerNoticeRepository;
import full.server.db.CustomerRepository;
import full.server.db.CityChangeRepository;
import full.server.db.CityPriceChangeRepository;
import full.server.db.MapChangeRepository;
import full.server.db.PoiRepository;
import full.server.db.PurchaseRepository;
import full.server.db.SupportTicketRepository;
import full.server.db.TourRepository;
import full.server.db.UserRepository;
import server.RequestHandler;

import java.util.List;

/**
 * Handles all GCM requests. Delegates GET_CITIES, GET_CITY_MAPS, UPDATE_CITY_PRICE
 * to the prototype handler after staff RBAC. Employee LOGIN returns {@link EmployeeLoginDTO} with role.
 */
public class FullRequestHandler {

    private final RequestHandler prototypeHandler = new RequestHandler();
    private final CatalogRepository catalogRepo = new CatalogRepository();
    private final CityMapRepository cityMapRepo = new CityMapRepository();
    private final CustomerRepository customerRepo = new CustomerRepository();
    private final PurchaseRepository purchaseRepo = new PurchaseRepository();
    private final UserRepository userRepo = new UserRepository();
    private final SupportTicketRepository supportRepo = new SupportTicketRepository();
    private final ActivityReportRepository activityReportRepo = new ActivityReportRepository();
    private final PoiRepository poiRepo = new PoiRepository();
    private final TourRepository tourRepo = new TourRepository();
    private final MapChangeRepository mapChangeRepo = new MapChangeRepository();
    private final CityChangeRepository cityChangeRepo = new CityChangeRepository();
    private final CityPriceChangeRepository cityPriceChangeRepo = new CityPriceChangeRepository();
    private final CustomerNoticeRepository customerNoticeRepo = new CustomerNoticeRepository();

    private static Response actorMismatch() {
        return new Response(false, null, "Staff session must match submitter.");
    }

    public Response handle(FullRequest req) {
        if (req == null || req.getType() == null) {
            return new Response(false, null, "Invalid request");
        }

        FullRequestType type = req.getType();

        if (type == FullRequestType.GET_CITIES || type == FullRequestType.GET_CITY_MAPS
                || type == FullRequestType.UPDATE_CITY_PRICE) {
            try {
                Response a = StaffAuthorization.requireActor(req);
                if (a != null) {
                    return a;
                }
                StaffRole r = userRepo.effectiveRole(req.getStaffActorUserId());
                if (!r.canUseCitiesAndMapsWorkspace()) {
                    return StaffAuthorization.forbidden();
                }
                if (type == FullRequestType.UPDATE_CITY_PRICE && !r.canApproveCatalogPriceChange()) {
                    return new Response(false, null,
                            "Only managers publish one-time prices directly. Submit a catalog price proposal for approval.");
                }
                Request protoReq = toPrototypeRequest(req);
                Response protoRes = protoReq != null ? prototypeHandler.handle(protoReq) : new Response(false, null, "Bad payload");
                if (type == FullRequestType.UPDATE_CITY_PRICE && protoRes.isSuccess()
                        && req.getPayload() instanceof UpdateCityPricePayload up) {
                    try {
                        customerNoticeRepo.notifyPurchasersOfCityChange(up.getCityId(),
                                "One-time catalog price was updated for a city you purchased. "
                                        + "Open Map updates and the catalog for current prices.");
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                }
                return protoRes;
            } catch (Exception e) {
                e.printStackTrace();
                return new Response(false, null, "Server error: " + e.getMessage());
            }
        }

        try {
            switch (type) {
                case LOGIN: {
                    LoginPayload p = (LoginPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing credentials");
                    }
                    EmployeeLoginDTO emp = userRepo.loginEmployee(p.getEmail(), p.getPassword());
                    return emp != null ? new Response(true, emp, null) : new Response(false, null, "Failed to login");
                }
                case SEARCH_CATALOG: {
                    SearchPayload p = (SearchPayload) req.getPayload();
                    List<CityCatalogDTO> list = catalogRepo.search(p != null ? p.getQuery() : null);
                    return new Response(true, list, null);
                }
                case SEARCH_MAP_SITES: {
                    SearchPayload p = (SearchPayload) req.getPayload();
                    List<MapSearchHitDTO> mapHits = cityMapRepo.searchMapSites(p != null ? p.getQuery() : null);
                    return new Response(true, mapHits, null);
                }
                case GET_APPROVED_CITIES: {
                    List<CityCatalogDTO> list = catalogRepo.getApprovedCities();
                    return new Response(true, list, null);
                }
                case CUSTOMER_LOGIN: {
                    RegisterCustomerPayload p = (RegisterCustomerPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing credentials");
                    }
                    CustomerDTO c = customerRepo.findByUsernamePassword(p.getUsername(), p.getPassword());
                    return c != null ? new Response(true, c, null) : new Response(false, null, "Invalid username or password");
                }
                case REGISTER_CUSTOMER: {
                    RegisterCustomerPayload p = (RegisterCustomerPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    CustomerDTO c = customerRepo.register(
                            p.getFullName(), p.getUsername(), p.getPassword(),
                            p.getPhone(), p.getEmail(),
                            p.getCardNumber(), p.getCardExpiryMmYy(), p.getCardCvv());
                    return new Response(true, c, null);
                }
                case UPDATE_MY_PROFILE: {
                    UpdateCustomerProfilePayload p = (UpdateCustomerProfilePayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    CustomerDTO u = customerRepo.updateCustomerProfile(
                            p.getCustomerId(),
                            p.getFullName(), p.getPhone(), p.getEmail(),
                            p.getNewPassword(),
                            p.getCardNumber(), p.getCardExpiryMmYy(), p.getCardCvv());
                    return new Response(true, u, null);
                }
                case GET_MY_PURCHASES: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing customer id");
                    }
                    int customerId = (Integer) payload;
                    List<PurchaseDTO> list = purchaseRepo.getPurchasesByCustomer(customerId);
                    return new Response(true, list, null);
                }
                case PURCHASE_ONETIME: {
                    PurchasePayload p = (PurchasePayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (purchaseRepo.hasPurchase(p.getCustomerId(), p.getCityId())) {
                        return new Response(false, null, "You have already purchased this city's maps.");
                    }
                    double[] prices = purchaseRepo.getCityPrice(p.getCityId());
                    double amount = prices[0];
                    if (amount <= 0) {
                        return new Response(false, null, "Price not set for this city");
                    }
                    boolean ok = purchaseRepo.purchaseOneTime(p.getCustomerId(), p.getCityId(), amount);
                    return new Response(ok, null, ok ? "Purchased" : "Purchase failed");
                }
                case PURCHASE_SUBSCRIPTION: {
                    PurchasePayload p = (PurchasePayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (purchaseRepo.hasPurchase(p.getCustomerId(), p.getCityId())) {
                        return new Response(false, null, "You have already purchased this city's maps.");
                    }
                    int months = p.getSubscriptionMonths();
                    if (months < 1 || months > 6) {
                        return new Response(false, null, "Subscription must be 1-6 months");
                    }
                    double[] prices = purchaseRepo.getCityPrice(p.getCityId());
                    double amount = prices[1];
                    if (amount <= 0) {
                        return new Response(false, null, "Subscription price not set for this city");
                    }
                    boolean ok = purchaseRepo.purchaseSubscription(p.getCustomerId(), p.getCityId(), amount, months);
                    return new Response(ok, null, ok ? "Subscribed" : "Subscription failed");
                }
                case ADD_CITY: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canAddCity()) {
                        return StaffAuthorization.forbidden();
                    }
                    AddCityPayload p = (AddCityPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (p.getSubmittedByUserId() <= 0) {
                        return new Response(false, null, "Employee login required (user id)");
                    }
                    if (req.getStaffActorUserId() != p.getSubmittedByUserId()) {
                        return actorMismatch();
                    }
                    if (userRepo.canApproveMapChanges(p.getSubmittedByUserId())) {
                        int cityId = cityMapRepo.addCity(p.getCityName(), p.getLatitude(), p.getLongitude());
                        return new Response(true, cityId, null);
                    }
                    cityChangeRepo.submitAdd(p);
                    return new Response(true, null, "Submitted for content manager approval");
                }
                case UPDATE_CITY: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canUseCitiesAndMapsWorkspace()) {
                        return StaffAuthorization.forbidden();
                    }
                    UpdateCityPayload p = (UpdateCityPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (p.getSubmittedByUserId() <= 0) {
                        return new Response(false, null, "Employee login required");
                    }
                    if (req.getStaffActorUserId() != p.getSubmittedByUserId()) {
                        return actorMismatch();
                    }
                    if (userRepo.canApproveMapChanges(p.getSubmittedByUserId())) {
                        cityMapRepo.updateCityDetails(p.getCityId(), p.getNewName(), p.getLatitude(), p.getLongitude());
                        customerNoticeRepo.notifyPurchasersOfCityChange(p.getCityId(),
                                "City information was updated for \"" + (p.getNewName() != null ? p.getNewName().trim() : "") + "\".");
                        return new Response(true, null, "City updated");
                    }
                    cityChangeRepo.submitUpdate(p);
                    return new Response(true, null, "Submitted for content manager approval");
                }
                case LIST_PENDING_CITY_CHANGES: {
                    PendingCityChangesQueryPayload q = (PendingCityChangesQueryPayload) req.getPayload();
                    if (q == null || q.getQueryingUserId() <= 0) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != q.getQueryingUserId()) {
                        return actorMismatch();
                    }
                    if (!userRepo.canApproveMapChanges(q.getQueryingUserId())) {
                        return new Response(false, null, "Manager or content manager role required");
                    }
                    List<CityChangeRequestDTO> pend = cityChangeRepo.listPending();
                    return new Response(true, pend, null);
                }
                case APPROVE_CITY_CHANGE: {
                    MapChangeReviewPayload p = (MapChangeReviewPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != p.getReviewerUserId()) {
                        return actorMismatch();
                    }
                    if (!userRepo.canApproveMapChanges(p.getReviewerUserId())) {
                        return new Response(false, null, "Manager or content manager role required");
                    }
                    cityChangeRepo.approveAndApply(p.getRequestId(), p.getReviewerUserId(), customerNoticeRepo);
                    return new Response(true, null, "Approved");
                }
                case REJECT_CITY_CHANGE: {
                    MapChangeReviewPayload p = (MapChangeReviewPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != p.getReviewerUserId()) {
                        return actorMismatch();
                    }
                    if (!userRepo.canApproveMapChanges(p.getReviewerUserId())) {
                        return new Response(false, null, "Manager or content manager role required");
                    }
                    cityChangeRepo.reject(p.getRequestId(), p.getReviewerUserId());
                    return new Response(true, null, "Rejected");
                }
                case ADD_MAP: {
                    AddMapPayload p = (AddMapPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (p.getSubmittedByUserId() <= 0) {
                        return new Response(false, null, "Employee login required (user id)");
                    }
                    if (req.getStaffActorUserId() != p.getSubmittedByUserId()) {
                        return actorMismatch();
                    }
                    if (userRepo.canApproveMapChanges(p.getSubmittedByUserId())) {
                        int mapId = cityMapRepo.addMap(p.getCityId(), p.getTitle(), p.getShortDescription(), p.getMapImagePath());
                        try {
                            String cityName = cityMapRepo.getCityName(p.getCityId());
                            String cityLabel = cityName != null ? "\"" + cityName + "\"" : "a city you purchased";
                            String mapTitle = p.getTitle() != null ? p.getTitle().trim() : "";
                            customerNoticeRepo.notifyPurchasersOfCityChange(p.getCityId(),
                                    "A new map/site was added to " + cityLabel + ": \"" + (mapTitle.isEmpty() ? "new site" : mapTitle) + "\".");
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                        return new Response(true, mapId, null);
                    }
                    mapChangeRepo.submitAdd(p);
                    return new Response(true, null, "Submitted for content manager approval");
                }
                case DELETE_MAP: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof SubmitMapDeletePayload)) {
                        return new Response(false, null, "Use employee submission payload");
                    }
                    SubmitMapDeletePayload dp = (SubmitMapDeletePayload) payload;
                    if (dp.getSubmittedByUserId() <= 0) {
                        return new Response(false, null, "Employee login required");
                    }
                    if (req.getStaffActorUserId() != dp.getSubmittedByUserId()) {
                        return actorMismatch();
                    }
                    if (userRepo.canApproveMapChanges(dp.getSubmittedByUserId())) {
                        MapSiteContext ctx = cityMapRepo.getMapSiteContext(dp.getMapId());
                        boolean ok = cityMapRepo.deleteMap(dp.getMapId());
                        if (ok && ctx != null) {
                            try {
                                customerNoticeRepo.notifyPurchasersOfCityChange(ctx.cityId(),
                                        "A map/site was removed from \"" + ctx.cityName() + "\": \"" + ctx.mapTitle() + "\".");
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                        }
                        return new Response(ok, null, ok ? "Map deleted" : "Delete failed");
                    }
                    mapChangeRepo.submitDelete(dp);
                    return new Response(true, null, "Submitted for content manager approval");
                }
                case UPDATE_MAP_IMAGE: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof MapWithImageDTO)) {
                        return new Response(false, null, "Missing map data");
                    }
                    MapWithImageDTO m = (MapWithImageDTO) payload;
                    int uid = m.getSubmittedByUserId();
                    if (uid <= 0) {
                        return new Response(false, null, "Employee login required");
                    }
                    if (req.getStaffActorUserId() != uid) {
                        return actorMismatch();
                    }
                    if (userRepo.canApproveMapChanges(uid)) {
                        MapSiteContext ctx = cityMapRepo.getMapSiteContext(m.getMapId());
                        boolean ok = cityMapRepo.updateMapImage(m.getMapId(), m.getImagePath());
                        if (ok && ctx != null) {
                            try {
                                customerNoticeRepo.notifyPurchasersOfCityChange(ctx.cityId(),
                                        "Map image was updated for \"" + ctx.mapTitle() + "\" in \"" + ctx.cityName() + "\".");
                            } catch (Exception ex) {
                                ex.printStackTrace();
                            }
                        }
                        return new Response(ok, null, ok ? "Image updated" : "Update failed");
                    }
                    mapChangeRepo.submitUpdateImage(m.getMapId(), m.getImagePath(), uid);
                    return new Response(true, null, "Submitted for content manager approval");
                }
                case GET_MAPS_WITH_IMAGE: {
                    if (req.getStaffActorUserId() > 0) {
                        Response a = StaffAuthorization.requireActor(req);
                        if (a != null) {
                            return a;
                        }
                        if (!userRepo.effectiveRole(req.getStaffActorUserId()).canUseCitiesAndMapsWorkspace()) {
                            return StaffAuthorization.forbidden();
                        }
                    }
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing city id");
                    }
                    List<MapWithImageDTO> list = cityMapRepo.getMapsWithImage((Integer) payload);
                    return new Response(true, list, null);
                }
                case GET_POIS_FOR_MAP: {
                    if (req.getStaffActorUserId() > 0) {
                        Response a = StaffAuthorization.requireActor(req);
                        if (a != null) {
                            return a;
                        }
                        if (!userRepo.effectiveRole(req.getStaffActorUserId()).canEditPlacesAndTourCopy()) {
                            return StaffAuthorization.forbidden();
                        }
                    }
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing map id");
                    }
                    List<PoiDTO> pois = poiRepo.listByMapId((Integer) payload);
                    return new Response(true, pois, null);
                }
                case SAVE_POI: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canEditPlacesAndTourCopy()) {
                        return StaffAuthorization.forbidden();
                    }
                    SavePoiPayload p = (SavePoiPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    int poiId = poiRepo.save(p);
                    return new Response(true, poiId, null);
                }
                case DELETE_POI: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canEditPlacesAndTourCopy()) {
                        return StaffAuthorization.forbidden();
                    }
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing poi id");
                    }
                    boolean ok = poiRepo.delete((Integer) payload);
                    return new Response(ok, null, ok ? null : "Delete failed");
                }
                case GET_TOURS_FOR_CITY: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing city id");
                    }
                    RecommendedTourDTO tour = tourRepo.getRecommendedTourForCity((Integer) payload);
                    return new Response(true, tour, null);
                }
                case SAVE_TOUR: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canEditPlacesAndTourCopy()) {
                        return StaffAuthorization.forbidden();
                    }
                    SaveTourPayload p = (SaveTourPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    tourRepo.upsertRecommendedTourSummary(p);
                    try {
                        String cn = cityMapRepo.getCityName(p.getCityId());
                        customerNoticeRepo.notifyPurchasersOfCityChange(p.getCityId(),
                                "The recommended tour was updated" + (cn != null ? " for \"" + cn + "\"." : "."));
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                    return new Response(true, null, null);
                }
                case ADD_EMPLOYEE: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canAddEmployeeAccount()) {
                        return StaffAuthorization.forbidden();
                    }
                    LoginPayload p = (LoginPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing email and password");
                    }
                    boolean ok = userRepo.addUser(p.getEmail(), p.getPassword());
                    return new Response(ok, null, ok ? "Employee added" : "Failed");
                }
                case LIST_STAFF_USERS: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canManageTeamRoles()) {
                        return StaffAuthorization.forbidden();
                    }
                    List<StaffUserDTO> rows = userRepo.listStaffUsers();
                    return new Response(true, rows, null);
                }
                case SET_STAFF_ROLE: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canManageTeamRoles()) {
                        return StaffAuthorization.forbidden();
                    }
                    SetStaffRolePayload p = (SetStaffRolePayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    StaffRole nr = StaffRole.parseDb(p.getNewRole());
                    userRepo.setUserRole(p.getTargetUserId(), nr);
                    return new Response(true, null, "Role updated");
                }
                case GET_ALL_CUSTOMERS: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canViewCustomersList()) {
                        return StaffAuthorization.forbidden();
                    }
                    List<CustomerDTO> list = customerRepo.findAll();
                    return new Response(true, list, null);
                }
                case GET_CITY_COORDS: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing city id");
                    }
                    double[] coords = catalogRepo.getCityCoordinates((Integer) payload);
                    return new Response(coords != null, coords, null);
                }
                case GET_ALL_PURCHASES: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canViewPurchasesAndActivityReports()) {
                        return StaffAuthorization.forbidden();
                    }
                    List<PurchaseWithCustomerDTO> list = purchaseRepo.getAllPurchases();
                    return new Response(true, list, null);
                }
                case GET_ACTIVITY_REPORT: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canViewPurchasesAndActivityReports()) {
                        return StaffAuthorization.forbidden();
                    }
                    Integer cityId = req.getPayload() instanceof Integer ? (Integer) req.getPayload() : null;
                    List<ActivityReportRowDTO> list = activityReportRepo.getReport(cityId);
                    return new Response(true, list, null);
                }
                case GET_SUPPORT_TICKETS: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canUseSupportInbox()) {
                        return StaffAuthorization.forbidden();
                    }
                    List<SupportTicketDTO> list = supportRepo.getAllTickets();
                    return new Response(true, list, null);
                }
                case RESPOND_TO_TICKET: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canRespondToSupportTickets()) {
                        return new Response(false, null, "Only AGENT role can respond to support tickets.");
                    }
                    RespondToTicketPayload p = (RespondToTicketPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    boolean ok = supportRepo.setAdminResponse(p.getTicketId(), p.getResponseText());
                    return new Response(ok, null, ok ? "Response saved" : "Failed");
                }
                case GET_MY_TICKETS: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing customer id");
                    }
                    List<SupportTicketDTO> list = supportRepo.getTicketsByCustomer((Integer) payload);
                    return new Response(true, list, null);
                }
                case SEND_SUPPORT_MESSAGE: {
                    SupportMessagePayload p = (SupportMessagePayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    SupportResponseDTO dto = supportRepo.submit(p.getCustomerId(), p.getMessage());
                    return new Response(true, dto, null);
                }
                case ASSISTANT_CHAT: {
                    SupportMessagePayload p = (SupportMessagePayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    String reply = AssistantBot.casualChatReply(p.getMessage());
                    return new Response(true, reply, null);
                }
                case GET_SUBSCRIPTION_REMINDERS: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing customer id");
                    }
                    List<SubscriptionReminderDTO> list = purchaseRepo.getSubscriptionReminders((Integer) payload);
                    return new Response(true, list, null);
                }
                case MARK_REMINDER_SENT: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing purchase id");
                    }
                    purchaseRepo.markReminderSent((Integer) payload);
                    return new Response(true, null, null);
                }
                case LIST_PENDING_MAP_CHANGES: {
                    PendingMapChangesQueryPayload q = (PendingMapChangesQueryPayload) req.getPayload();
                    if (q == null || q.getQueryingUserId() <= 0) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != q.getQueryingUserId()) {
                        return actorMismatch();
                    }
                    if (q.getCityId() == null && !userRepo.canApproveMapChanges(q.getQueryingUserId())) {
                        return new Response(false, null, "Manager or content manager role required");
                    }
                    List<MapChangeRequestDTO> pend = mapChangeRepo.listPending(q.getCityId());
                    return new Response(true, pend, null);
                }
                case APPROVE_MAP_CHANGE: {
                    MapChangeReviewPayload p = (MapChangeReviewPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != p.getReviewerUserId()) {
                        return actorMismatch();
                    }
                    if (!userRepo.canApproveMapChanges(p.getReviewerUserId())) {
                        return new Response(false, null, "Manager or content manager role required");
                    }
                    mapChangeRepo.approveAndApply(p.getRequestId(), p.getReviewerUserId(), customerNoticeRepo);
                    return new Response(true, null, "Approved");
                }
                case REJECT_MAP_CHANGE: {
                    MapChangeReviewPayload p = (MapChangeReviewPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != p.getReviewerUserId()) {
                        return actorMismatch();
                    }
                    if (!userRepo.canApproveMapChanges(p.getReviewerUserId())) {
                        return new Response(false, null, "Manager or content manager role required");
                    }
                    mapChangeRepo.reject(p.getRequestId(), p.getReviewerUserId());
                    return new Response(true, null, "Rejected");
                }
                case GET_MY_MAP_NOTICES: {
                    Object payload = req.getPayload();
                    if (!(payload instanceof Integer)) {
                        return new Response(false, null, "Missing customer id");
                    }
                    List<CustomerMapNoticeDTO> notes = customerNoticeRepo.listForCustomer((Integer) payload);
                    return new Response(true, notes, null);
                }
                case MARK_MAP_NOTICE_READ: {
                    NoticeReadPayload p = (NoticeReadPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    boolean ok = customerNoticeRepo.markRead(p.getNoticeId(), p.getCustomerId());
                    return new Response(ok, null, ok ? null : "Notice not updated");
                }
                case GET_CITY_PRICES: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    StaffRole rp = userRepo.effectiveRole(req.getStaffActorUserId());
                    if (!rp.canUseCitiesAndMapsWorkspace()) {
                        return StaffAuthorization.forbidden();
                    }
                    Object pay = req.getPayload();
                    if (!(pay instanceof Integer)) {
                        return new Response(false, null, "Missing city id");
                    }
                    int cid = (Integer) pay;
                    double[] prices = purchaseRepo.getCityPrice(cid);
                    return new Response(true, prices, null);
                }
                case PROPOSE_CITY_PRICE_CHANGE: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    ProposeCityPricePayload p = (ProposeCityPricePayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != p.getSubmittedByUserId()) {
                        return actorMismatch();
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canProposeCatalogPriceChange()) {
                        return StaffAuthorization.forbidden();
                    }
                    cityPriceChangeRepo.submit(p);
                    return new Response(true, null, "Proposal submitted");
                }
                case LIST_PENDING_CITY_PRICE_CHANGES: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    if (!userRepo.effectiveRole(req.getStaffActorUserId()).canApproveCatalogPriceChange()) {
                        return StaffAuthorization.forbidden();
                    }
                    List<CityPriceChangeRequestDTO> pend = cityPriceChangeRepo.listPending();
                    return new Response(true, pend, null);
                }
                case APPROVE_CITY_PRICE_CHANGE: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    CityPriceChangeReviewPayload p = (CityPriceChangeReviewPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != p.getReviewerUserId()) {
                        return actorMismatch();
                    }
                    if (!userRepo.effectiveRole(p.getReviewerUserId()).canApproveCatalogPriceChange()) {
                        return StaffAuthorization.forbidden();
                    }
                    int priceCityId = cityPriceChangeRepo.approveAndApply(p.getRequestId(), p.getReviewerUserId());
                    try {
                        String cn = cityMapRepo.getCityName(priceCityId);
                        customerNoticeRepo.notifyPurchasersOfCityChange(priceCityId,
                                "Catalog prices were updated (one-time and/or subscription)"
                                        + (cn != null ? " for \"" + cn + "\"." : " for a city you purchased."));
                    } catch (Exception ex) {
                        ex.printStackTrace();
                    }
                    return new Response(true, null, "Prices updated");
                }
                case REJECT_CITY_PRICE_CHANGE: {
                    Response a = StaffAuthorization.requireActor(req);
                    if (a != null) {
                        return a;
                    }
                    CityPriceChangeReviewPayload p = (CityPriceChangeReviewPayload) req.getPayload();
                    if (p == null) {
                        return new Response(false, null, "Missing payload");
                    }
                    if (req.getStaffActorUserId() != p.getReviewerUserId()) {
                        return actorMismatch();
                    }
                    if (!userRepo.effectiveRole(p.getReviewerUserId()).canApproveCatalogPriceChange()) {
                        return StaffAuthorization.forbidden();
                    }
                    cityPriceChangeRepo.reject(p.getRequestId(), p.getReviewerUserId());
                    return new Response(true, null, "Rejected");
                }
                default:
                    return new Response(false, null, "Not implemented: " + type);
            }
        } catch (IllegalArgumentException e) {
            return new Response(false, null, e.getMessage());
        } catch (Exception e) {
            e.printStackTrace();
            return new Response(false, null, "Server error: " + e.getMessage());
        }
    }

    private Request toPrototypeRequest(FullRequest req) {
        return new Request(RequestType.valueOf(req.getType().name()), req.getPayload());
    }
}
