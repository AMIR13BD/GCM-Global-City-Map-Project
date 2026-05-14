package full.client;

import common.dto.CityDTO;
import common.protocol.LoginPayload;
import common.protocol.Response;
import common.protocol.UpdateCityPricePayload;
import full.dto.*;
import full.protocol.FullRequest;
import full.protocol.FullRequestType;
import full.server.StaffRole;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.Timeline;
import javafx.animation.TranslateTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.VPos;
import javafx.scene.Scene;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.event.ActionEvent;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.*;
import javafx.scene.web.WebView;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.util.Duration;

import java.awt.Desktop;
import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * GCM Full Project GUI – site-like flow: Catalog (public), Register, Customer Login, Employee Login,
 * Customer area (My purchases, Buy, Profile, Contact), Employee area (cities, maps, prices, reports).
 */
public class GcmApp extends Application {

    /** Fallback poll if the push channel is unavailable (see {@link #startPushListener()}). */
    private static final double SYNC_SECONDS = 6.0;

    private FullClient client;
    /** Server hostname or IP configured at startup / last saved (for status line). */
    private String connectionHost = "localhost";
    private int connectionPort = SERVER_DEFAULT_PORT;

    /** Background refresh for two-PC setups (stop with {@link #stopSyncTicker}). */
    private Timeline syncTimeline;

    /** Server push port = {@code connectionPort + 1}; reloads UI when any client mutates data. */
    private PushSyncClient pushSubscriber;
    private Thread pushSubscriberThread;

    /** Support inbox table(s)—may be duplicated for agent layout; polled together. Cleared each employee login. */
    private final List<TableView<SupportTicketDTO>> employeeSupportTicketTables = new ArrayList<>();
    /** Customer views: reload lists quietly. Cleared each customer login. */
    private final List<Runnable> customerPollTasks = new ArrayList<>();

    private static final String MAP_IMAGES_DIR = "map-images";

    private Stage mainStage;
    private BorderPane mainRoot;
    private CustomerDTO currentCustomer;
    /** Header text in customer area; refreshed after profile edits. */
    private Label customerHomeHeaderLabel;
    /** My profile content; rebuilt when customer data changes. */
    private VBox customerProfilePanel;
    /** Filled when customer "Map updates" panel is built (for sidebar refresh). */
    private TableView<CustomerMapNoticeDTO> customerMapNoticesTable;
    /** Set after Employee login; determines content-manager approvals tab. */
    private EmployeeLoginDTO currentEmployee;
    private Runnable onBackToLanding;

    // Catalog (public)
    private final TableView<CityCatalogDTO> catalogTable = new TableView<>();
    private final TextField catalogSearchField = new TextField();
    private final ListView<MapWithImageDTO> catalogMapsList = new ListView<>();
    /** Curated POIs under the catalog site list (page scroll handles overflow) */
    private final VBox catalogPlacesCards = new VBox(10);
    private final Label catalogTourIntroLabel = new Label();
    private final VBox catalogTourStopsVBox = new VBox(12);
    private List<CityCatalogDTO> catalogCities = new java.util.ArrayList<>();
    /** After catalog search: open this map row once the city row loads its sites list. */
    private Integer pendingCatalogMapId = null;
    /** Avoids re-running map/tour/HTTP when sync refresh re-selects the same catalog city. */
    private int lastCatalogPreviewCityId = -1;
    private Image defaultMapPlaceholder;

    // Employee area (reuse from original)
    private final TableView<CityDTO> cityTable = new TableView<>();
    private final ListView<MapWithImageDTO> mapsList = new ListView<>();
    private final TextField searchField = new TextField();
    private final TextField priceField = new TextField();
    private final Button updatePriceBtn = new Button("Update one-time price");
    /** Content-manager “propose catalog prices”; null until Cities & Maps is built */
    private Button proposeCatalogPriceBtn;
    private java.util.List<CityDTO> allCities = new java.util.ArrayList<>();
    /** Same idea as {@link #lastCatalogPreviewCityId} for employee city row + push refresh. */
    private int lastEmployeePreviewCityId = -1;
    /** Skip duplicate work when purchase poll re-selects the same purchase row (not city id — two buys can share a city). */
    private int lastMyPurchaseRowId = -1;

    @Override
    public void start(Stage stage) {
        mainStage = stage;
        mainStage.setTitle("GCM - Global City Map");
        showConnectionScene();
        mainStage.show();
    }

    /** Default TCP port — same value as FullServer.DEFAULT_PORT */
    private static final int SERVER_DEFAULT_PORT = 55556;

    /** First screen — enter LAN IP / hostname of PC running {@code FullServer}. */
    private void showConnectionScene() {
        String[] defs = ServerPrefs.loadDefaults();

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(24));

        TextField hostField = new TextField(defs[0]);
        hostField.setPromptText("e.g. 192.168.1.10 or server hostname");

        TextField portField = new TextField(defs.length > 1 ? defs[1] : String.valueOf(SERVER_DEFAULT_PORT));
        portField.setPromptText(String.valueOf(SERVER_DEFAULT_PORT));

        CheckBox remember = new CheckBox("Save connection (next launch)");
        remember.setSelected(true);

        Label hint = new Label(
                "Run the Full server + MySQL on one PC (RPC port " + SERVER_DEFAULT_PORT
                        + ", instant-sync push " + (SERVER_DEFAULT_PORT + 1) + "). "
                        + "Allow both TCP ports in Windows Firewall for LAN. "
                        + "Clients on other PCs use that machine’s LAN address here.");
        hint.setWrapText(true);
        hint.setPrefWidth(400);
        hint.getStyleClass().add("employee-tour-hint");

        Button connectBtn = new Button("Connect");
        connectBtn.getStyleClass().add("primary");
        Label connStatus = new Label();

        int row = 0;
        grid.add(hint, 0, row++, 2, 1);
        grid.add(new Label("Server host:"), 0, row);
        grid.add(hostField, 1, row++);
        grid.add(new Label("Port:"), 0, row);
        grid.add(portField, 1, row++);
        grid.add(remember, 0, row++, 2, 1);
        grid.add(connectBtn, 0, row);
        grid.add(connStatus, 1, row);

        BorderPane root = new BorderPane(grid);
        root.setPadding(new Insets(12));
        Scene scene = new Scene(root, 480, 320);
        try {
            scene.getStylesheets().add(getClass().getResource("/gcm-style.css").toExternalForm());
        } catch (Exception ignored) {
        }

        Runnable attempt = () -> {
            String host = hostField.getText().trim().isEmpty() ? "localhost" : hostField.getText().trim();
            int port;
            try {
                port = Integer.parseInt(portField.getText().trim());
                if (port < 1 || port > 65535) throw new NumberFormatException();
            } catch (NumberFormatException ex) {
                connStatus.setText("Port must be 1–65535.");
                return;
            }

            connStatus.setText("Connecting…");
            connectBtn.setDisable(true);

            final String hostFinal = host;
            final int portFinal = port;
            boolean saveFlag = remember.isSelected();

            new Thread(() -> {
                Exception fail = null;
                try {
                    FullClient probe = new FullClient(hostFinal, portFinal);
                    FullRequest req = new FullRequest(FullRequestType.GET_APPROVED_CITIES, null);
                    Response res = probe.send(req);
                    if (!res.isSuccess()) {
                        throw new IOException(res.getMessage() != null ? res.getMessage() : "Server rejected request.");
                    }

                    Platform.runLater(() -> {
                        try {
                            if (saveFlag) {
                                ServerPrefs.save(hostFinal, Integer.toString(portFinal));
                            }
                        } catch (IOException ie) {
                            // non-fatal
                        }
                        client = probe;
                        connectionHost = hostFinal;
                        connectionPort = portFinal;
                        openMainApplicationScene();
                        kickSyncTicker();
                        startPushListener();
                    });
                } catch (Exception e) {
                    fail = e;
                }
                if (fail != null) {
                    Exception err = fail;
                    Platform.runLater(() -> {
                        connectBtn.setDisable(false);
                        connStatus.setText("Failed: " + err.getMessage());
                    });
                }
            }).start();
        };

        connectBtn.setOnAction(e -> attempt.run());

        hostField.setOnAction(e -> attempt.run());
        portField.setOnAction(e -> attempt.run());

        mainStage.setScene(scene);
    }

    private void openMainApplicationScene() {
        mainRoot = new BorderPane();

        onBackToLanding = () -> {
            currentCustomer = null;
            currentEmployee = null;
            customerMapNoticesTable = null;
            customerHomeHeaderLabel = null;
            customerProfilePanel = null;
            employeeSupportTicketTables.clear();
            customerPollTasks.clear();
            showLanding();
        };

        Scene scene = new Scene(mainRoot, 1000, 750);
        try {
            scene.getStylesheets().add(getClass().getResource("/gcm-style.css").toExternalForm());
        } catch (Exception ignored) {
        }
        mainStage.setScene(scene);
        showLanding();
    }

    @Override
    public void stop() throws Exception {
        stopPushListener();
        stopSyncTicker();
        super.stop();
    }

    private void startPushListener() {
        stopPushListener();
        pushSubscriber = new PushSyncClient(connectionHost, connectionPort,
                () -> Platform.runLater(this::applyRemoteDataPush));
        pushSubscriberThread = new Thread(pushSubscriber, "gcm-push-sub");
        pushSubscriberThread.setDaemon(true);
        pushSubscriberThread.start();
    }

    private void stopPushListener() {
        if (pushSubscriber != null) {
            pushSubscriber.requestStop();
            pushSubscriber = null;
        }
        pushSubscriberThread = null;
    }

    /** Server broadcast after another session changed shared data — refresh visible lists without manual Refresh. */
    private void applyRemoteDataPush() {
        try {
            if (client == null || mainStage == null || !mainStage.isShowing()) {
                return;
            }
            lastCatalogPreviewCityId = -1;
            syncTickSafely();
            if (currentEmployee != null && !currentEmployee.roleEnum().isAgentOnly()) {
                lastEmployeePreviewCityId = -1;
                loadCitiesPreservingSelection();
            }
        } catch (Exception ignored) {
        }
    }

    private void kickSyncTicker() {
        stopSyncTicker();
        syncTimeline = new Timeline(new KeyFrame(Duration.seconds(SYNC_SECONDS), ae -> syncTickSafely()));
        syncTimeline.setCycleCount(Timeline.INDEFINITE);
        syncTimeline.play();
    }

    private void stopSyncTicker() {
        if (syncTimeline != null) {
            syncTimeline.stop();
            syncTimeline = null;
        }
    }

    private void syncTickSafely() {
        try {
            if (client == null) {
                return;
            }
            if (mainStage == null || !mainStage.isShowing()) {
                return;
            }
            if (currentCustomer == null && currentEmployee == null) {
                loadCatalogQuietly();
                return;
            }
            if (currentEmployee != null && !employeeSupportTicketTables.isEmpty()) {
                for (TableView<SupportTicketDTO> tbl : employeeSupportTicketTables) {
                    if (tbl != null) {
                        loadSupportTickets(tbl, true);
                    }
                }
                return;
            }
            if (currentCustomer != null && !customerPollTasks.isEmpty()) {
                for (Runnable r : customerPollTasks) {
                    if (r != null) r.run();
                }
            }
        } catch (Exception ignored) {
        }
    }

    /** Employee cities & maps: reload after remote edit while keeping table selection when possible. */
    private void loadCitiesPreservingSelection() {
        if (currentEmployee == null) {
            return;
        }
        int keepCityId = -1;
        int keepMapId = -1;
        CityDTO sel = cityTable.getSelectionModel().getSelectedItem();
        if (sel != null) {
            keepCityId = sel.getCityId();
        }
        MapWithImageDTO mapSel = mapsList.getSelectionModel().getSelectedItem();
        if (mapSel != null) {
            keepMapId = mapSel.getMapId();
        }
        final int cityId = keepCityId;
        final int mapId = keepMapId;
        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.GET_CITIES, null);
                Response res = client.send(req);
                if (!res.isSuccess()) {
                    return;
                }
                @SuppressWarnings("unchecked")
                List<CityDTO> cities = (List<CityDTO>) res.getData();
                Platform.runLater(() -> {
                    allCities = cities != null ? cities : new java.util.ArrayList<>();
                    applySearchFilter();
                    if (cityId > 0) {
                        cityTable.getItems().stream()
                                .filter(c -> c.getCityId() == cityId)
                                .findFirst()
                                .ifPresent(c -> cityTable.getSelectionModel().select(c));
                        if (mapId > 0) {
                            loadMapsForCityInto(cityId, mapsList, false, mapId);
                        } else {
                            loadMapsForCity(cityId);
                        }
                    }
                });
            } catch (Exception e) {
                /* ignore */
            }
        }).start();
    }

    /** Attach logged-in employee id so the server can enforce roles (use 0 if not logged in as staff). */
    private FullRequest staffReq(FullRequestType type, Object payload) {
        int id = currentEmployee != null ? currentEmployee.getUserId() : 0;
        return new FullRequest(type, payload, id);
    }

    /** Prefer staff session id when already in employee area; catalog/customer callers use anonymous. */
    private FullRequest mapsForCityReq(int cityId) {
        if (currentEmployee != null && currentEmployee.getUserId() > 0) {
            return staffReq(FullRequestType.GET_MAPS_WITH_IMAGE, cityId);
        }
        return new FullRequest(FullRequestType.GET_MAPS_WITH_IMAGE, cityId);
    }

    // ---- Landing: Catalog + Register / Customer Login / Employee Login ----

    private void showLanding() {
        HBox nav = new HBox(12);
        nav.setPadding(new Insets(12, 16, 12, 16));
        nav.setAlignment(Pos.CENTER_LEFT);
        nav.getStyleClass().add("nav-bar");
        Button catalogBtn = new Button("Catalog");
        Button registerBtn = new Button("Register");
        Button customerLoginBtn = new Button("Customer Login");
        Button employeeLoginBtn = new Button("Employee Login");
        catalogBtn.setOnAction(e -> showCatalogContent());
        registerBtn.setOnAction(e -> showRegisterForm());
        customerLoginBtn.setOnAction(e -> showCustomerLoginDialog());
        employeeLoginBtn.setOnAction(e -> showEmployeeLoginDialog());
        Region navGrow = new Region();
        HBox.setHgrow(navGrow, Priority.ALWAYS);
        Label navServerLbl = new Label("Server " + connectionHost + ":" + connectionPort);
        navServerLbl.setStyle("-fx-text-fill: #555;");
        nav.getChildren().addAll(new Label("GCM"), catalogBtn, registerBtn, customerLoginBtn, employeeLoginBtn,
                navGrow, navServerLbl);

        mainRoot.setTop(nav);
        showCatalogContent();
    }

    private void showCatalogContent() {
        buildCatalogTableColumns();
        catalogSearchField.setPromptText("City, site/section name, or description...");
        catalogSearchField.setPrefWidth(320);
        Button searchBtn = new Button("Search");
        searchBtn.setOnAction(e -> loadCatalog());
        catalogSearchField.setOnAction(e -> loadCatalog());

        ImageView cityImageView = new ImageView();
        cityImageView.setPreserveRatio(true);
        cityImageView.setFitHeight(360);
        cityImageView.setFitWidth(520);
        final WebView catalogOsmWebView = new WebView();
        catalogOsmWebView.setPrefSize(520, 360);
        catalogOsmWebView.setMaxSize(520, 360);
        catalogOsmWebView.setVisible(false);
        catalogOsmWebView.setManaged(false);
        StackPane catalogMapStack = new StackPane();
        catalogMapStack.setMinSize(520, 360);
        catalogMapStack.getChildren().addAll(catalogOsmWebView, cityImageView);
        // Caption under the map viewer – keep empty because the placeholder image already includes text
        Label imageCaption = new Label("");

        // Default placeholder graphic (empty state for map viewer) – use the image you sent
        try {
            String placeholderPath = "C:\\Users\\ameer\\.cursor\\projects\\c-Users-ameer-OneDrive-Desktop-projectto5na\\assets\\c__Users_ameer_AppData_Roaming_Cursor_User_workspaceStorage_48f8a98da40e1fdf2331bbc65fd6ec7a_images_43fbd4ef-bfbd-4960-a75a-3c97e4b938a5-0c2d647a-7c43-4a87-b4fb-7f12dec10289.png";
            defaultMapPlaceholder = new Image(new java.io.File(placeholderPath).toURI().toString());
            cityImageView.setImage(defaultMapPlaceholder);
        } catch (Exception ignored) { defaultMapPlaceholder = null; }

        catalogTable.getSelectionModel().selectedItemProperty().addListener((o, prev, selected) -> {
            if (selected == null) {
                lastCatalogPreviewCityId = -1;
                catalogOsmWebView.setVisible(false);
                catalogOsmWebView.setManaged(false);
                catalogOsmWebView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
                cityImageView.setMouseTransparent(false);
                // State 1 (default): show instructional placeholder
                if (defaultMapPlaceholder != null) {
                    cityImageView.setImage(defaultMapPlaceholder);
                } else {
                    cityImageView.setImage(null);
                }
                imageCaption.setText("");
                catalogMapsList.getItems().clear();
                resetCatalogPlacesToHint();
                resetCatalogTourPanel();
                return;
            }
            if (pendingCatalogMapId == null && selected.getCityId() == lastCatalogPreviewCityId) {
                return;
            }
            lastCatalogPreviewCityId = selected.getCityId();
            // State 2 (city selected): OpenStreetMap when lat/lon exist; else first static map image from server
            applyOsmOrStaticCityPreview(selected, catalogOsmWebView, cityImageView, imageCaption, 520, 360);
            Integer mapToFocus = pendingCatalogMapId;
            pendingCatalogMapId = null;
            loadMapsForCityInto(selected.getCityId(), catalogMapsList, true, mapToFocus);
            loadCatalogRecommendedTour(selected.getCityId());
        });

        // When user clicks a specific site, show its image on the left
        catalogMapsList.setCellFactory(lv -> new ListCell<>() {
            private final Label titleLbl = new Label();
            private final Label subLbl = new Label();
            private final VBox textCol = new VBox(4, titleLbl, subLbl);

            {
                titleLbl.getStyleClass().add("catalog-site-title");
                subLbl.getStyleClass().add("catalog-site-subtitle");
                subLbl.setWrapText(true);
                textCol.setMaxWidth(Double.MAX_VALUE);
                setPadding(new Insets(10, 14, 10, 14));
            }

            @Override
            protected void updateItem(MapWithImageDTO m, boolean empty) {
                super.updateItem(m, empty);
                if (empty || m == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    titleLbl.setText(m.getTitle());
                    String sd = m.getShortDescription();
                    boolean hasDesc = sd != null && !sd.trim().isEmpty();
                    subLbl.setText(hasDesc ? sd : "");
                    subLbl.setVisible(hasDesc);
                    subLbl.setManaged(hasDesc);
                    setGraphic(textCol);
                }
            }
        });
        catalogMapsList.setFixedCellSize(76);
        catalogMapsList.getSelectionModel().selectedItemProperty().addListener((o, a, m) -> {
            CityCatalogDTO cityRow = catalogTable.getSelectionModel().getSelectedItem();
            if (m == null) {
                resetCatalogPlacesToHint();
                if (cityRow != null) {
                    applyOsmOrStaticCityPreview(cityRow, catalogOsmWebView, cityImageView, imageCaption, 520, 360);
                }
                return;
            }
            imageCaption.setText(m.getTitle());
            if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                try {
                    catalogOsmWebView.setVisible(false);
                    catalogOsmWebView.setManaged(false);
                    Image img = new Image(Paths.get(m.getImagePath()).toUri().toString(), 520, 360, true, true);
                    cityImageView.setImage(img);
                    cityImageView.setMouseTransparent(false);
                } catch (Exception ignored) { }
            } else {
                if (cityRow != null
                        && cityRow.getLatitude() != null && cityRow.getLongitude() != null) {
                    showOsmRasterPreview(catalogOsmWebView, cityImageView,
                            cityRow.getLatitude(), cityRow.getLongitude(), 520, 360);
                } else {
                    cityImageView.setImage(null);
                    cityImageView.setMouseTransparent(true);
                }
            }
            loadCatalogPlacesForSite(m.getMapId());
        });

        // Top banner image (panorama style from user) – stretch across full width
        ImageView banner = new ImageView();
        banner.setPreserveRatio(false);
        banner.setFitHeight(120);
        banner.fitWidthProperty().bind(mainRoot.widthProperty());
        try {
            // Use the image the user provided. If you prefer, copy it into src/main/resources
            // and replace the URL with getResource("/gcm-banner.png").toExternalForm().
            String bannerUrl = new java.io.File(
                    "C:\\Users\\ameer\\.cursor\\projects\\c-Users-ameer-OneDrive-Desktop-projectto5na\\assets\\c__Users_ameer_AppData_Roaming_Cursor_User_workspaceStorage_48f8a98da40e1fdf2331bbc65fd6ec7a_images_unnamed-1fc16f30-ec27-4a25-865f-317000bb8201.png"
            ).toURI().toString();
            banner.setImage(new Image(bannerUrl));
        } catch (Exception ignored) { }

        Label catalogTourHeading = new Label("Recommended tour");
        catalogTourHeading.getStyleClass().add("places-section-heading");
        catalogTourIntroLabel.setWrapText(true);
        catalogTourIntroLabel.setMaxWidth(520);
        catalogTourIntroLabel.getStyleClass().add("catalog-tour-intro");
        Separator catalogTourSep = new Separator();
        catalogTourSep.getStyleClass().add("catalog-loose-sep");
        catalogTourStopsVBox.setMaxWidth(520);

        Hyperlink openOsmInBrowserLink = new Hyperlink("Open interactive map in browser");
        openOsmInBrowserLink.setWrapText(true);
        openOsmInBrowserLink.setMaxWidth(520);
        openOsmInBrowserLink.visibleProperty().bind(Bindings.createBooleanBinding(() -> {
            CityCatalogDTO sel = catalogTable.getSelectionModel().getSelectedItem();
            return sel != null && sel.getLatitude() != null && sel.getLongitude() != null;
        }, catalogTable.getSelectionModel().selectedItemProperty()));
        openOsmInBrowserLink.managedProperty().bind(openOsmInBrowserLink.visibleProperty());
        openOsmInBrowserLink.setOnAction(ev -> {
            CityCatalogDTO sel = catalogTable.getSelectionModel().getSelectedItem();
            if (sel == null || sel.getLatitude() == null || sel.getLongitude() == null) {
                return;
            }
            String url = buildOsmEmbedPageUrl(sel.getLatitude(), sel.getLongitude());
            try {
                getHostServices().showDocument(url);
            } catch (Exception ignored) {
                try {
                    if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                        Desktop.getDesktop().browse(URI.create(url));
                    }
                } catch (Exception ex) {
                    showAlert("Browser", "Could not open the map: " + ex.getMessage());
                }
            }
        });

        // Left side: map preview + city-wide recommended itinerary (raster OSM preview in ImageView when coords exist)
        VBox leftPane = new VBox(12, imageCaption, openOsmInBrowserLink, catalogMapStack, catalogTourSep, catalogTourHeading, catalogTourIntroLabel, catalogTourStopsVBox);
        leftPane.setPadding(new Insets(20, 10, 20, 20));
        VBox.setVgrow(catalogMapStack, Priority.NEVER);

        // Right side: catalog table + sites list
        VBox rightPane = new VBox(10);
        rightPane.setPadding(new Insets(20, 20, 20, 10));
        rightPane.getStyleClass().add("content-panel");
        searchBtn.getStyleClass().add("primary");
        HBox searchBar = new HBox(10, new Label("Search:"), catalogSearchField, searchBtn);
        searchBar.setAlignment(Pos.CENTER_LEFT);
        Label sitesLabel = new Label("Sites in selected city");
        catalogMapsList.setPlaceholder(new Label("Select a city to see its sites."));
        Separator catalogSitesSep = new Separator();
        catalogSitesSep.getStyleClass().add("catalog-loose-sep");
        Label placesHeading = new Label("Places & dining in this site");
        placesHeading.getStyleClass().add("places-section-heading");
        catalogPlacesCards.setPadding(new Insets(8, 4, 32, 4));
        catalogPlacesCards.setSpacing(12);
        rightPane.setSpacing(12);
        rightPane.getChildren().addAll(
                new Label("Map catalog – browse cities and map collections"),
                searchBar,
                catalogTable,
                sitesLabel,
                catalogMapsList,
                catalogSitesSep,
                placesHeading,
                catalogPlacesCards
        );

        catalogTable.getStyleClass().add("catalog-table");
        catalogTable.fixedCellSizeProperty().set(32);
        catalogTable.prefHeightProperty().bind(
                Bindings.createDoubleBinding(() -> {
                    int n = catalogTable.getItems() == null ? 0 : catalogTable.getItems().size();
                    double row = catalogTable.getFixedCellSize();
                    int rows = n > 0 ? Math.max(n, 1) : 6;
                    return rows * row + 54;
                }, catalogTable.getItems()));
        catalogTable.setPlaceholder(new Label("Loading catalog..."));

        catalogMapsList.prefHeightProperty().bind(
                Bindings.createDoubleBinding(() -> {
                    int n = catalogMapsList.getItems() == null ? 0 : catalogMapsList.getItems().size();
                    double row = catalogMapsList.getFixedCellSize();
                    int rows = n > 0 ? n : 3;
                    return rows * row + 8;
                }, catalogMapsList.getItems()));

        HBox mainRow = new HBox(16, leftPane, rightPane);
        mainRow.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(rightPane, Priority.ALWAYS);

        ScrollPane catalogPageScroll = new ScrollPane();
        VBox catalogPage = new VBox(14, banner, mainRow);
        catalogPage.setPadding(new Insets(12, 16, 48, 16));
        catalogPage.setStyle("-fx-background-color: transparent;");
        catalogPage.prefWidthProperty().bind(Bindings.createDoubleBinding(
                () -> Math.max(200, catalogPageScroll.getViewportBounds().getWidth() - 8),
                catalogPageScroll.viewportBoundsProperty()));
        catalogPageScroll.setContent(catalogPage);
        catalogPageScroll.setFitToWidth(true);
        catalogPageScroll.getStyleClass().add("catalog-page-scroll");
        mainRoot.setCenter(catalogPageScroll);
        resetCatalogPlacesToHint();
        resetCatalogTourPanel();
        loadCatalog();
    }

    private void resetCatalogTourPanel() {
        catalogTourIntroLabel.setText("Select a city to see a curated route across its highlighted places.");
        catalogTourStopsVBox.getChildren().clear();
    }

    private Node buildCatalogTourStopCard(TourStopDTO s) {
        Label badge = new Label(String.valueOf(s.getOrderIdx()));
        badge.getStyleClass().add("tour-stop-badge");
        Label title = new Label(s.getPlaceName());
        title.getStyleClass().add("tour-stop-place");
        title.setWrapText(true);
        StringBuilder meta = new StringBuilder(s.getSiteName());
        if (s.getRecommendedMinutes() > 0)
            meta.append(" · ~").append(s.getRecommendedMinutes()).append(" min");
        if (!s.getCategory().isEmpty())
            meta.append(" · ").append(s.getCategory());
        Label sub = new Label(meta.toString());
        sub.getStyleClass().add("tour-stop-meta");
        sub.setWrapText(true);
        sub.setMaxWidth(Double.MAX_VALUE);
        HBox top = new HBox(10, badge, title);
        top.setAlignment(Pos.TOP_LEFT);
        HBox.setHgrow(title, Priority.ALWAYS);
        VBox card = new VBox(6, top, sub);
        card.getStyleClass().add("tour-stop-card");
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private void loadCatalogRecommendedTour(int cityId) {
        catalogTourIntroLabel.setText("Loading recommended tour…");
        catalogTourStopsVBox.getChildren().clear();
        new Thread(() -> {
            try {
                FullRequest req = new FullRequest(FullRequestType.GET_TOURS_FOR_CITY, cityId);
                Response res = client.send(req);
                RecommendedTourDTO tour = null;
                if (res.isSuccess() && res.getData() instanceof RecommendedTourDTO) {
                    tour = (RecommendedTourDTO) res.getData();
                }
                RecommendedTourDTO render = tour;
                Platform.runLater(() -> {
                    catalogTourStopsVBox.getChildren().clear();
                    if (!res.isSuccess()) {
                        catalogTourIntroLabel.setText("Could not load a tour for this city.");
                        return;
                    }
                    if (render == null) {
                        catalogTourIntroLabel.setText("No recommended tour published for this city yet.");
                        return;
                    }
                    String d = render.getDescription();
                    boolean hasDesc = d != null && !d.trim().isEmpty();
                    catalogTourIntroLabel.setText(hasDesc ? d : "Suggested stops across this city's sites:");
                    if (render.getStops().isEmpty()) {
                        if (!hasDesc) {
                            Label empty = new Label("This tour has no description or stops configured yet.");
                            empty.getStyleClass().add("catalog-places-hint");
                            empty.setWrapText(true);
                            catalogTourStopsVBox.getChildren().add(empty);
                        }
                        return;
                    }
                    for (TourStopDTO s : render.getStops()) {
                        catalogTourStopsVBox.getChildren().add(buildCatalogTourStopCard(s));
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    catalogTourIntroLabel.setText("Could not load tour.");
                    catalogTourStopsVBox.getChildren().clear();
                });
            }
        }).start();
    }

    private void buildCatalogTableColumns() {
        catalogTable.getColumns().clear();
        TableColumn<CityCatalogDTO, String> nameCol = new TableColumn<>("City");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        nameCol.setPrefWidth(140);
        TableColumn<CityCatalogDTO, Number> oneCol = new TableColumn<>("One-time");
        oneCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getOneTimePrice()));
        oneCol.setPrefWidth(80);
        TableColumn<CityCatalogDTO, Number> subCol = new TableColumn<>("Subscription");
        subCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getSubscriptionPrice()));
        subCol.setPrefWidth(90);
        catalogTable.getColumns().addAll(nameCol, oneCol, subCol);
        catalogTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    /** Full catalog/search reload (shows loading/error placeholders). */
    private void loadCatalog() {
        loadCatalog(false);
    }

    /** Background refresh — keeps selection when possible (no flashy “loading” state). */
    private void loadCatalogQuietly() {
        loadCatalog(true);
    }

    @SuppressWarnings("unchecked")
    private void loadCatalog(boolean quiet) {
        CityCatalogDTO prevSel = catalogTable.getSelectionModel().getSelectedItem();
        int prevCityId = prevSel != null ? prevSel.getCityId() : -1;

        if (!quiet) {
            catalogTable.setPlaceholder(new Label("Loading..."));
        }
        new Thread(() -> {
            try {
                String q = catalogSearchField != null ? catalogSearchField.getText().trim() : "";
                FullRequest req = q.isEmpty()
                        ? new FullRequest(FullRequestType.GET_APPROVED_CITIES, null)
                        : new FullRequest(FullRequestType.SEARCH_CATALOG, new SearchPayload(q));
                Response res = client.send(req);
                if (!res.isSuccess()) {
                    if (!quiet) {
                        Platform.runLater(() -> catalogTable.setPlaceholder(new Label(
                                "Error: " + (res.getMessage() != null ? res.getMessage() : "Unknown"))));
                    }
                    return;
                }
                List<CityCatalogDTO> list = (List<CityCatalogDTO>) res.getData();

                MapSearchHitDTO sectionHit = null;
                if (!q.isEmpty()) {
                    FullRequest mapReq = new FullRequest(FullRequestType.SEARCH_MAP_SITES, new SearchPayload(q));
                    Response mapRes = client.send(mapReq);
                    if (mapRes.isSuccess() && mapRes.getData() instanceof List) {
                        List<MapSearchHitDTO> hits = (List<MapSearchHitDTO>) mapRes.getData();
                        sectionHit = pickBestMapSiteHit(q, hits);
                    }
                }

                MapSearchHitDTO chosen = sectionHit;
                Platform.runLater(() -> {
                    catalogCities = list != null ? list : List.of();
                    catalogTable.setItems(FXCollections.observableArrayList(catalogCities));
                    if (catalogCities.isEmpty()) {
                        catalogTable.setPlaceholder(new Label("No cities found."));
                    }

                    if (quiet && prevCityId > 0) {
                        catalogCities.stream()
                                .filter(c -> c.getCityId() == prevCityId)
                                .findFirst()
                                .ifPresent(row -> catalogTable.getSelectionModel().select(row));
                    }
                    if (!quiet && chosen != null) {
                        CityCatalogDTO row = catalogCities.stream()
                                .filter(c -> c.getCityId() == chosen.getCityId())
                                .findFirst()
                                .orElse(null);
                        if (row != null) {
                            pendingCatalogMapId = chosen.getMapId();
                            catalogTable.getSelectionModel().select(row);
                            catalogTable.scrollTo(row);
                        }
                    }
                });
            } catch (Exception e) {
                if (!quiet) {
                    Platform.runLater(() ->
                            catalogTable.setPlaceholder(new Label("Connection error: " + e.getMessage())));
                }
            }
        }).start();
    }

    /** Trim, lowercase, collapse internal whitespace — for comparing user query to stored titles. */
    private static String normalizeCatalogQuery(String s) {
        if (s == null) return "";
        return s.trim().replaceAll("\\s+", " ").toLowerCase();
    }

    /**
     * Picks one map/site to open automatically when it is clearly intended (exact section title,
     * a single matching site, or exactly one partial title/description match).
     */
    private static MapSearchHitDTO pickBestMapSiteHit(String rawQuery, List<MapSearchHitDTO> hits) {
        if (hits == null || hits.isEmpty()) return null;
        String nq = normalizeCatalogQuery(rawQuery);
        if (nq.isEmpty()) return null;

        List<MapSearchHitDTO> exactTitle = new ArrayList<>();
        for (MapSearchHitDTO h : hits) {
            if (normalizeCatalogQuery(h.getTitle()).equals(nq)) exactTitle.add(h);
        }
        if (!exactTitle.isEmpty()) return exactTitle.get(0);

        if (hits.size() == 1) return hits.get(0);

        List<MapSearchHitDTO> titleSubstring = new ArrayList<>();
        for (MapSearchHitDTO h : hits) {
            String nt = normalizeCatalogQuery(h.getTitle());
            if (nt.contains(nq)) titleSubstring.add(h);
        }
        if (titleSubstring.size() == 1) return titleSubstring.get(0);

        List<MapSearchHitDTO> descSubstring = new ArrayList<>();
        for (MapSearchHitDTO h : hits) {
            String nd = normalizeCatalogQuery(h.getShortDescription());
            if (nd.contains(nq)) descSubstring.add(h);
        }
        if (descSubstring.size() == 1) return descSubstring.get(0);

        return null;
    }

    private void resetCatalogPlacesToHint() {
        resetCatalogPlacesToHint("Select a site above to see curated spots, restaurants, and landmarks.");
    }

    private void resetCatalogPlacesToHint(String message) {
        catalogPlacesCards.getChildren().clear();
        Label hint = new Label(message);
        hint.setWrapText(true);
        hint.setMaxWidth(Double.MAX_VALUE);
        hint.getStyleClass().add("catalog-places-hint");
        catalogPlacesCards.getChildren().add(hint);
    }

    private Node buildCatalogPlaceCard(PoiDTO p) {
        Label nameLbl = new Label(p.getName());
        nameLbl.getStyleClass().add("place-name");
        nameLbl.setWrapText(true);
        Label catLbl = new Label(p.getCategory().isEmpty() ? "Place" : p.getCategory());
        catLbl.getStyleClass().add("place-category-pill");
        catLbl.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        HBox top = new HBox(12, nameLbl, catLbl);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(nameLbl, Priority.ALWAYS);

        VBox card = new VBox(8, top);
        String d = p.getDescription();
        if (d != null && !d.trim().isEmpty()) {
            Label descLbl = new Label(d);
            descLbl.getStyleClass().add("place-desc");
            descLbl.setWrapText(true);
            descLbl.setMaxWidth(Double.MAX_VALUE);
            card.getChildren().add(descLbl);
        }
        if (!p.isAccessible()) {
            Label note = new Label("Verify accessibility before visiting");
            note.getStyleClass().add("place-access-note");
            card.getChildren().add(note);
        }
        card.getStyleClass().add("place-card");
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private void loadCatalogPlacesForSite(int mapId) {
        catalogPlacesCards.getChildren().clear();
        Label loading = new Label("Loading…");
        loading.getStyleClass().add("catalog-places-hint");
        catalogPlacesCards.getChildren().add(loading);

        new Thread(() -> {
            try {
                FullRequest req = new FullRequest(FullRequestType.GET_POIS_FOR_MAP, mapId);
                Response res = client.send(req);
                @SuppressWarnings("unchecked")
                List<PoiDTO> list = res.isSuccess() && res.getData() instanceof List
                        ? (List<PoiDTO>) res.getData()
                        : List.of();
                Platform.runLater(() -> {
                    catalogPlacesCards.getChildren().clear();
                    if (!res.isSuccess()) {
                        resetCatalogPlacesToHint("Could not load places for this site.");
                        return;
                    }
                    if (list.isEmpty()) {
                        Label empty = new Label("No curated places listed for this site yet.");
                        empty.setWrapText(true);
                        empty.setMaxWidth(Double.MAX_VALUE);
                        empty.getStyleClass().add("catalog-places-hint");
                        catalogPlacesCards.getChildren().add(empty);
                        return;
                    }
                    for (PoiDTO p : list) {
                        catalogPlacesCards.getChildren().add(buildCatalogPlaceCard(p));
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> resetCatalogPlacesToHint("Could not load places."));
            }
        }).start();
    }

    @SuppressWarnings("unchecked")
    private void loadEmployeePoisList(ListView<PoiDTO> list, int mapId) {
        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.GET_POIS_FOR_MAP, mapId);
                Response res = client.send(req);
                List<PoiDTO> data = res.isSuccess() && res.getData() instanceof List
                        ? (List<PoiDTO>) res.getData()
                        : List.of();
                Platform.runLater(() -> list.setItems(FXCollections.observableArrayList(data != null ? data : List.of())));
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Error", "Could not load places: " + ex.getMessage()));
            }
        }).start();
    }

    private void loadEmployeeCityTourDraft(int cityId, TextArea ta) {
        ta.setDisable(true);
        ta.setText("Loading…");
        new Thread(() -> {
            try {
                FullRequest req = new FullRequest(FullRequestType.GET_TOURS_FOR_CITY, cityId);
                Response res = client.send(req);
                String text = "";
                if (res.isSuccess() && res.getData() instanceof RecommendedTourDTO) {
                    RecommendedTourDTO dto = (RecommendedTourDTO) res.getData();
                    if (dto != null && dto.getDescription() != null) text = dto.getDescription();
                }
                String out = text;
                Platform.runLater(() -> {
                    ta.setText(out);
                    ta.positionCaret(out.length());
                    ta.setDisable(false);
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    ta.setText("");
                    ta.setDisable(false);
                    showAlert("Tour", "Could not load current tour: " + ex.getMessage());
                });
            }
        }).start();
    }

    private void showAddPoiEmployeeDialog(MapWithImageDTO map, Runnable onSaved) {
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Add place / restaurant");
        d.initOwner(mainStage);
        d.initModality(Modality.APPLICATION_MODAL);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(18, 24, 8, 24));
        ColumnConstraints labelCol = new ColumnConstraints();
        labelCol.setMinWidth(GridPane.USE_PREF_SIZE);
        ColumnConstraints fieldCol = new ColumnConstraints();
        fieldCol.setHgrow(Priority.ALWAYS);
        fieldCol.setMinWidth(260);
        grid.getColumnConstraints().addAll(labelCol, fieldCol);

        TextField nameField = new TextField();
        nameField.setPromptText("e.g. Acadia Beach");
        TextField categoryField = new TextField();
        categoryField.setPromptText("Restaurant · Café · Viewpoint...");
        TextArea descriptionField = new TextArea();
        descriptionField.setPromptText("Short recommendation for visitors");
        descriptionField.setWrapText(true);
        descriptionField.setPrefRowCount(4);

        CheckBox accessibleField = new CheckBox("Generally accessible");
        accessibleField.setSelected(true);

        int row = 0;
        grid.add(new Label("Name *"), 0, row);
        GridPane.setHgrow(nameField, Priority.ALWAYS);
        grid.add(nameField, 1, row++);
        grid.add(new Label("Category"), 0, row);
        GridPane.setHgrow(categoryField, Priority.ALWAYS);
        grid.add(categoryField, 1, row++);
        Label descLabel = new Label("Description");
        GridPane.setValignment(descLabel, VPos.TOP);
        grid.add(descLabel, 0, row);
        grid.add(descriptionField, 1, row);
        GridPane.setHgrow(descriptionField, Priority.ALWAYS);
        row++;
        grid.add(accessibleField, 0, row, 2, 1);

        d.getDialogPane().setHeaderText("Site: " + map.getTitle());
        d.getDialogPane().setContent(grid);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Button okBtn = (Button) d.getDialogPane().lookupButton(ButtonType.OK);
        okBtn.addEventFilter(ActionEvent.ACTION, ev -> {
            if (nameField.getText().trim().isEmpty()) {
                ev.consume();
                showAlert("Name required", "Enter a short name for this place.");
            }
        });
        d.showAndWait().filter(t -> t == ButtonType.OK).ifPresent(ok -> new Thread(() -> {
            SavePoiPayload payload = new SavePoiPayload(
                    0,
                    map.getMapId(),
                    nameField.getText().trim(),
                    0,
                    0,
                    categoryField.getText(),
                    descriptionField.getText(),
                    accessibleField.isSelected());
            try {
                FullRequest req = staffReq(FullRequestType.SAVE_POI, payload);
                Response res = client.send(req);
                Platform.runLater(() -> {
                    if (res.isSuccess()) {
                        onSaved.run();
                        showAlert("Saved", "Place added.");
                    } else showAlert("Error", res.getMessage());
                });
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Error", ex.getMessage()));
            }
        }).start());
    }

    // ---- Registration form (spec: electronic form + payment terms) ----

    private void showRegisterForm() {
        HBox nav = new HBox(12);
        nav.setPadding(new Insets(12, 16, 12, 16));
        nav.setAlignment(Pos.CENTER_LEFT);
        Button catalogBtn = new Button("Catalog");
        Button registerBtn = new Button("Register");
        Button customerLoginBtn = new Button("Customer Login");
        Button employeeLoginBtn = new Button("Employee Login");
        catalogBtn.setOnAction(e -> showLanding());
        registerBtn.setOnAction(e -> showRegisterForm());
        customerLoginBtn.setOnAction(e -> showCustomerLoginDialog());
        employeeLoginBtn.setOnAction(e -> showEmployeeLoginDialog());
        nav.getChildren().addAll(new Label("GCM"), catalogBtn, registerBtn, customerLoginBtn, employeeLoginBtn);
        mainRoot.setTop(nav);

        // Split layout: left image, right form card
        HBox layout = new HBox(40);
        layout.getStyleClass().add("register-layout");
        layout.setPadding(new Insets(40, 60, 40, 60));

        // Left: feature image + title/subtitle
        VBox left = new VBox(16);
        left.getStyleClass().add("register-left");
        left.setAlignment(Pos.CENTER);
        ImageView globeImage = new ImageView();
        globeImage.setPreserveRatio(true);
        globeImage.setFitWidth(320);
        try {
            String imgPath = "C:\\Users\\ameer\\.cursor\\projects\\c-Users-ameer-OneDrive-Desktop-projectto5na\\assets\\c__Users_ameer_AppData_Roaming_Cursor_User_workspaceStorage_48f8a98da40e1fdf2331bbc65fd6ec7a_images_unnamed-dc721e09-8066-43b1-a4a4-ee404940379a.png";
            globeImage.setImage(new Image(new java.io.File(imgPath).toURI().toString()));
        } catch (Exception ignored) { }
        Label leftTitle = new Label("GCM - Global City Map");
        leftTitle.getStyleClass().add("register-left-title");
        Label leftSubtitle = new Label("Your connected city map experience");
        leftSubtitle.getStyleClass().add("register-left-subtitle");
        left.getChildren().addAll(globeImage, leftTitle, leftSubtitle);

        TextField fullNameField = new TextField();
        fullNameField.setPromptText("Full name");
        TextField usernameField = new TextField();
        usernameField.setPromptText("Username");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        TextField phoneField = new TextField();
        phoneField.setPromptText("Phone");
        TextField emailField = new TextField();
        emailField.setPromptText("Email");
        Label paymentHeading = new Label("Payment card");
        paymentHeading.getStyleClass().add("register-field-label");
        paymentHeading.setStyle("-fx-font-weight: bold;");
        TextField cardNumberField = new TextField();
        cardNumberField.setPromptText("Card number (digits)");
        TextField expiryField = new TextField();
        expiryField.setPromptText("Expiry MM / YY");
        PasswordField cvvField = new PasswordField();
        cvvField.setPromptText("CVV — 3 digits");
        CheckBox paymentTermsCheck = new CheckBox("I agree to the payment terms");
        Label statusLabel = new Label();
        Button submitBtn = new Button("CREATE MY ACCOUNT     next >");
        submitBtn.getStyleClass().add("primary-cta");

        VBox right = new VBox(18);
        right.getStyleClass().add("register-card");
        right.setPadding(new Insets(32));

        Label title = new Label("Create Your GCM Account");
        title.getStyleClass().add("register-title");
        Label subtitle = new Label("Create account — add your payment card details and agree to the payment terms");
        subtitle.getStyleClass().add("register-subtitle");

        fullNameField.setPrefWidth(320);
        usernameField.setPrefWidth(320);
        passwordField.setPrefWidth(320);
        phoneField.setPrefWidth(320);
        emailField.setPrefWidth(320);
        cardNumberField.setPrefWidth(320);
        expiryField.setPrefWidth(320);
        cvvField.setPrefWidth(320);

        right.getChildren().addAll(
                title,
                subtitle,
                buildIconFieldRow("Full name", fullNameField, "\uD83D\uDC64"),
                buildIconFieldRow("Username", usernameField, "@"),
                buildIconFieldRow("Password", passwordField, "\uD83D\uDD12"),
                buildIconFieldRow("Phone", phoneField, "\u260E"),
                buildIconFieldRow("Email", emailField, "\u2709"),
                paymentHeading,
                buildIconFieldRow("Card number", cardNumberField, "\uD83D\uDCB3"),
                buildIconFieldRow("Expiry", expiryField, "\uD83D\uDCC5"),
                buildIconFieldRow("CVV", cvvField, "\u2731"),
                paymentTermsCheck,
                statusLabel,
                submitBtn
        );

        ScrollPane scroll = new ScrollPane(right);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(false);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        scroll.setMinWidth(400);

        layout.getChildren().addAll(left, scroll);
        HBox.setHgrow(scroll, Priority.ALWAYS);
        mainRoot.setCenter(layout);

        submitBtn.setOnAction(e -> {
            String fullName = fullNameField.getText().trim();
            String username = usernameField.getText().trim();
            String password = passwordField.getText();
            String phone = phoneField.getText().trim();
            String email = emailField.getText().trim();
            if (fullName.isEmpty() || username.isEmpty() || password.isEmpty() || email.isEmpty()) {
                statusLabel.setText("Please fill required fields: full name, username, password, email.");
                return;
            }
            String digits = cardNumberField.getText().replaceAll("\\D", "");
            String expDigits = expiryField.getText().replaceAll("\\D", "");
            String cvvDigits = cvvField.getText().replaceAll("\\D", "");
            if (digits.length() < 13 || digits.length() > 19) {
                statusLabel.setText("Card number must contain 13–19 digits.");
                return;
            }
            if (!expDigits.matches("\\d{4}")) {
                statusLabel.setText("Expiry must be MM / YY (e.g. 08/27).");
                return;
            }
            int mm = Integer.parseInt(expDigits.substring(0, 2));
            if (mm < 1 || mm > 12) {
                statusLabel.setText("Expiry month must be between 01 and 12.");
                return;
            }
            if (!cvvDigits.matches("\\d{3}")) {
                statusLabel.setText("CVV must be exactly 3 digits.");
                return;
            }
            if (!paymentTermsCheck.isSelected()) {
                statusLabel.setText("You must agree to the payment terms.");
                return;
            }
            statusLabel.setText("");
            submitBtn.setDisable(true);
            new Thread(() -> {
                try {
                    FullRequest req = new FullRequest(FullRequestType.REGISTER_CUSTOMER,
                            new RegisterCustomerPayload(fullName, username, password, phone, email,
                                    cardNumberField.getText(),
                                    expiryField.getText(),
                                    cvvField.getText()));
                    Response res = client.send(req);
                    if (res.isSuccess()) {
                        Platform.runLater(() -> {
                            showAlert("Registration successful", "You can now log in as a customer.");
                            showLanding();
                        });
                    } else {
                        Platform.runLater(() -> {
                            statusLabel.setText(res.getMessage() != null ? res.getMessage() : "Registration failed.");
                            submitBtn.setDisable(false);
                        });
                    }
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        statusLabel.setText("Error: " + ex.getMessage());
                        submitBtn.setDisable(false);
                    });
                }
            }).start();
        });

    }

    private Node buildIconFieldRow(String labelText, TextInputControl field, String iconText) {
        VBox container = new VBox(4);
        Label label = new Label(labelText + ":");
        label.getStyleClass().add("register-field-label");
        HBox row = new HBox(6);
        row.getStyleClass().add("register-input-row");
        row.setAlignment(Pos.CENTER_LEFT);
        Label icon = new Label(iconText);
        icon.getStyleClass().add("register-input-icon");
        icon.setMinWidth(24);
        icon.setAlignment(Pos.CENTER);
        HBox.setHgrow(field, Priority.ALWAYS);
        row.getChildren().addAll(icon, field);
        container.getChildren().addAll(label, row);
        return container;
    }

    // ---- Customer login -> Customer home ----

    private void showCustomerLoginDialog() {
        Dialog<String[]> d = new Dialog<>();
        d.setTitle("Customer Login");
        d.setHeaderText("Sign in with your username and password");
        TextField usernameField = new TextField();
        usernameField.setPromptText("Username");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        Label statusLabel = new Label();
        d.getDialogPane().setContent(new VBox(10, new Label("Username:"), usernameField, new Label("Password:"), passwordField, statusLabel));
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.setResultConverter(bt -> bt == ButtonType.OK ? new String[]{usernameField.getText().trim(), passwordField.getText()} : null);
        d.showAndWait().ifPresent(credentials -> {
            if (credentials[0].isEmpty() || credentials[1].isEmpty()) return;
            new Thread(() -> {
                try {
                    FullRequest req = new FullRequest(FullRequestType.CUSTOMER_LOGIN,
                            new RegisterCustomerPayload("", credentials[0], credentials[1], "", ""));
                    Response res = client.send(req);
                    if (res.isSuccess() && res.getData() instanceof CustomerDTO) {
                        Platform.runLater(() -> showCustomerHome((CustomerDTO) res.getData()));
                    } else {
                        Platform.runLater(() -> showAlert("Login failed", res.getMessage() != null ? res.getMessage() : "Invalid username or password."));
                    }
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        });
    }

    private void showCustomerHome(CustomerDTO customer) {
        currentCustomer = customer;
        customerPollTasks.clear();

        // Header bar (dark blue)
        HBox headerBar = new HBox(12);
        headerBar.getStyleClass().add("header-bar");
        headerBar.setAlignment(Pos.CENTER_LEFT);
        headerBar.setPadding(new Insets(12, 20, 12, 20));
        customerHomeHeaderLabel = new Label("Customer: " + customer.getFullName());
        Region hdrSpacer = new Region();
        HBox.setHgrow(hdrSpacer, Priority.ALWAYS);
        Label serverLbl = new Label("Server " + connectionHost + ":" + connectionPort);
        serverLbl.getStyleClass().add("catalog-tour-intro");
        headerBar.getChildren().addAll(customerHomeHeaderLabel, hdrSpacer, serverLbl);
        mainRoot.setTop(headerBar);

        // Sidebar menu: Purchase History, Buy, My profile, Contact support, Sign out
        VBox sidebar = new VBox(0);
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(220);
        sidebar.setMinWidth(220);

        VBox purchasesView = buildCustomerPurchasesView();
        VBox mapUpdatesView = buildCustomerMapUpdatesView();
        VBox buyView = buildCustomerBuyView();
        VBox profileView = new VBox();
        this.customerProfilePanel = profileView;
        populateCustomerProfilePanel(null);
        VBox contactView = buildCustomerContactView();
        purchasesView.getStyleClass().add("content-panel");
        mapUpdatesView.getStyleClass().add("content-panel");
        buyView.getStyleClass().add("content-panel");
        profileView.getStyleClass().add("content-panel");
        contactView.getStyleClass().add("content-panel");

        StackPane contentStack = new StackPane();
        contentStack.getChildren().addAll(purchasesView, mapUpdatesView, buyView, profileView, contactView);
        purchasesView.setVisible(true);
        mapUpdatesView.setVisible(false);
        buyView.setVisible(false);
        profileView.setVisible(false);
        contactView.setVisible(false);

        java.util.List<VBox> views = java.util.List.of(purchasesView, mapUpdatesView, buyView, profileView, contactView);

        Button purchasesItem = createSidebarItem("Purchase History", "►", true);
        Button mapUpdatesItem = createSidebarItem("Map updates", "►", false);
        Button buyItem = createSidebarItem("Buy", "►", false);
        Button profileItem = createSidebarItem("My profile", "►", false);
        Button contactItem = createSidebarItem("Contact support", "►", false);
        Region spacer = new Region();
        VBox.setVgrow(spacer, Priority.ALWAYS);
        Separator sep = new Separator();
        sep.getStyleClass().add("sidebar-divider");
        Button signOutItem = createSidebarItem("Sign out", "►", false);
        signOutItem.getStyleClass().add("sign-out");

        sidebar.getChildren().addAll(purchasesItem, mapUpdatesItem, buyItem, profileItem, contactItem, spacer, sep, signOutItem);

        java.util.function.BiConsumer<Button, Integer> selectItem = (selectedBtn, viewIndex) -> {
            purchasesItem.getStyleClass().remove("selected");
            mapUpdatesItem.getStyleClass().remove("selected");
            buyItem.getStyleClass().remove("selected");
            profileItem.getStyleClass().remove("selected");
            contactItem.getStyleClass().remove("selected");
            selectedBtn.getStyleClass().add("selected");
            for (int i = 0; i < views.size(); i++) {
                VBox v = views.get(i);
                if (i == viewIndex) {
                    v.setTranslateX(80);
                    v.setOpacity(0.6);
                    v.setVisible(true);
                    TranslateTransition slide = new TranslateTransition(Duration.millis(220), v);
                    slide.setToX(0);
                    slide.setOnFinished(e2 -> v.setOpacity(1));
                    javafx.animation.FadeTransition fade = new javafx.animation.FadeTransition(Duration.millis(220), v);
                    fade.setFromValue(0.6);
                    fade.setToValue(1);
                    slide.play();
                    fade.play();
                } else {
                    v.setVisible(false);
                }
            }
        };

        purchasesItem.setOnAction(e -> {
            selectItem.accept(purchasesItem, 0);
            if (currentCustomer != null) loadSubscriptionReminders();
        });
        mapUpdatesItem.setOnAction(e -> {
            selectItem.accept(mapUpdatesItem, 1);
            loadCustomerMapNotices();
        });
        buyItem.setOnAction(e -> selectItem.accept(buyItem, 2));
        profileItem.setOnAction(e -> selectItem.accept(profileItem, 3));
        contactItem.setOnAction(e -> selectItem.accept(contactItem, 4));
        signOutItem.setOnAction(e -> onBackToLanding.run());

        BorderPane customerRoot = new BorderPane();
        customerRoot.setLeft(sidebar);
        customerRoot.setCenter(contentStack);
        BorderPane.setMargin(contentStack, new Insets(0));
        mainRoot.setCenter(customerRoot);
        loadSubscriptionReminders();
    }

    /**
     * Messages for customers who bought a city when an employee’s map change was approved.
     */
    private VBox buildCustomerMapUpdatesView() {
        TableView<CustomerMapNoticeDTO> table = new TableView<>();
        customerMapNoticesTable = table;
        TableColumn<CustomerMapNoticeDTO, String> cityCol = new TableColumn<>("City");
        cityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        TableColumn<CustomerMapNoticeDTO, String> msgCol = new TableColumn<>("Message");
        msgCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMessage()));
        TableColumn<CustomerMapNoticeDTO, String> whenCol = new TableColumn<>("Sent");
        whenCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCreatedAt()));
        TableColumn<CustomerMapNoticeDTO, String> readCol = new TableColumn<>("Read");
        readCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().isRead() ? "Yes" : "No"));
        table.getColumns().addAll(cityCol, msgCol, whenCol, readCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("No updates yet. Purchased cities notify you when maps change."));

        Button refreshBtn = new Button("Refresh");
        refreshBtn.setOnAction(e -> loadCustomerMapNotices());
        Button markReadBtn = new Button("Mark selected as read");
        markReadBtn.setOnAction(e -> {
            CustomerMapNoticeDTO sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) {
                showAlert("Map updates", "Select a row.");
                return;
            }
            if (currentCustomer == null) return;
            markReadBtn.setDisable(true);
            new Thread(() -> {
                try {
                    FullRequest req = new FullRequest(FullRequestType.MARK_MAP_NOTICE_READ,
                            new NoticeReadPayload(sel.getNoticeId(), currentCustomer.getCustomerId()));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        markReadBtn.setDisable(false);
                        if (!res.isSuccess()) {
                            showAlert("Map updates", res.getMessage() != null ? res.getMessage() : "Could not update.");
                        } else loadCustomerMapNotices();
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        markReadBtn.setDisable(false);
                        showAlert("Error", ex.getMessage());
                    });
                }
            }).start();
        });

        Label hint = new Label("These notices are created when approved map changes affect a city you purchased.");
        hint.setWrapText(true);
        VBox v = new VBox(10, hint, new HBox(8, refreshBtn, markReadBtn), table);
        v.setPadding(new Insets(16));
        VBox.setVgrow(table, Priority.ALWAYS);
        table.setPrefHeight(360);
        customerPollTasks.add(() -> loadCustomerMapNotices(true));
        return v;
    }

    @SuppressWarnings("unchecked")
    private void loadCustomerMapNotices() {
        loadCustomerMapNotices(false);
    }

    @SuppressWarnings("unchecked")
    private void loadCustomerMapNotices(boolean silent) {
        TableView<CustomerMapNoticeDTO> table = customerMapNoticesTable;
        if (table == null || currentCustomer == null) return;
        new Thread(() -> {
            try {
                FullRequest req = new FullRequest(FullRequestType.GET_MY_MAP_NOTICES, currentCustomer.getCustomerId());
                Response res = client.send(req);
                Platform.runLater(() -> {
                    if (res.isSuccess() && res.getData() instanceof List) {
                        List<CustomerMapNoticeDTO> list = (List<CustomerMapNoticeDTO>) res.getData();
                        table.setItems(FXCollections.observableArrayList(list != null ? list : List.of()));
                    } else if (!res.isSuccess() && !silent) {
                        showAlert("Map updates", res.getMessage() != null ? res.getMessage() : "Could not load notices.");
                    }
                });
            } catch (Exception ex) {
                if (!silent) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }
        }).start();
    }

    private Button createSidebarItem(String text, String arrow, boolean selected) {
        Button btn = new Button();
        btn.getStyleClass().add("sidebar-item");
        if (selected) btn.getStyleClass().add("selected");
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        Label lbl = new Label(text);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label arr = new Label(arrow);
        arr.getStyleClass().add("arrow");
        row.getChildren().addAll(lbl, spacer, arr);
        btn.setGraphic(row);
        btn.setMaxWidth(Double.MAX_VALUE);
        btn.setAlignment(Pos.CENTER_LEFT);
        return btn;
    }

    private VBox buildCustomerPurchasesView() {
        TableView<PurchaseDTO> table = new TableView<>();
        TableColumn<PurchaseDTO, String> cityCol = new TableColumn<>("City");
        cityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        TableColumn<PurchaseDTO, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPurchaseType()));
        TableColumn<PurchaseDTO, Number> amountCol = new TableColumn<>("Amount");
        amountCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getAmount()));
        TableColumn<PurchaseDTO, String> dateCol = new TableColumn<>("Purchase date");
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPurchaseDate() != null ? c.getValue().getPurchaseDate().toString() : ""));
        TableColumn<PurchaseDTO, String> endDateCol = new TableColumn<>("End date");
        endDateCol.setCellValueFactory(c -> new SimpleStringProperty(
            c.getValue().getSubscriptionEndDate() != null ? c.getValue().getSubscriptionEndDate().toString() : "One-time"));
        table.getColumns().addAll(cityCol, typeCol, amountCol, dateCol, endDateCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        // Right side: maps for selected purchased city + map image viewer
        ListView<MapWithImageDTO> purchasedMapsList = new ListView<>();
        purchasedMapsList.setPlaceholder(new Label("Select a purchase to see its maps."));
        purchasedMapsList.setPrefHeight(180);
        purchasedMapsList.setCellFactory(lv -> new ListCell<>() {
            private final ImageView thumb = new ImageView();
            private final Label label = new Label();
            {
                thumb.setFitWidth(32);
                thumb.setFitHeight(32);
                thumb.setPreserveRatio(true);
                label.setStyle("-fx-font-size: 12px;");
                setPadding(new Insets(4, 8, 4, 8));
            }
            @Override
            protected void updateItem(MapWithImageDTO m, boolean empty) {
                super.updateItem(m, empty);
                if (empty || m == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                        try {
                            thumb.setImage(new Image(Paths.get(m.getImagePath()).toUri().toString(), 32, 32, true, true));
                        } catch (Exception e) { thumb.setImage(null); }
                    } else thumb.setImage(null);
                    label.setText(m.getTitle());
                    setGraphic(new HBox(8, thumb, label));
                }
            }
        });
        ImageView purchasedMapImageView = new ImageView();
        purchasedMapImageView.setPreserveRatio(true);
        purchasedMapImageView.setFitWidth(380);
        purchasedMapImageView.setFitHeight(260);
        final WebView purchasedOsmWebView = new WebView();
        purchasedOsmWebView.setPrefSize(380, 260);
        purchasedOsmWebView.setMaxSize(380, 260);
        purchasedOsmWebView.setVisible(false);
        purchasedOsmWebView.setManaged(false);
        StackPane purchasedMapStack = new StackPane();
        purchasedMapStack.setMinSize(380, 260);
        purchasedMapStack.getChildren().addAll(purchasedOsmWebView, purchasedMapImageView);
        Label purchasedMapCaption = new Label("Select a purchase above, then click a map to view it here.");
        purchasedMapsList.getSelectionModel().selectedItemProperty().addListener((o, a, m) -> {
            PurchaseDTO pur = table.getSelectionModel().getSelectedItem();
            if (m == null) {
                if (pur != null) {
                    showCityOsmOrStaticByCityId(pur.getCityId(), pur.getCityName(), purchasedOsmWebView,
                            purchasedMapImageView, purchasedMapCaption, 380, 260);
                }
                return;
            }
            if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                try {
                    purchasedOsmWebView.setVisible(false);
                    purchasedOsmWebView.setManaged(false);
                    purchasedOsmWebView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
                    purchasedMapImageView.setMouseTransparent(false);
                    purchasedMapImageView.setImage(new Image(Paths.get(m.getImagePath()).toUri().toString(), 380, 260, true, true));
                    purchasedMapCaption.setText(m.getTitle());
                } catch (Exception ignored) { }
            } else {
                purchasedMapImageView.setImage(null);
                purchasedMapImageView.setMouseTransparent(true);
                if (pur != null) {
                    showCityOsmOrStaticByCityId(pur.getCityId(), pur.getCityName(), purchasedOsmWebView,
                            purchasedMapImageView, purchasedMapCaption, 380, 260);
                } else {
                    purchasedMapCaption.setText(m.getTitle() + " (no image)");
                }
            }
        });

        Label mapsSectionLabel = new Label("Maps for selected city");
        VBox mapsSection = new VBox(8, mapsSectionLabel, purchasedMapsList, purchasedMapCaption, purchasedMapStack);
        VBox.setVgrow(purchasedMapsList, Priority.SOMETIMES);
        mapsSection.setMinWidth(320);

        table.getSelectionModel().selectedItemProperty().addListener((o, prev, selected) -> {
            if (selected == null) {
                lastMyPurchaseRowId = -1;
                purchasedMapsList.getItems().clear();
                purchasedOsmWebView.setVisible(false);
                purchasedOsmWebView.setManaged(false);
                purchasedOsmWebView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
                purchasedMapImageView.setMouseTransparent(false);
                purchasedMapImageView.setImage(null);
                purchasedMapCaption.setText("Select a purchase above, then click a map to view it here.");
                mapsSectionLabel.setText("Maps for selected city");
                return;
            }
            if (selected.getPurchaseId() == lastMyPurchaseRowId) {
                return;
            }
            lastMyPurchaseRowId = selected.getPurchaseId();
            mapsSectionLabel.setText("Maps for " + selected.getCityName());
            loadMapsForCityInto(selected.getCityId(), purchasedMapsList, false);
            purchasedMapCaption.setText("Click a map above to view it.");
            showCityOsmOrStaticByCityId(selected.getCityId(), selected.getCityName(), purchasedOsmWebView,
                    purchasedMapImageView, purchasedMapCaption, 380, 260);
        });

        HBox mainRow = new HBox(20);
        VBox leftSection = new VBox(10, new Label("My purchases"), table);
        leftSection.setPadding(new Insets(16, 0, 16, 16));
        VBox.setVgrow(table, Priority.ALWAYS);
        mainRow.getChildren().addAll(leftSection, mapsSection);
        HBox.setHgrow(leftSection, Priority.ALWAYS);
        mainRow.setPadding(new Insets(16));

        VBox v = new VBox(10, mainRow);
        v.setPadding(new Insets(16));
        VBox.setVgrow(mainRow, Priority.ALWAYS);
        loadCustomerPurchases(table);
        customerPollTasks.add(() -> loadCustomerPurchases(table, true));
        return v;
    }

    @SuppressWarnings("unchecked")
    private void loadSubscriptionReminders() {
        if (currentCustomer == null) return;
        new Thread(() -> {
            try {
                FullRequest req = new FullRequest(FullRequestType.GET_SUBSCRIPTION_REMINDERS, currentCustomer.getCustomerId());
                Response res = client.send(req);
                if (!res.isSuccess() || !(res.getData() instanceof List)) return;
                List<SubscriptionReminderDTO> list = (List<SubscriptionReminderDTO>) res.getData();
                if (list == null || list.isEmpty()) return;
                StringBuilder msg = new StringBuilder("Your subscription ends within the next week. Consider renewing!\n\n");
                for (SubscriptionReminderDTO r : list) {
                    msg.append("• ").append(r.getCityName()).append(" ends on ").append(r.getEndDate()).append("\n");
                }
                String message = msg.toString();
                List<SubscriptionReminderDTO> toMark = list;
                Platform.runLater(() -> {
                    showAlert("Renewal reminder", message);
                    for (SubscriptionReminderDTO r : toMark) {
                        try {
                            client.send(new FullRequest(FullRequestType.MARK_REMINDER_SENT, r.getPurchaseId()));
                        } catch (Exception ignored) { }
                    }
                });
            } catch (Exception ignored) { }
        }).start();
    }

    @SuppressWarnings("unchecked")
    private void loadCustomerPurchases(TableView<PurchaseDTO> table) {
        loadCustomerPurchases(table, false);
    }

    @SuppressWarnings("unchecked")
    private void loadCustomerPurchases(TableView<PurchaseDTO> table, boolean silent) {
        if (currentCustomer == null) return;
        java.util.Objects.requireNonNull(table);
        PurchaseDTO prev = table.getSelectionModel().getSelectedItem();
        int prevCity = prev != null ? prev.getCityId() : -1;

        new Thread(() -> {
            try {
                FullRequest req = new FullRequest(FullRequestType.GET_MY_PURCHASES, currentCustomer.getCustomerId());
                Response res = client.send(req);
                if (res.isSuccess() && res.getData() instanceof List) {
                    List<PurchaseDTO> list = (List<PurchaseDTO>) res.getData();
                    Platform.runLater(() -> {
                        table.setItems(FXCollections.observableArrayList(list != null ? list : List.of()));
                        if (silent && prevCity > 0 && list != null) {
                            list.stream()
                                    .filter(p -> p.getCityId() == prevCity)
                                    .findFirst()
                                    .ifPresent(row -> table.getSelectionModel().select(row));
                        }
                    });
                }
            } catch (Exception ex) {
                if (!silent) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }
        }).start();
    }

    private VBox buildCustomerBuyView() {
        TableView<CityCatalogDTO> cityTable = new TableView<>();
        TableColumn<CityCatalogDTO, String> nameCol = new TableColumn<>("City");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        TableColumn<CityCatalogDTO, Number> oneCol = new TableColumn<>("One-time");
        oneCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getOneTimePrice()));
        TableColumn<CityCatalogDTO, Number> subCol = new TableColumn<>("Subscription");
        subCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getSubscriptionPrice()));
        cityTable.getColumns().addAll(nameCol, oneCol, subCol);
        cityTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        cityTable.setPrefHeight(260);
        ImageView buyMapImageView = new ImageView();
        buyMapImageView.setPreserveRatio(true);
        buyMapImageView.setFitHeight(260);
        buyMapImageView.setFitWidth(420);
        final WebView buyOsmWebView = new WebView();
        buyOsmWebView.setPrefSize(420, 260);
        buyOsmWebView.setMaxSize(420, 260);
        buyOsmWebView.setVisible(false);
        buyOsmWebView.setManaged(false);
        StackPane buyMapStack = new StackPane();
        buyMapStack.setMinSize(420, 260);
        buyMapStack.getChildren().addAll(buyOsmWebView, buyMapImageView);
        Label buyMapCaption = new Label("Select a city to see its map image.");
        cityTable.getSelectionModel().selectedItemProperty().addListener((o, prev, selected) -> {
            if (selected == null) {
                buyOsmWebView.setVisible(false);
                buyOsmWebView.setManaged(false);
                buyOsmWebView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
                buyMapImageView.setMouseTransparent(false);
                buyMapImageView.setImage(null);
                buyMapCaption.setText("Select a city to see its map image.");
                return;
            }
            applyOsmOrStaticCityPreview(selected, buyOsmWebView, buyMapImageView, buyMapCaption, 420, 260);
        });
        ComboBox<String> typeCombo = new ComboBox<>(FXCollections.observableArrayList("ONETIME", "SUBSCRIPTION"));
        typeCombo.getSelectionModel().selectFirst();
        Spinner<Integer> monthsSpinner = new Spinner<>(1, 6, 1);
        Label statusLabel = new Label();
        Button buyBtn = new Button("Purchase");
        buyBtn.setOnAction(e -> {
            CityCatalogDTO sel = cityTable.getSelectionModel().getSelectedItem();
            if (sel == null) { statusLabel.setText("Select a city."); return; }
            String type = typeCombo.getSelectionModel().getSelectedItem();
            int months = type.equals("SUBSCRIPTION") ? monthsSpinner.getValue() : 0;
            new Thread(() -> {
                try {
                    FullRequest req = new FullRequest(type.equals("ONETIME") ? FullRequestType.PURCHASE_ONETIME : FullRequestType.PURCHASE_SUBSCRIPTION,
                            new PurchasePayload(currentCustomer.getCustomerId(), sel.getCityId(), type, months));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        if (res.isSuccess()) {
                            statusLabel.setText("Purchase successful.");
                            loadCatalogForBuyView(cityTable, false);
                        } else {
                            String msg = res.getMessage() != null ? res.getMessage() : "Purchase failed.";
                            statusLabel.setText(msg);
                            if (msg.contains("already purchased")) showAlert("Already purchased", msg);
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> statusLabel.setText("Error: " + ex.getMessage()));
                }
            }).start();
        });
        VBox v = new VBox(10,
                new Label("Choose a city and purchase type"),
                cityTable,
                buyMapCaption,
                buyMapStack,
                new HBox(10, new Label("Type:"), typeCombo, new Label("Months (subscription):"), monthsSpinner, buyBtn),
                statusLabel
        );
        v.setPadding(new Insets(16));
        VBox.setVgrow(cityTable, Priority.ALWAYS);
        loadCatalogForBuyView(cityTable, false);
        customerPollTasks.add(() -> loadCatalogForBuyView(cityTable, true));
        return v;
    }

    @SuppressWarnings("unchecked")
    private void loadCatalogForBuyView(TableView<CityCatalogDTO> cityTable) {
        loadCatalogForBuyView(cityTable, false);
    }

    @SuppressWarnings("unchecked")
    private void loadCatalogForBuyView(TableView<CityCatalogDTO> cityTable, boolean silent) {
        CityCatalogDTO sel = cityTable.getSelectionModel().getSelectedItem();
        int keepId = sel != null ? sel.getCityId() : -1;

        new Thread(() -> {
            try {
                FullRequest req = new FullRequest(FullRequestType.GET_APPROVED_CITIES, null);
                Response res = client.send(req);
                if (res.isSuccess() && res.getData() instanceof List) {
                    List<CityCatalogDTO> raw = (List<CityCatalogDTO>) res.getData();
                    List<CityCatalogDTO> out = raw != null ? raw : List.of();
                    Platform.runLater(() -> {
                        cityTable.setItems(FXCollections.observableArrayList(out));
                        if (silent && keepId > 0) {
                            out.stream()
                                    .filter(c -> c.getCityId() == keepId)
                                    .findFirst()
                                    .ifPresent(row -> cityTable.getSelectionModel().select(row));
                        }
                    });
                }
            } catch (Exception ex) {
                if (!silent) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }
        }).start();
    }

    /**
     * Validates optional payment update: empty card field = ok; otherwise same rules as registration.
     *
     * @return error message or null
     */
    private static String validateProfileCardReplacement(String cardNumberField, String expiryField, String cvvField) {
        String digits = cardNumberField.replaceAll("\\D", "");
        if (digits.isEmpty()) {
            return null;
        }
        if (digits.length() < 13 || digits.length() > 19) {
            return "Card number must contain 13–19 digits.";
        }
        String expDigits = expiryField.replaceAll("\\D", "");
        if (!expDigits.matches("\\d{4}")) {
            return "Expiry must be MM / YY (e.g. 08/27).";
        }
        int mm = Integer.parseInt(expDigits.substring(0, 2));
        if (mm < 1 || mm > 12) {
            return "Expiry month must be between 01 and 12.";
        }
        String cvvDigits = cvvField.replaceAll("\\D", "");
        if (!cvvDigits.matches("\\d{3}")) {
            return "CVV must be exactly 3 digits.";
        }
        return null;
    }

    private void populateCustomerProfilePanel(String initialStatusMessage) {
        if (customerProfilePanel == null || currentCustomer == null) {
            return;
        }
        customerProfilePanel.getChildren().clear();
        CustomerDTO c = currentCustomer;

        Label title = new Label("My profile");
        title.setStyle("-fx-font-size: 18px; -fx-font-weight: bold;");

        Label onFile = new Label(
                "Registered payment card (last 4 digits): " + c.getMaskedCard()
                        + (c.getCardExpiryMmYy().isEmpty() ? "" : "   ·   Expires " + c.getCardExpiryMmYy()));

        onFile.setWrapText(true);
        onFile.setMaxWidth(640);
        onFile.getStyleClass().add("employee-tour-hint");

        TextField fullNameField = new TextField(c.getFullName());
        fullNameField.setPromptText("Full name");
        Label usernameLbl = new Label(c.getUsername());
        usernameLbl.getStyleClass().add("register-field-label");
        TextField phoneField = new TextField(c.getPhone());
        phoneField.setPromptText("Phone");
        TextField emailField = new TextField(c.getEmail());
        emailField.setPromptText("Email");
        PasswordField newPasswordField = new PasswordField();
        newPasswordField.setPromptText("New password (leave blank to keep)");

        Label paymentEdit = new Label("Replace payment card");
        paymentEdit.setStyle("-fx-font-weight: bold;");
        Label paymentHint = new Label(
                "Leave blank to keep your current card on file. To change the card, enter full number, MM/YY expiry, and CVV.");
        paymentHint.setWrapText(true);
        paymentHint.setMaxWidth(640);
        paymentHint.getStyleClass().add("employee-tour-hint");

        TextField cardNumberField = new TextField();
        cardNumberField.setPromptText("Full card number (only if replacing)");
        TextField expiryField = new TextField();
        expiryField.setPromptText("MM / YY");
        PasswordField cvvField = new PasswordField();
        cvvField.setPromptText("CVV — 3 digits");

        Button saveBtn = new Button("Save changes");
        Label statusLabel = new Label(initialStatusMessage != null ? initialStatusMessage : "");
        statusLabel.setWrapText(true);
        statusLabel.setMaxWidth(640);

        saveBtn.setOnAction(e -> {
            String fn = fullNameField.getText().trim();
            String ph = phoneField.getText().trim();
            String em = emailField.getText().trim();
            if (fn.isEmpty() || em.isEmpty()) {
                statusLabel.setText("Full name and email are required.");
                return;
            }
            String cardErr = validateProfileCardReplacement(
                    cardNumberField.getText(), expiryField.getText(), cvvField.getText());
            if (cardErr != null) {
                statusLabel.setText(cardErr);
                return;
            }
            statusLabel.setText("");
            saveBtn.setDisable(true);
            new Thread(() -> {
                try {
                    FullRequest req = new FullRequest(FullRequestType.UPDATE_MY_PROFILE,
                            new UpdateCustomerProfilePayload(
                                    c.getCustomerId(),
                                    fn,
                                    ph,
                                    em,
                                    newPasswordField.getText(),
                                    cardNumberField.getText(),
                                    expiryField.getText(),
                                    cvvField.getText()));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        saveBtn.setDisable(false);
                        if (res.isSuccess() && res.getData() instanceof CustomerDTO) {
                            currentCustomer = (CustomerDTO) res.getData();
                            if (customerHomeHeaderLabel != null) {
                                customerHomeHeaderLabel.setText("Customer: " + currentCustomer.getFullName());
                            }
                            populateCustomerProfilePanel("Profile saved.");
                        } else {
                            statusLabel.setText(res.getMessage() != null ? res.getMessage() : "Update failed.");
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        saveBtn.setDisable(false);
                        statusLabel.setText("Error: " + ex.getMessage());
                    });
                }
            }).start();
        });

        Label histHint = new Label("Purchase history is under Purchase History.");
        histHint.getStyleClass().add("catalog-places-hint");

        VBox form = new VBox(12,
                title,
                onFile,
                new Separator(),
                new Label("Account details"),
                buildIconFieldRow("Full name", fullNameField, "\uD83D\uDC64"),
                new VBox(4, new Label("Username (sign-in):"), usernameLbl),
                buildIconFieldRow("Phone", phoneField, "\u260E"),
                buildIconFieldRow("Email", emailField, "\u2709"),
                buildIconFieldRow("New password", newPasswordField, "\uD83D\uDD12"),
                new Separator(),
                paymentEdit,
                paymentHint,
                buildIconFieldRow("Card number", cardNumberField, "\uD83D\uDCB3"),
                buildIconFieldRow("Expiry", expiryField, "\uD83D\uDCC5"),
                buildIconFieldRow("CVV", cvvField, "\u2731"),
                saveBtn,
                statusLabel,
                histHint
        );
        form.setPadding(new Insets(24));
        ScrollPane scroll = new ScrollPane(form);
        scroll.setFitToWidth(true);
        scroll.setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        customerProfilePanel.getChildren().add(scroll);
    }

    private VBox buildCustomerContactView() {
        ScrollPane chatScroll = new ScrollPane();
        chatScroll.setFitToWidth(true);
        chatScroll.setPrefHeight(300);
        chatScroll.setMinHeight(200);
        VBox chatVBox = new VBox(10);
        chatVBox.setPadding(new Insets(8));
        chatScroll.setContent(chatVBox);
        chatScroll.getStyleClass().add("chat-scroll");

        appendChatBubble(chatVBox, chatScroll, false,
                "Hi! I'm your GCM assistant. Ask about maps, purchases, or subscriptions—or just say hello. "
                        + "This chat is private to you and does not open a support ticket.");

        TextField chatField = new TextField();
        chatField.setPromptText("Message the assistant…");
        Button chatSendBtn = new Button("Send");
        HBox chatRow = new HBox(8, chatField, chatSendBtn);
        chatRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(chatField, Priority.ALWAYS);

        chatSendBtn.setOnAction(e -> {
            String t = chatField.getText().trim();
            if (t.isEmpty()) return;
            if (currentCustomer == null) return;
            chatField.clear();
            appendChatBubble(chatVBox, chatScroll, true, t);
            chatSendBtn.setDisable(true);
            new Thread(() -> {
                try {
                    FullRequest req = new FullRequest(FullRequestType.ASSISTANT_CHAT,
                            new SupportMessagePayload(currentCustomer.getCustomerId(), t));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        chatSendBtn.setDisable(false);
                        if (res.isSuccess() && res.getData() instanceof String) {
                            appendChatBubble(chatVBox, chatScroll, false, (String) res.getData());
                        } else {
                            appendChatBubble(chatVBox, chatScroll, false,
                                    res.getMessage() != null ? res.getMessage() : "Sorry, I couldn’t reach the server.");
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        chatSendBtn.setDisable(false);
                        appendChatBubble(chatVBox, chatScroll, false, "Error: " + ex.getMessage());
                    });
                }
            }).start();
        });

        Label chatHint = new Label("Try: “hi”, “help”, “purchase”, “subscription”. For refunds or formal complaints, "
                + "use Submit a support ticket below.");
        chatHint.setWrapText(true);
        chatHint.setMaxWidth(720);
        chatHint.getStyleClass().add("employee-tour-hint");

        TextArea messageArea = new TextArea();
        messageArea.setPromptText("Type your question or complaint for staff…");
        messageArea.setPrefRowCount(4);
        Label responseLabel = new Label();

        ListView<SupportTicketDTO> customerTicketsList = new ListView<>();
        customerTicketsList.setCellFactory(lv -> new ListCell<>() {
            @Override
            protected void updateItem(SupportTicketDTO t, boolean empty) {
                super.updateItem(t, empty);
                if (empty || t == null) {
                    setText(null);
                } else {
                    String adminPart = t.getAdminResponse() != null && !t.getAdminResponse().isEmpty()
                            ? "Response: " + truncate(t.getAdminResponse(), 60)
                            : "No response yet";
                    setText(String.format("[%s] %s → %s",
                            t.getCreatedAt(),
                            truncate(t.getMessage(), 50),
                            adminPart));
                }
            }
        });

        Button sendBtn = new Button("Submit support ticket");
        sendBtn.getStyleClass().add("primary");
        sendBtn.setOnAction(e -> {
            String msg = messageArea.getText().trim();
            if (msg.isEmpty()) {
                responseLabel.setText("Enter a message.");
                return;
            }
            if (currentCustomer == null) return;
            sendBtn.setDisable(true);
            new Thread(() -> {
                try {
                    FullRequest req = new FullRequest(FullRequestType.SEND_SUPPORT_MESSAGE,
                            new SupportMessagePayload(currentCustomer.getCustomerId(), msg));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        sendBtn.setDisable(false);
                        if (res.isSuccess() && res.getData() instanceof SupportResponseDTO) {
                            SupportResponseDTO dto = (SupportResponseDTO) res.getData();
                            responseLabel.setText(dto.getBotResponse()
                                    + (dto.isForwardedToRep() ? " (Also forwarded to a representative.)" : ""));
                            messageArea.clear();
                            loadMyTickets(customerTicketsList);
                        } else {
                            responseLabel.setText(res.getMessage() != null ? res.getMessage() : "Failed to send.");
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        sendBtn.setDisable(false);
                        responseLabel.setText("Error: " + ex.getMessage());
                    });
                }
            }).start();
        });

        VBox ticketsBox = new VBox(5,
                new Label("Your tickets (admin responses appear here):"),
                customerTicketsList);
        VBox.setVgrow(customerTicketsList, Priority.ALWAYS);
        customerTicketsList.setPrefHeight(180);
        loadMyTickets(customerTicketsList);
        customerPollTasks.add(() -> loadMyTickets(customerTicketsList));

        Separator ticketSep = new Separator();

        VBox v = new VBox(12,
                new Label("Chat with the assistant"),
                chatHint,
                chatScroll,
                chatRow,
                ticketSep,
                new Label("Submit a support ticket (creates a case for staff)"),
                messageArea,
                sendBtn,
                responseLabel,
                ticketsBox);
        v.setPadding(new Insets(16));
        return v;
    }

    private void appendChatBubble(VBox container, ScrollPane scroll, boolean fromUser, String text) {
        Label meta = new Label(fromUser ? "You" : "Assistant");
        meta.getStyleClass().add(fromUser ? "chat-meta-user" : "chat-meta-bot");
        Label body = new Label(text);
        body.setWrapText(true);
        body.setMaxWidth(440);
        body.getStyleClass().add(fromUser ? "chat-bubble-user" : "chat-bubble-bot");
        VBox bubbleCol = new VBox(2, meta, body);
        HBox row = new HBox();
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        if (fromUser) {
            row.getChildren().addAll(spacer, bubbleCol);
        } else {
            row.getChildren().addAll(bubbleCol, spacer);
        }
        container.getChildren().add(row);
        scrollToChatBottom(scroll);
    }

    private void scrollToChatBottom(ScrollPane scroll) {
        Platform.runLater(() -> scroll.setVvalue(1.0));
    }

    @SuppressWarnings("unchecked")
    private void loadMyTickets(ListView<SupportTicketDTO> listView) {
        if (currentCustomer == null) return;
        new Thread(() -> {
            try {
                FullRequest req = new FullRequest(FullRequestType.GET_MY_TICKETS, currentCustomer.getCustomerId());
                Response res = client.send(req);
                if (res.isSuccess() && res.getData() instanceof List) {
                    List<SupportTicketDTO> list = (List<SupportTicketDTO>) res.getData();
                    Platform.runLater(() -> listView.setItems(FXCollections.observableArrayList(list != null ? list : List.of())));
                }
            } catch (Exception ex) { /* ignore */ }
        }).start();
    }

    // ---- Employee login -> Employee home ----

    private void showEmployeeLoginDialog() {
        Stage loginStage = new Stage();
        loginStage.setTitle("Employee Login");
        loginStage.initModality(Modality.APPLICATION_MODAL);
        TextField emailField = new TextField();
        emailField.setPromptText("Email");
        emailField.setText("manager@gcm.com");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");
        passwordField.setText("manager1");
        Label statusLabel = new Label();
        Button loginBtn = new Button("Login");
        loginBtn.setOnAction(e -> {
            String email = emailField.getText().trim();
            String password = passwordField.getText();
            if (email.isEmpty() || password.isEmpty()) { statusLabel.setText("Enter email and password."); return; }
            loginBtn.setDisable(true);
            new Thread(() -> {
                try {
                    FullRequest req = new FullRequest(FullRequestType.LOGIN, new LoginPayload(email, password));
                    Response res = client.send(req);
                    if (res.isSuccess() && res.getData() instanceof EmployeeLoginDTO) {
                        Platform.runLater(() -> {
                            currentEmployee = (EmployeeLoginDTO) res.getData();
                            loginStage.close();
                            showEmployeeHome();
                        });
                    } else {
                        Platform.runLater(() -> { statusLabel.setText(res.getMessage() != null ? res.getMessage() : "Login failed."); loginBtn.setDisable(false); });
                    }
                } catch (Exception ex) {
                    Platform.runLater(() -> { statusLabel.setText("Connection error: " + ex.getMessage()); loginBtn.setDisable(false); });
                }
            }).start();
        });
        Button cancelBtn = new Button("Cancel");
        cancelBtn.setOnAction(e -> loginStage.close());
        Label cmHint = new Label("Demo manager: manager@gcm.com / manager1 — use Team & roles to promote staff to CONTENT_MANAGER or AGENT.");
        cmHint.setWrapText(true);
        cmHint.setStyle("-fx-font-size: 11px;");
        VBox root = new VBox(10, new Label("Employee login"), emailField, passwordField, cmHint, statusLabel, new HBox(10, loginBtn, cancelBtn));
        root.setPadding(new Insets(16));
        loginStage.setScene(new Scene(root, 400, 300));
        loginStage.show();
    }

    private void showEmployeeHome() {
        employeeSupportTicketTables.clear();

        Button logoutBtn = new Button("Logout");
        logoutBtn.setOnAction(e -> onBackToLanding.run());
        StaffRole sr = currentEmployee != null ? currentEmployee.roleEnum() : StaffRole.EMPLOYEE;
        String mail = currentEmployee != null ? currentEmployee.getEmail() : "?";
        String roleLbl = sr.name().replace('_', ' ');
        Region navGrow = new Region();
        HBox.setHgrow(navGrow, Priority.ALWAYS);
        Label srv = new Label("Server " + connectionHost + ":" + connectionPort);
        srv.setStyle("-fx-text-fill: #555;");
        HBox nav = new HBox(10, new Label(roleLbl + ": " + mail), logoutBtn, navGrow, srv);
        nav.setPadding(new Insets(10));
        mainRoot.setTop(nav);

        if (sr.isAgentOnly()) {
            TabPane tabs = new TabPane();
            tabs.getTabs().add(new Tab("Support inbox", buildEmployeeSupportContent()));
            mainRoot.setCenter(tabs);
            return;
        }

        TabPane tabs = new TabPane();
        boolean cmLayout = sr == StaffRole.CONTENT_MANAGER;
        tabs.getTabs().add(new Tab("Cities & Maps", buildEmployeeManageContent(cmLayout)));
        if (sr.canViewCustomersList()) {
            tabs.getTabs().add(new Tab("Customers", buildEmployeeCustomersContent()));
        }
        if (sr.canViewPurchasesAndActivityReports()) {
            tabs.getTabs().add(new Tab("Activity report", buildActivityReportContent()));
        }
        if (sr.canUseSupportInbox()) {
            tabs.getTabs().add(new Tab("Support", buildEmployeeSupportContent()));
        }
        if (sr.canApproveMaps()) {
            tabs.getTabs().add(new Tab("Map approvals", buildEmployeeMapApprovalsContent()));
            tabs.getTabs().add(new Tab("City approvals", buildEmployeeCityApprovalsContent()));
        }
        if (sr.canApproveCatalogPriceChange()) {
            tabs.getTabs().add(new Tab("Catalog price approvals", buildEmployeeCatalogPriceApprovalsContent()));
        }
        if (sr.canManageTeamRoles()) {
            tabs.getTabs().add(new Tab("Team & roles", buildEmployeeTeamContent()));
        }
        mainRoot.setCenter(tabs);
    }

    private VBox buildEmployeeMapApprovalsContent() {
        TableView<MapChangeRequestDTO> table = new TableView<>();
        TableColumn<MapChangeRequestDTO, Number> rid = new TableColumn<>("ID");
        rid.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getRequestId()));
        TableColumn<MapChangeRequestDTO, String> act = new TableColumn<>("Action");
        act.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getActionType()));
        TableColumn<MapChangeRequestDTO, String> city = new TableColumn<>("City");
        city.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        TableColumn<MapChangeRequestDTO, String> mt = new TableColumn<>("Site title");
        mt.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getTitle()));
        TableColumn<MapChangeRequestDTO, String> by = new TableColumn<>("Requested by");
        by.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRequestedByEmail()));
        TableColumn<MapChangeRequestDTO, String> at = new TableColumn<>("Submitted");
        at.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCreatedAt()));
        table.getColumns().addAll(rid, act, city, mt, by, at);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        Runnable refresh = () -> {
            if (currentEmployee == null) return;
            new Thread(() -> {
                try {
                    PendingMapChangesQueryPayload qq = new PendingMapChangesQueryPayload(null, currentEmployee.getUserId());
                    FullRequest req = staffReq(FullRequestType.LIST_PENDING_MAP_CHANGES, qq);
                    Response res = client.send(req);
                    @SuppressWarnings("unchecked")
                    List<MapChangeRequestDTO> list = res.isSuccess() && res.getData() instanceof List
                            ? (List<MapChangeRequestDTO>) res.getData()
                            : List.of();
                    Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(list != null ? list : List.of())));
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        };

        Button refreshBtn = new Button("Refresh list");
        refreshBtn.setOnAction(e -> refresh.run());
        Button approveBtn = new Button("Approve selected");
        Button rejectBtn = new Button("Reject selected");
        approveBtn.setOnAction(e -> reviewMapChange(table.getSelectionModel().getSelectedItem(), true, refresh));
        rejectBtn.setOnAction(e -> reviewMapChange(table.getSelectionModel().getSelectedItem(), false, refresh));

        VBox root = new VBox(12,
                new Label("Approve or reject map changes submitted by employees. Approved updates notify customers who bought that city."),
                new HBox(8, refreshBtn, approveBtn, rejectBtn),
                table);
        root.setPadding(new Insets(16));
        VBox.setVgrow(table, Priority.ALWAYS);
        refresh.run();
        return root;
    }

    private VBox buildEmployeeCityApprovalsContent() {
        TableView<CityChangeRequestDTO> table = new TableView<>();
        TableColumn<CityChangeRequestDTO, Number> rid = new TableColumn<>("ID");
        rid.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getRequestId()));
        TableColumn<CityChangeRequestDTO, String> act = new TableColumn<>("Action");
        act.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getActionType()));
        TableColumn<CityChangeRequestDTO, String> prev = new TableColumn<>("Current / target");
        prev.setCellValueFactory(c -> {
            CityChangeRequestDTO v = c.getValue();
            String s = v.getTargetCityId() != null
                    ? "#" + v.getTargetCityId() + " · " + v.getPreviousCityName()
                    : "(new city)";
            return new SimpleStringProperty(s);
        });
        TableColumn<CityChangeRequestDTO, String> proposed = new TableColumn<>("Proposed name");
        proposed.setCellValueFactory(cv -> new SimpleStringProperty(cv.getValue().getProposedCityName()));
        TableColumn<CityChangeRequestDTO, String> geo = new TableColumn<>("Coords");
        geo.setCellValueFactory(cv -> {
            CityChangeRequestDTO v = cv.getValue();
            if (v.getLatitude() != null && v.getLongitude() != null) {
                return new SimpleStringProperty(v.getLatitude() + ", " + v.getLongitude());
            }
            return new SimpleStringProperty("—");
        });
        TableColumn<CityChangeRequestDTO, String> by = new TableColumn<>("Requested by");
        by.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRequestedByEmail()));
        TableColumn<CityChangeRequestDTO, String> at = new TableColumn<>("Submitted");
        at.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCreatedAt()));
        table.getColumns().addAll(rid, act, prev, proposed, geo, by, at);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        Runnable refresh = () -> {
            if (currentEmployee == null) return;
            new Thread(() -> {
                try {
                    PendingCityChangesQueryPayload qq = new PendingCityChangesQueryPayload(currentEmployee.getUserId());
                    FullRequest req = staffReq(FullRequestType.LIST_PENDING_CITY_CHANGES, qq);
                    Response res = client.send(req);
                    @SuppressWarnings("unchecked")
                    List<CityChangeRequestDTO> list = res.isSuccess() && res.getData() instanceof List
                            ? (List<CityChangeRequestDTO>) res.getData()
                            : List.of();
                    Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(list != null ? list : List.of())));
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        };

        Button refreshBtn = new Button("Refresh list");
        refreshBtn.setOnAction(e -> refresh.run());
        Button approveBtn = new Button("Approve selected");
        Button rejectBtn = new Button("Reject selected");
        approveBtn.setOnAction(e -> reviewPendingCityChange(table.getSelectionModel().getSelectedItem(), true, refresh));
        rejectBtn.setOnAction(e -> reviewPendingCityChange(table.getSelectionModel().getSelectedItem(), false, refresh));

        VBox root = new VBox(12,
                new Label("Approve or reject new cities or city rename/coordinate edits from employees."),
                new HBox(8, refreshBtn, approveBtn, rejectBtn),
                table);
        root.setPadding(new Insets(16));
        VBox.setVgrow(table, Priority.ALWAYS);
        refresh.run();
        return root;
    }

    private void reviewPendingCityChange(CityChangeRequestDTO row, boolean approve, Runnable refreshTable) {
        if (currentEmployee == null || row == null) return;
        FullRequestType t = approve ? FullRequestType.APPROVE_CITY_CHANGE : FullRequestType.REJECT_CITY_CHANGE;
        new Thread(() -> {
            try {
                FullRequest req = staffReq(t,
                        new MapChangeReviewPayload(row.getRequestId(), currentEmployee.getUserId()));
                Response res = client.send(req);
                Platform.runLater(() -> {
                    showAlert(res.isSuccess() ? (approve ? "Approved" : "Rejected") : "Error",
                            res.getMessage() != null ? res.getMessage() : (res.isSuccess() ? "" : "Failed"));
                    if (res.isSuccess() && refreshTable != null) refreshTable.run();
                });
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Error", ex.getMessage()));
            }
        }).start();
    }

    private VBox buildEmployeeCatalogPriceApprovalsContent() {
        TableView<CityPriceChangeRequestDTO> table = new TableView<>();
        TableColumn<CityPriceChangeRequestDTO, Number> rid = new TableColumn<>("ID");
        rid.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getRequestId()));
        TableColumn<CityPriceChangeRequestDTO, String> cityCol = new TableColumn<>("City");
        cityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        TableColumn<CityPriceChangeRequestDTO, Number> curO = new TableColumn<>("Cur. one-time");
        curO.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getCurrentOneTimePrice()));
        TableColumn<CityPriceChangeRequestDTO, Number> curS = new TableColumn<>("Cur. sub");
        curS.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getCurrentSubscriptionPrice()));
        TableColumn<CityPriceChangeRequestDTO, String> newO = new TableColumn<>("Proposed one-time");
        newO.setCellValueFactory(c ->
                new SimpleStringProperty(fmtPriceProposal(c.getValue().getProposedOneTimePrice())));
        TableColumn<CityPriceChangeRequestDTO, String> newS = new TableColumn<>("Proposed sub");
        newS.setCellValueFactory(c ->
                new SimpleStringProperty(fmtPriceProposal(c.getValue().getProposedSubscriptionPrice())));
        TableColumn<CityPriceChangeRequestDTO, String> byCol = new TableColumn<>("Requested by");
        byCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRequestedByEmail()));
        TableColumn<CityPriceChangeRequestDTO, String> atCol = new TableColumn<>("Submitted");
        atCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCreatedAt()));
        table.getColumns().addAll(rid, cityCol, curO, curS, newO, newS, byCol, atCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);

        Runnable refresh = () -> {
            if (currentEmployee == null) return;
            new Thread(() -> {
                try {
                    FullRequest req = staffReq(FullRequestType.LIST_PENDING_CITY_PRICE_CHANGES, null);
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        if (res.isSuccess() && res.getData() instanceof List) {
                            @SuppressWarnings("unchecked")
                            List<CityPriceChangeRequestDTO> list = (List<CityPriceChangeRequestDTO>) res.getData();
                            table.setItems(FXCollections.observableArrayList(list != null ? list : List.of()));
                        } else {
                            table.setItems(FXCollections.observableArrayList(List.of()));
                            if (!res.isSuccess()) showAlert("Error", res.getMessage());
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        };

        Button refreshBtn = new Button("Refresh list");
        refreshBtn.setOnAction(e -> refresh.run());
        Button approveBtn = new Button("Approve selected");
        Button rejectBtn = new Button("Reject selected");
        approveBtn.setOnAction(e -> reviewCatalogPriceChange(table.getSelectionModel().getSelectedItem(), true, refresh));
        rejectBtn.setOnAction(e -> reviewCatalogPriceChange(table.getSelectionModel().getSelectedItem(), false, refresh));

        Label hint = new Label("Content managers submit catalog price changes here. Approval updates live prices "
                + "(one-time and/or subscription per city).");
        hint.setWrapText(true);

        VBox root = new VBox(12, hint, new HBox(8, refreshBtn, approveBtn, rejectBtn), table);
        root.setPadding(new Insets(16));
        VBox.setVgrow(table, Priority.ALWAYS);
        refresh.run();
        return root;
    }

    private static String fmtPriceProposal(Double d) {
        return d != null ? d.toString() : "—";
    }

    private void reviewCatalogPriceChange(CityPriceChangeRequestDTO row, boolean approve, Runnable refreshTable) {
        if (currentEmployee == null || row == null) return;
        FullRequestType t = approve ? FullRequestType.APPROVE_CITY_PRICE_CHANGE : FullRequestType.REJECT_CITY_PRICE_CHANGE;
        new Thread(() -> {
            try {
                FullRequest req = staffReq(t,
                        new CityPriceChangeReviewPayload(row.getRequestId(), currentEmployee.getUserId()));
                Response res = client.send(req);
                Platform.runLater(() -> {
                    showAlert(res.isSuccess() ? (approve ? "Approved" : "Rejected") : "Error",
                            res.getMessage() != null ? res.getMessage() : (res.isSuccess() ? "" : "Failed"));
                    if (res.isSuccess() && refreshTable != null) refreshTable.run();
                });
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Error", ex.getMessage()));
            }
        }).start();
    }

    private void reviewMapChange(MapChangeRequestDTO row, boolean approve, Runnable refreshTable) {
        if (currentEmployee == null || row == null) return;
        FullRequestType t = approve ? FullRequestType.APPROVE_MAP_CHANGE : FullRequestType.REJECT_MAP_CHANGE;
        new Thread(() -> {
            try {
                FullRequest req = staffReq(t,
                        new MapChangeReviewPayload(row.getRequestId(), currentEmployee.getUserId()));
                Response res = client.send(req);
                Platform.runLater(() -> {
                    showAlert(res.isSuccess() ? (approve ? "Approved" : "Rejected") : "Error",
                            res.getMessage() != null ? res.getMessage() : (res.isSuccess() ? "" : "Failed"));
                    if (res.isSuccess() && refreshTable != null) refreshTable.run();
                });
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Error", ex.getMessage()));
            }
        }).start();
    }

    /** Manager only: promote/demote staff roles. */
    private VBox buildEmployeeTeamContent() {
        Label hint = new Label("Use “Create new employee” to add accounts — they appear in this table. "
                + "Select a row and apply MANAGER (full access), CONTENT_MANAGER (maps + approvals), "
                + "EMPLOYEE (operations), or AGENT (support only). Cities & Maps → Users has the same create action.");
        hint.setWrapText(true);

        Button addEmployeeBtn = new Button("Create new employee…");
        addEmployeeBtn.getStyleClass().add("primary");

        TableView<StaffUserDTO> table = new TableView<>();
        TableColumn<StaffUserDTO, Number> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getUserId()));
        TableColumn<StaffUserDTO, String> mailCol = new TableColumn<>("Email");
        mailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        TableColumn<StaffUserDTO, String> roleCol = new TableColumn<>("Current role");
        roleCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getRole()));
        table.getColumns().addAll(idCol, mailCol, roleCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        table.setPlaceholder(new Label("Loading… Try Refresh list, or use Create new employee to add accounts."));

        ChoiceBox<String> rolePick = new ChoiceBox<>(FXCollections.observableArrayList(
                "EMPLOYEE", "MANAGER", "CONTENT_MANAGER", "AGENT"));

        Runnable load = () -> new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.LIST_STAFF_USERS, null);
                Response res = client.send(req);
                Platform.runLater(() -> {
                    if (res.isSuccess() && res.getData() instanceof List) {
                        @SuppressWarnings("unchecked")
                        List<StaffUserDTO> list = (List<StaffUserDTO>) res.getData();
                        table.setItems(FXCollections.observableArrayList(list != null ? list : List.of()));
                    } else if (!res.isSuccess()) {
                        showAlert("Team", res.getMessage() != null ? res.getMessage() : "Could not load staff.");
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Team", ex.getMessage()));
            }
        }).start();

        Button refreshBtn = new Button("Refresh list");
        refreshBtn.setOnAction(e -> load.run());
        addEmployeeBtn.setOnAction(e -> showCreateEmployeeDialog(load));

        Button applyBtn = new Button("Apply role to selected user");
        applyBtn.setOnAction(e -> {
            StaffUserDTO row = table.getSelectionModel().getSelectedItem();
            String nr = rolePick.getSelectionModel().getSelectedItem();
            if (row == null || nr == null) {
                showAlert("Team", "Select a table row and pick a role from the dropdown.");
                return;
            }
            applyBtn.setDisable(true);
            new Thread(() -> {
                try {
                    FullRequest req = staffReq(FullRequestType.SET_STAFF_ROLE,
                            new SetStaffRolePayload(row.getUserId(), nr));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        applyBtn.setDisable(false);
                        if (res.isSuccess()) {
                            load.run();
                            showAlert("Team", "Role updated.");
                        } else {
                            showAlert("Team", res.getMessage() != null ? res.getMessage() : "Update failed.");
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        applyBtn.setDisable(false);
                        showAlert("Team", ex.getMessage());
                    });
                }
            }).start();
        });

        Button useRowRoleBtn = new Button("Set dropdown from selected row");
        useRowRoleBtn.setOnAction(e -> {
            StaffUserDTO row = table.getSelectionModel().getSelectedItem();
            if (row == null || row.getRole() == null) return;
            String r = row.getRole().trim().toUpperCase();
            rolePick.getSelectionModel().select(r);
        });

        rolePick.getSelectionModel().select("EMPLOYEE");
        HBox topBar = new HBox(12, addEmployeeBtn, refreshBtn);
        topBar.setAlignment(Pos.CENTER_LEFT);
        HBox actions = new HBox(10, applyBtn, rolePick, useRowRoleBtn);
        actions.setAlignment(Pos.CENTER_LEFT);
        VBox root = new VBox(12, hint, topBar, table, actions);
        root.setPadding(new Insets(16));
        VBox.setVgrow(table, Priority.ALWAYS);
        table.setPrefHeight(320);
        load.run();
        return root;
    }

    private VBox buildEmployeeCustomersContent() {
        TableView<CustomerDTO> table = new TableView<>();
        TableColumn<CustomerDTO, Number> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getCustomerId()));
        idCol.setPrefWidth(60);
        TableColumn<CustomerDTO, String> nameCol = new TableColumn<>("Full name");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getFullName()));
        nameCol.setPrefWidth(140);
        TableColumn<CustomerDTO, String> userCol = new TableColumn<>("Username");
        userCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getUsername()));
        userCol.setPrefWidth(120);
        TableColumn<CustomerDTO, String> phoneCol = new TableColumn<>("Phone");
        phoneCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPhone()));
        phoneCol.setPrefWidth(120);
        TableColumn<CustomerDTO, String> emailCol = new TableColumn<>("Email");
        emailCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getEmail()));
        emailCol.setPrefWidth(160);
        TableColumn<CustomerDTO, String> cardCol = new TableColumn<>("Payment card");
        cardCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getMaskedCard()));
        cardCol.setPrefWidth(160);
        TableColumn<CustomerDTO, String> expCol = new TableColumn<>("Expiry");
        expCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCardExpiryMmYy()));
        expCol.setPrefWidth(60);
        table.getColumns().addAll(idCol, nameCol, userCol, phoneCol, emailCol, cardCol, expCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        Button refreshBtn = new Button("Refresh");
        refreshBtn.setOnAction(e -> loadAllCustomers(table));
        VBox v = new VBox(10, new Label("Registered customers (login: username + password; passwords are stored hashed)"), refreshBtn, table);
        v.setPadding(new Insets(16));
        VBox.setVgrow(table, Priority.ALWAYS);
        loadAllCustomers(table);
        return v;
    }

    @SuppressWarnings("unchecked")
    private void loadAllCustomers(TableView<CustomerDTO> table) {
        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.GET_ALL_CUSTOMERS, null);
                Response res = client.send(req);
                if (res.isSuccess() && res.getData() instanceof List) {
                    List<CustomerDTO> list = (List<CustomerDTO>) res.getData();
                    Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(list != null ? list : List.of())));
                }
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Error", ex.getMessage()));
            }
        }).start();
    }

    private VBox buildEmployeeManageContent(boolean contentManagerLayout) {
        TableColumn<CityDTO, String> nameCol = new TableColumn<>("City");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        nameCol.setPrefWidth(140);
        TableColumn<CityDTO, Number> mapsCol = new TableColumn<>("# Maps");
        mapsCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getMapsCount()));
        mapsCol.setPrefWidth(70);
        TableColumn<CityDTO, Number> priceCol = new TableColumn<>("Price");
        priceCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getOneTimePrice()));
        priceCol.setPrefWidth(80);
        cityTable.getColumns().clear();
        cityTable.getColumns().addAll(nameCol, mapsCol, priceCol);
        cityTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        searchField.setPromptText("Filter by city name...");
        searchField.setPrefWidth(280);
        searchField.setOnAction(e -> applySearchFilter());
        Button searchBtn = new Button("Search");
        searchBtn.setOnAction(e -> applySearchFilter());
        Button addCityBtn = new Button("Add city");
        addCityBtn.setOnAction(e -> showAddCityDialog());
        Button requestCityEditBtn = new Button("Rename / coordinates…");
        requestCityEditBtn.setDisable(true);
        requestCityEditBtn.setOnAction(e -> {
            CityDTO c = cityTable.getSelectionModel().getSelectedItem();
            if (c != null) showRequestCityUpdateDialog(c);
        });
        StaffRole sr = currentEmployee != null ? currentEmployee.roleEnum() : StaffRole.EMPLOYEE;
        boolean canAddCity = sr.canAddCity();
        boolean mgrInstantPrice = sr.canApproveCatalogPriceChange();
        boolean cmProposePrice = sr.canProposeCatalogPriceChange();
        addCityBtn.setVisible(canAddCity);
        addCityBtn.setManaged(canAddCity);
        Button addMapBtn = new Button("Add map (with optional pic)");
        Button changeImageBtn = new Button("Change image...");
        Button deleteMapBtn = new Button("Delete selected map");
        ListView<PoiDTO> employeePoisList = new ListView<>();
        employeePoisList.setPlaceholder(new Label("Select a map to manage places."));
        employeePoisList.setFixedCellSize(54);
        employeePoisList.prefHeightProperty().bind(
                Bindings.createDoubleBinding(() -> {
                    int n = employeePoisList.getItems() == null ? 0 : employeePoisList.getItems().size();
                    double row = employeePoisList.getFixedCellSize();
                    int rows = n > 0 ? n : 3;
                    return rows * row + 6;
                }, employeePoisList.getItems()));
        Button addPlaceBtn = new Button("Add place / restaurant...");
        Button refreshPlacesBtn = new Button("Refresh places");
        Button deletePlaceBtn = new Button("Delete selected place");
        addMapBtn.setDisable(true);
        changeImageBtn.setDisable(true);
        deleteMapBtn.setDisable(true);
        addPlaceBtn.setDisable(true);
        deletePlaceBtn.setDisable(true);
        addMapBtn.setOnAction(e -> {
            CityDTO c = cityTable.getSelectionModel().getSelectedItem();
            if (c != null) showAddMapDialog(c.getCityId());
        });
        changeImageBtn.setOnAction(e -> {
            MapWithImageDTO m = mapsList.getSelectionModel().getSelectedItem();
            if (m == null) return;
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif"));
            java.io.File f = fc.showOpenDialog(mainStage);
            if (f == null) return;
            new Thread(() -> {
                try {
                    Path targetDir = Paths.get(MAP_IMAGES_DIR);
                    Files.createDirectories(targetDir);
                    String ext = "";
                    int i = f.getName().lastIndexOf('.');
                    if (i >= 0) ext = f.getName().substring(i);
                    Path dest = targetDir.resolve(System.currentTimeMillis() + ext);
                    Files.copy(f.toPath(), dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
                    if (currentEmployee == null || currentEmployee.getUserId() <= 0) {
                        Platform.runLater(() -> showAlert("Login", "Sign in as an employee."));
                        return;
                    }
                    MapWithImageDTO updated = new MapWithImageDTO(m.getMapId(), m.getTitle(), m.getShortDescription(),
                            dest.toAbsolutePath().toString(), currentEmployee.getUserId());
                    FullRequest req = staffReq(FullRequestType.UPDATE_MAP_IMAGE, updated);
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        if (res.isSuccess()) {
                            showAlert("Updated", res.getMessage() != null ? res.getMessage() : "Image updated.");
                            CityDTO sel = cityTable.getSelectionModel().getSelectedItem();
                            if (sel != null) loadMapsForCity(sel.getCityId());
                        } else {
                            showAlert("Error", res.getMessage() != null ? res.getMessage() : "Update failed.");
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        });
        deleteMapBtn.setOnAction(e -> {
            MapWithImageDTO m = mapsList.getSelectionModel().getSelectedItem();
            if (m == null) return;
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Delete map");
            confirm.setHeaderText("Delete this site/map?");
            confirm.setContentText("Are you sure you want to delete \"" + m.getTitle() + "\"?");
            confirm.showAndWait().ifPresent(bt -> {
                if (bt != ButtonType.OK) return;
                new Thread(() -> {
                    try {
                        if (currentEmployee == null || currentEmployee.getUserId() <= 0) {
                            Platform.runLater(() -> showAlert("Login", "Sign in as an employee."));
                            return;
                        }
                        FullRequest req = staffReq(FullRequestType.DELETE_MAP,
                                new SubmitMapDeletePayload(m.getMapId(), currentEmployee.getUserId()));
                        Response res = client.send(req);
                        Platform.runLater(() -> {
                            if (res.isSuccess()) {
                                showAlert("Deleted", res.getMessage() != null ? res.getMessage() : "Map removed.");
                                CityDTO sel = cityTable.getSelectionModel().getSelectedItem();
                                if (sel != null) loadMapsForCity(sel.getCityId());
                            } else {
                                showAlert("Error", res.getMessage() != null ? res.getMessage() : "Delete failed.");
                            }
                        });
                    } catch (Exception ex) {
                        Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                    }
                }).start();
            });
        });
        priceField.setPromptText("New one-time price");
        updatePriceBtn.setDisable(true);
        proposeCatalogPriceBtn = new Button("Propose catalog prices…");
        proposeCatalogPriceBtn.setDisable(true);
        proposeCatalogPriceBtn.setVisible(cmProposePrice);
        proposeCatalogPriceBtn.setManaged(cmProposePrice);
        proposeCatalogPriceBtn.setOnAction(e -> {
            CityDTO sel = cityTable.getSelectionModel().getSelectedItem();
            if (sel != null) showProposeCityPriceDialog(sel);
        });
        updatePriceBtn.setVisible(mgrInstantPrice);
        updatePriceBtn.setManaged(mgrInstantPrice);
        priceField.setVisible(mgrInstantPrice);
        priceField.setManaged(mgrInstantPrice);
        updatePriceBtn.setOnAction(e -> {
            CityDTO sel = cityTable.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            try {
                double newPrice = Double.parseDouble(priceField.getText().trim());
                if (newPrice <= 0) throw new NumberFormatException();
                updateCityPrice(sel.getCityId(), newPrice);
            } catch (Exception ex) {
                showAlert("Invalid price", "Enter a positive number.");
            }
        });

        TextArea employeeCityTourDescription = new TextArea();
        employeeCityTourDescription.setPromptText(
                "Visitors see this under \"Recommended tour\" when they select this city in the catalog.");
        employeeCityTourDescription.setWrapText(true);
        employeeCityTourDescription.setPrefRowCount(5);
        employeeCityTourDescription.setMaxWidth(Double.MAX_VALUE);
        employeeCityTourDescription.setDisable(true);

        Button saveCityTourBtn = new Button("Save tour description");
        saveCityTourBtn.getStyleClass().add("primary");
        saveCityTourBtn.setDisable(true);
        Label tourEditorHint = new Label(
                "Creates or updates the city’s headline tour shown to the public. "
                        + "Add ordered stops via the database tour_stop rows when ready.");
        tourEditorHint.setWrapText(true);
        tourEditorHint.setMaxWidth(720);
        tourEditorHint.getStyleClass().add("employee-tour-hint");

        saveCityTourBtn.setOnAction(e -> {
            CityDTO city = cityTable.getSelectionModel().getSelectedItem();
            if (city == null) return;
            saveCityTourBtn.setDisable(true);
            SaveTourPayload payload = new SaveTourPayload(city.getCityId(), employeeCityTourDescription.getText());
            new Thread(() -> {
                try {
                    FullRequest req = staffReq(FullRequestType.SAVE_TOUR, payload);
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        saveCityTourBtn.setDisable(false);
                        if (res.isSuccess())
                            showAlert("Saved", "Tour description saved for " + city.getCityName() + ".");
                        else
                            showAlert("Error", res.getMessage());
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> {
                        saveCityTourBtn.setDisable(false);
                        showAlert("Error", ex.getMessage());
                    });
                }
            }).start();
        });

        ImageView employeeMapImageView = new ImageView();
        employeeMapImageView.setPreserveRatio(true);
        employeeMapImageView.setFitHeight(260);
        employeeMapImageView.setFitWidth(420);
        final WebView employeeOsmWebView = new WebView();
        employeeOsmWebView.setPrefSize(420, 260);
        employeeOsmWebView.setMaxSize(420, 260);
        employeeOsmWebView.setVisible(false);
        employeeOsmWebView.setManaged(false);
        StackPane employeeMapStack = new StackPane();
        employeeMapStack.setMinSize(420, 260);
        employeeMapStack.getChildren().addAll(employeeOsmWebView, employeeMapImageView);
        Label employeeMapCaption = new Label("Select a city to see one of its map images.");
        cityTable.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (b == null) {
                lastEmployeePreviewCityId = -1;
                mapsList.getItems().clear();
                employeePoisList.getItems().clear();
                updatePriceBtn.setDisable(true);
                requestCityEditBtn.setDisable(true);
                addMapBtn.setDisable(true);
                changeImageBtn.setDisable(true);
                deleteMapBtn.setDisable(true);
                addPlaceBtn.setDisable(true);
                deletePlaceBtn.setDisable(true);
                employeeCityTourDescription.clear();
                employeeCityTourDescription.setDisable(true);
                saveCityTourBtn.setDisable(true);
                employeeOsmWebView.setVisible(false);
                employeeOsmWebView.setManaged(false);
                employeeOsmWebView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
                employeeMapImageView.setMouseTransparent(false);
                employeeMapImageView.setImage(null);
                employeeMapCaption.setText("Select a city to see one of its map images.");
                if (proposeCatalogPriceBtn != null) proposeCatalogPriceBtn.setDisable(true);
                return;
            }
            if (b.getCityId() == lastEmployeePreviewCityId) {
                return;
            }
            lastEmployeePreviewCityId = b.getCityId();
            updatePriceBtn.setDisable(!mgrInstantPrice);
            if (proposeCatalogPriceBtn != null) {
                proposeCatalogPriceBtn.setDisable(!cmProposePrice);
            }
            requestCityEditBtn.setDisable(false);
            addMapBtn.setDisable(false);
            changeImageBtn.setDisable(mapsList.getSelectionModel().getSelectedItem() == null);
            deleteMapBtn.setDisable(mapsList.getSelectionModel().getSelectedItem() == null);
            saveCityTourBtn.setDisable(false);
            loadMapsForCity(b.getCityId());
            showCityOsmOrStaticByCityId(b.getCityId(), b.getCityName(), employeeOsmWebView, employeeMapImageView,
                    employeeMapCaption, 420, 260);
            loadEmployeeCityTourDraft(b.getCityId(), employeeCityTourDescription);
        });
        mapsList.setCellFactory(lv -> new ListCell<>() {
            private final ImageView thumb = new ImageView();
            private final Label label = new Label();
            { thumb.setFitWidth(48); thumb.setFitHeight(48); thumb.setPreserveRatio(true); }
            @Override
            protected void updateItem(MapWithImageDTO m, boolean empty) {
                super.updateItem(m, empty);
                if (empty || m == null) { setGraphic(null); setText(null); } else {
                    if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                        try { thumb.setImage(new Image(Paths.get(m.getImagePath()).toUri().toString(), 48, 48, true, true)); } catch (Exception e) { thumb.setImage(null); }
                    } else thumb.setImage(null);
                    label.setText(m.getTitle() + "\n" + (m.getShortDescription() != null ? m.getShortDescription() : ""));
                    setGraphic(new HBox(8, thumb, label));
                }
            }
        });
        mapsList.getSelectionModel().selectedItemProperty().addListener((o, a, m) -> {
            boolean none = (m == null);
            deleteMapBtn.setDisable(none);
            changeImageBtn.setDisable(none);
            addPlaceBtn.setDisable(none);
            deletePlaceBtn.setDisable(true);
            employeePoisList.getItems().clear();
            CityDTO empCity = cityTable.getSelectionModel().getSelectedItem();
            if (!none && empCity != null) {
                loadEmployeePoisList(employeePoisList, m.getMapId());
                if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                    try {
                        employeeOsmWebView.setVisible(false);
                        employeeOsmWebView.setManaged(false);
                        employeeOsmWebView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
                        employeeMapImageView.setMouseTransparent(false);
                        employeeMapImageView.setImage(new Image(Paths.get(m.getImagePath()).toUri().toString(), 420, 260, true, true));
                        employeeMapCaption.setText(m.getTitle());
                    } catch (Exception ignored) {
                        showCityOsmOrStaticByCityId(empCity.getCityId(), empCity.getCityName(), employeeOsmWebView,
                                employeeMapImageView, employeeMapCaption, 420, 260);
                    }
                } else {
                    employeeMapImageView.setImage(null);
                    employeeMapImageView.setMouseTransparent(true);
                    showCityOsmOrStaticByCityId(empCity.getCityId(), empCity.getCityName(), employeeOsmWebView,
                            employeeMapImageView, employeeMapCaption, 420, 260);
                }
            } else if (empCity != null) {
                showCityOsmOrStaticByCityId(empCity.getCityId(), empCity.getCityName(), employeeOsmWebView,
                        employeeMapImageView, employeeMapCaption, 420, 260);
            }
        });
        employeePoisList.getSelectionModel().selectedItemProperty().addListener((o, prev, poi) ->
                deletePlaceBtn.setDisable(poi == null));
        addPlaceBtn.setOnAction(e -> {
            MapWithImageDTO sel = mapsList.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            showAddPoiEmployeeDialog(sel, () -> loadEmployeePoisList(employeePoisList, sel.getMapId()));
        });
        refreshPlacesBtn.setOnAction(e -> {
            MapWithImageDTO sel = mapsList.getSelectionModel().getSelectedItem();
            if (sel != null) loadEmployeePoisList(employeePoisList, sel.getMapId());
        });
        deletePlaceBtn.setOnAction(e -> {
            PoiDTO sel = employeePoisList.getSelectionModel().getSelectedItem();
            MapWithImageDTO map = mapsList.getSelectionModel().getSelectedItem();
            if (sel == null || map == null) return;
            Alert confirm = new Alert(Alert.AlertType.CONFIRMATION);
            confirm.setTitle("Delete place");
            confirm.setHeaderText("Remove “" + sel.getName() + "”?");
            confirm.setContentText("This cannot be undone.");
            confirm.showAndWait().ifPresent(bt -> {
                if (bt != ButtonType.OK) return;
                new Thread(() -> {
                    try {
                        FullRequest req = staffReq(FullRequestType.DELETE_POI, sel.getPoiId());
                        Response res = client.send(req);
                        Platform.runLater(() -> {
                            if (res.isSuccess()) loadEmployeePoisList(employeePoisList, map.getMapId());
                            else showAlert("Error", res.getMessage());
                        });
                    } catch (Exception ex) {
                        Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                    }
                }).start();
            });
        });
        employeePoisList.setCellFactory(lv -> new ListCell<>() {
            private final Label t = new Label();
            private final Label s = new Label();
            private final VBox box = new VBox(2, t, s);

            {
                t.getStyleClass().add("employee-place-row-title");
                s.getStyleClass().add("employee-place-row-sub");
                s.setWrapText(true);
                setPadding(new Insets(6, 10, 6, 10));
            }

            @Override
            protected void updateItem(PoiDTO p, boolean empty) {
                super.updateItem(p, empty);
                if (empty || p == null) {
                    setGraphic(null);
                } else {
                    t.setText(p.getName());
                    s.setText((p.getCategory().isEmpty() ? "Place" : p.getCategory())
                            + (p.getDescription().isEmpty() ? "" : " — " + p.getDescription()));
                    setGraphic(box);
                }
            }
        });
        MenuBar menuBar = null;
        if (!contentManagerLayout && sr.canAddEmployeeAccount()) {
            MenuItem addEmployeeItem = new MenuItem("Add employee...");
            addEmployeeItem.setOnAction(e -> showAddEmployeeDialog());
            Menu userMenu = new Menu("Users");
            userMenu.getItems().add(addEmployeeItem);
            menuBar = new MenuBar(userMenu);
        }
        HBox searchBar = new HBox(10, new Label("Search:"), searchField, searchBtn, addCityBtn, requestCityEditBtn);
        searchBar.setAlignment(Pos.CENTER_LEFT);
        searchBar.setPadding(new Insets(6));
        VBox left = new VBox(10, new Label("Cities"), cityTable);
        left.setPadding(new Insets(10));
        left.setPrefWidth(360);
        cityTable.setPrefHeight(260);
        Separator placesSep = new Separator();
        Label placesManageLabel = new Label("Places & dining (selected site)");
        placesManageLabel.setStyle("-fx-font-weight: bold;");
        HBox placeActions = new HBox(8, addPlaceBtn, refreshPlacesBtn, deletePlaceBtn);
        placeActions.setAlignment(Pos.CENTER_LEFT);
        VBox right = new VBox(12,
                new Label("Maps (selected city)"),
                new HBox(8, addMapBtn, changeImageBtn, deleteMapBtn),
                mapsList,
                placesSep,
                placesManageLabel,
                placeActions,
                employeePoisList);
        right.setPadding(new Insets(10));
        right.setPrefWidth(440);
        Separator bottomTourSep = new Separator();
        Label tourEditorTitle = new Label("Recommended tour (public catalog)");
        tourEditorTitle.setStyle("-fx-font-weight: bold;");
        VBox tourEditorBox = new VBox(8, tourEditorTitle, tourEditorHint, employeeCityTourDescription, saveCityTourBtn);
        tourEditorBox.setPadding(new Insets(0));
        String catalogPriceHintTxt = "";
        if (cmProposePrice) {
            catalogPriceHintTxt = mgrInstantPrice
                    ? "One-time prices can go live immediately with the fields above. For subscription pricing (alone or combined), submit a proposal and approve it in Catalog price approvals."
                    : "Submit catalog price proposals below; a manager must approve them before customers see the new prices.";
        }
        Label cmCatalogPriceHint = new Label(catalogPriceHintTxt);
        cmCatalogPriceHint.setWrapText(true);
        cmCatalogPriceHint.setMaxWidth(640);
        cmCatalogPriceHint.getStyleClass().add("employee-tour-hint");
        cmCatalogPriceHint.setVisible(cmProposePrice);
        cmCatalogPriceHint.setManaged(cmProposePrice);
        HBox priceRow = new HBox(10, new Label("One-time (manager, immediate):"), priceField, updatePriceBtn);
        priceRow.setAlignment(Pos.CENTER_LEFT);
        priceRow.setVisible(mgrInstantPrice);
        priceRow.setManaged(mgrInstantPrice);
        VBox priceBlock = new VBox(10, cmCatalogPriceHint, proposeCatalogPriceBtn, priceRow);
        VBox bottom = new VBox(16, bottomTourSep, tourEditorBox, priceBlock);
        bottom.setPadding(new Insets(10, 10, 16, 10));
        BorderPane content = new BorderPane();
        if (menuBar != null) {
            content.setTop(new VBox(menuBar, searchBar));
        } else {
            content.setTop(new VBox(searchBar));
        }
        content.setLeft(left);
        content.setCenter(right);
        content.setRight(new VBox(10, new Label("Map (selected city / site):"), employeeMapCaption, employeeMapStack));
        content.setBottom(bottom);
        loadCities();
        ScrollPane manageScroll = new ScrollPane(content);
        manageScroll.setFitToWidth(true);
        manageScroll.getStyleClass().add("catalog-page-scroll");
        content.prefWidthProperty().bind(Bindings.createDoubleBinding(
                () -> Math.max(520, manageScroll.getViewportBounds().getWidth() - 12),
                manageScroll.viewportBoundsProperty()));
        VBox manageRoot = new VBox(manageScroll);
        VBox.setVgrow(manageScroll, Priority.ALWAYS);
        return manageRoot;
    }

    private VBox buildActivityReportContent() {
        TableView<PurchaseWithCustomerDTO> purchasesTable = new TableView<>();
        TableColumn<PurchaseWithCustomerDTO, String> custCol = new TableColumn<>("Customer");
        custCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCustomerName()));
        TableColumn<PurchaseWithCustomerDTO, String> cityCol = new TableColumn<>("City");
        cityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        TableColumn<PurchaseWithCustomerDTO, String> typeCol = new TableColumn<>("Type");
        typeCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPurchaseType()));
        TableColumn<PurchaseWithCustomerDTO, Number> amountCol = new TableColumn<>("Amount");
        amountCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getAmount()));
        TableColumn<PurchaseWithCustomerDTO, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getPurchaseDate() != null ? c.getValue().getPurchaseDate().toString() : ""));
        purchasesTable.getColumns().addAll(custCol, cityCol, typeCol, amountCol, dateCol);
        purchasesTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        Button refreshPurchasesBtn = new Button("Refresh");
        refreshPurchasesBtn.setOnAction(e -> loadAllPurchases(purchasesTable));

        TableView<ActivityReportRowDTO> statsTable = new TableView<>();
        TableColumn<ActivityReportRowDTO, String> scityCol = new TableColumn<>("City");
        scityCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        TableColumn<ActivityReportRowDTO, Number> mapsCol = new TableColumn<>("Maps");
        mapsCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getMapsCount()));
        TableColumn<ActivityReportRowDTO, Number> oneCol = new TableColumn<>("One-time");
        oneCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getOneTimePurchases()));
        TableColumn<ActivityReportRowDTO, Number> subCol = new TableColumn<>("Subscriptions");
        subCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getSubscriptions()));
        TableColumn<ActivityReportRowDTO, Number> renCol = new TableColumn<>("Renewals");
        renCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getRenewals()));
        TableColumn<ActivityReportRowDTO, Number> viewCol = new TableColumn<>("Views");
        viewCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getViews()));
        TableColumn<ActivityReportRowDTO, Number> downCol = new TableColumn<>("Downloads");
        downCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getDownloads()));
        statsTable.getColumns().addAll(scityCol, mapsCol, oneCol, subCol, renCol, viewCol, downCol);
        statsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        Button refreshStatsBtn = new Button("Refresh");
        refreshStatsBtn.setOnAction(e -> loadActivityReport(statsTable));

        VBox v = new VBox(16,
                new Label("All purchases (who bought what):"),
                refreshPurchasesBtn,
                purchasesTable,
                new Label("Per-city stats (maps, one-time, subscriptions, renewals, views, downloads):"),
                refreshStatsBtn,
                statsTable
        );
        v.setPadding(new Insets(16));
        VBox.setVgrow(purchasesTable, Priority.ALWAYS);
        VBox.setVgrow(statsTable, Priority.ALWAYS);
        loadAllPurchases(purchasesTable);
        loadActivityReport(statsTable);
        return v;
    }

    @SuppressWarnings("unchecked")
    private void loadAllPurchases(TableView<PurchaseWithCustomerDTO> table) {
        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.GET_ALL_PURCHASES, null);
                Response res = client.send(req);
                if (res.isSuccess() && res.getData() instanceof List) {
                    List<PurchaseWithCustomerDTO> list = (List<PurchaseWithCustomerDTO>) res.getData();
                    Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(list != null ? list : List.of())));
                }
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Error", ex.getMessage()));
            }
        }).start();
    }

    @SuppressWarnings("unchecked")
    private void loadActivityReport(TableView<ActivityReportRowDTO> table) {
        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.GET_ACTIVITY_REPORT, null);
                Response res = client.send(req);
                if (res.isSuccess() && res.getData() instanceof List) {
                    List<ActivityReportRowDTO> list = (List<ActivityReportRowDTO>) res.getData();
                    Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(list != null ? list : List.of())));
                }
            } catch (Exception ex) {
                Platform.runLater(() -> showAlert("Error", ex.getMessage()));
            }
        }).start();
    }

    private VBox buildEmployeeSupportContent() {
        TableView<SupportTicketDTO> table = new TableView<>();
        employeeSupportTicketTables.add(table);
        StaffRole role = currentEmployee != null ? currentEmployee.roleEnum() : StaffRole.EMPLOYEE;
        boolean canRespond = role.canRespondToSupportTickets();
        TableColumn<SupportTicketDTO, Number> idCol = new TableColumn<>("ID");
        idCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getTicketId()));
        idCol.setPrefWidth(50);
        TableColumn<SupportTicketDTO, String> customerCol = new TableColumn<>("Customer");
        customerCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCustomerName()));
        customerCol.setPrefWidth(100);
        TableColumn<SupportTicketDTO, String> msgCol = new TableColumn<>("Message");
        msgCol.setCellValueFactory(c -> new SimpleStringProperty(truncate(c.getValue().getMessage(), 60)));
        msgCol.setPrefWidth(200);
        TableColumn<SupportTicketDTO, String> dateCol = new TableColumn<>("Date");
        dateCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCreatedAt() != null ? c.getValue().getCreatedAt().toString() : ""));
        TableColumn<SupportTicketDTO, String> adminCol = new TableColumn<>("Admin response");
        adminCol.setCellValueFactory(c -> new SimpleStringProperty(truncate(c.getValue().getAdminResponse(), 40)));
        adminCol.setPrefWidth(150);
        table.getColumns().addAll(idCol, customerCol, msgCol, dateCol, adminCol);
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
        Button respondBtn = new Button("Respond");
        respondBtn.setDisable(true);
        respondBtn.setVisible(canRespond);
        respondBtn.setManaged(canRespond);
        Button refreshTicketsBtn = new Button("Refresh");
        refreshTicketsBtn.setOnAction(e -> loadSupportTickets(table));
        table.getSelectionModel().selectedItemProperty().addListener((o, a, b) -> {
            if (!canRespond) {
                respondBtn.setDisable(true);
                return;
            }
            respondBtn.setDisable(b == null);
        });
        respondBtn.setOnAction(e -> {
            SupportTicketDTO sel = table.getSelectionModel().getSelectedItem();
            if (sel == null) return;
            Dialog<String> d = new Dialog<>();
            d.setTitle("Respond to ticket");
            d.setHeaderText("Your response will be visible to the customer.");
            TextArea area = new TextArea(sel.getAdminResponse() != null ? sel.getAdminResponse() : "");
            area.setPrefRowCount(4);
            area.setPromptText("Type your response...");
            d.getDialogPane().setContent(area);
            d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
            d.setResultConverter(bt -> bt == ButtonType.OK ? area.getText().trim() : null);
            d.showAndWait().ifPresent(response -> {
                if (response.isEmpty()) return;
                new Thread(() -> {
                    try {
                        FullRequest req = staffReq(FullRequestType.RESPOND_TO_TICKET, new RespondToTicketPayload(sel.getTicketId(), response));
                        Response res = client.send(req);
                        Platform.runLater(() -> {
                            if (res.isSuccess()) { showAlert("Done", "Response saved. Customer will see it in Contact support."); loadSupportTickets(table); }
                            else showAlert("Error", res.getMessage());
                        });
                    } catch (Exception ex) {
                        Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                    }
                }).start();
            });
        });
        String hintText = canRespond
                ? "Complaints and inquiries – select a ticket and click Respond so the customer sees your reply"
                : "Complaints and inquiries – read-only view for this role. Only AGENT can respond.";
        VBox v = new VBox(10, new Label(hintText), refreshTicketsBtn, table, respondBtn);
        v.setPadding(new Insets(16));
        VBox.setVgrow(table, Priority.ALWAYS);
        loadSupportTickets(table);
        return v;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    private void loadSupportTickets(TableView<SupportTicketDTO> table) {
        loadSupportTickets(table, false);
    }

    @SuppressWarnings("unchecked")
    private void loadSupportTickets(TableView<SupportTicketDTO> table, boolean silent) {
        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.GET_SUPPORT_TICKETS, null);
                Response res = client.send(req);
                if (res.isSuccess() && res.getData() instanceof List) {
                    List<SupportTicketDTO> list = (List<SupportTicketDTO>) res.getData();
                    Platform.runLater(() -> table.setItems(FXCollections.observableArrayList(list != null ? list : List.of())));
                }
            } catch (Exception ex) {
                if (!silent) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }
        }).start();
    }

    @SuppressWarnings("unchecked")
    private void loadCities() {
        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.GET_CITIES, null);
                Response res = client.send(req);
                if (!res.isSuccess()) return;
                List<CityDTO> cities = (List<CityDTO>) res.getData();
                Platform.runLater(() -> {
                    allCities = cities != null ? cities : new java.util.ArrayList<>();
                    applySearchFilter();
                });
            } catch (Exception e) { /* ignore */ }
        }).start();
    }

    private void applySearchFilter() {
        String q = searchField.getText().trim().toLowerCase();
        List<CityDTO> filtered = new java.util.ArrayList<>();
        for (CityDTO c : allCities) {
            if (q.isEmpty() || c.getCityName().toLowerCase().contains(q)) filtered.add(c);
        }
        cityTable.setItems(FXCollections.observableArrayList(filtered));
        mapsList.getItems().clear();
        priceField.clear();
        updatePriceBtn.setDisable(true);
        if (proposeCatalogPriceBtn != null) proposeCatalogPriceBtn.setDisable(true);
    }

    private void loadMapsForCityInto(int cityId, ListView<MapWithImageDTO> target, boolean slide) {
        loadMapsForCityInto(cityId, target, slide, null);
    }

    @SuppressWarnings("unchecked")
    private void loadMapsForCityInto(int cityId, ListView<MapWithImageDTO> target, boolean slide, Integer selectMapId) {
        new Thread(() -> {
            try {
                FullRequest req = mapsForCityReq(cityId);
                Response res = client.send(req);
                if (!res.isSuccess()) return;
                List<MapWithImageDTO> maps = (List<MapWithImageDTO>) res.getData();
                List<MapWithImageDTO> items = maps != null ? maps : List.of();
                Platform.runLater(() -> {
                    target.setItems(FXCollections.observableArrayList(items));
                    if (selectMapId != null) {
                        for (MapWithImageDTO m : items) {
                            if (m.getMapId() == selectMapId) {
                                target.getSelectionModel().select(m);
                                break;
                            }
                        }
                    }
                    if (slide) {
                        target.setTranslateX(60);
                        TranslateTransition t = new TranslateTransition(Duration.millis(220), target);
                        t.setFromX(60);
                        t.setToX(0);
                        t.play();
                    }
                });
            } catch (Exception e) { /* ignore */ }
        }).start();
    }

    private void loadMapsForCity(int cityId) {
        loadMapsForCityInto(cityId, mapsList, false);
    }

    private void updateCityPrice(int cityId, double newPrice) {
        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.UPDATE_CITY_PRICE, new UpdateCityPricePayload(cityId, newPrice));
                Response res = client.send(req);
                if (res.isSuccess()) Platform.runLater(() -> {
                    showAlert("Success", "One-time catalog price updated.");
                    loadCities();
                });
                else Platform.runLater(() -> showAlert("Update failed", res.getMessage()));
            } catch (Exception e) {
                Platform.runLater(() -> showAlert("Connection error", e.getMessage()));
            }
        }).start();
    }

    /** Content manager: queue one-time and/or subscription price change for manager approval. */
    private void showProposeCityPriceDialog(CityDTO city) {
        if (currentEmployee == null || city == null) {
            return;
        }
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(mainStage);
        d.initModality(Modality.APPLICATION_MODAL);
        d.setTitle("Propose catalog prices");
        d.setHeaderText(city.getCityName()
                + " — leave blank to keep the current value for one-time or subscription.");

        Label curLabel = new Label("Loading current prices…");
        curLabel.setWrapText(true);
        TextField ot = new TextField();
        ot.setPromptText("New one-time price (optional)");
        TextField sub = new TextField();
        sub.setPromptText("New subscription price (optional)");
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.add(curLabel, 0, 0, 2, 1);
        grid.addRow(1, new Label("One-time"), ot);
        grid.addRow(2, new Label("Subscription"), sub);
        d.getDialogPane().setContent(grid);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        new Thread(() -> {
            try {
                FullRequest req = staffReq(FullRequestType.GET_CITY_PRICES, city.getCityId());
                Response res = client.send(req);
                Platform.runLater(() -> {
                    if (res.isSuccess() && res.getData() instanceof double[]) {
                        double[] arr = (double[]) res.getData();
                        if (arr.length >= 2) {
                            curLabel.setText(String.format("Current catalog: one-time %.2f   ·   subscription %.2f",
                                    arr[0], arr[1]));
                        }
                    } else if (!res.isSuccess()) {
                        curLabel.setText(res.getMessage() != null ? res.getMessage() : "Could not load prices.");
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> curLabel.setText("Error: " + ex.getMessage()));
            }
        }).start();

        d.showAndWait().ifPresent(bt -> {
            if (bt != ButtonType.OK) {
                return;
            }
            String otS = ot.getText().trim();
            String subS = sub.getText().trim();
            Double newOt = null;
            Double newSub = null;
            try {
                if (!otS.isEmpty()) {
                    newOt = Double.parseDouble(otS);
                    if (newOt <= 0) {
                        throw new NumberFormatException();
                    }
                }
                if (!subS.isEmpty()) {
                    newSub = Double.parseDouble(subS);
                    if (newSub <= 0) {
                        throw new NumberFormatException();
                    }
                }
            } catch (NumberFormatException ex) {
                showAlert("Proposal", "Each entered price must be a positive number.");
                return;
            }
            if (newOt == null && newSub == null) {
                showAlert("Proposal", "Enter at least one new price (one-time or subscription).");
                return;
            }

            Double finalNewOt = newOt;
            Double finalNewSub = newSub;
            new Thread(() -> {
                try {
                    FullRequest req = staffReq(FullRequestType.PROPOSE_CITY_PRICE_CHANGE,
                            new ProposeCityPricePayload(city.getCityId(),
                                    currentEmployee.getUserId(), finalNewOt, finalNewSub));
                    Response res = client.send(req);
                    Platform.runLater(() -> showAlert(res.isSuccess() ? "Submitted" : "Rejected",
                            res.getMessage() != null ? res.getMessage()
                                    : (res.isSuccess() ? "Awaiting manager approval." : "")));
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        });
    }

    private void showAddEmployeeDialog() {
        showCreateEmployeeDialog(null);
    }

    /** Create staff row in {@code user} table (manager-only). Optionally refresh roster after success (e.g. Team tab). */
    private void showCreateEmployeeDialog(Runnable refreshStaffTable) {
        Dialog<ButtonType> d = new Dialog<>();
        d.initOwner(mainStage);
        d.initModality(Modality.APPLICATION_MODAL);
        d.setTitle("Create employee account");
        d.setHeaderText("This person uses Employee Login with the email and password below.");

        TextField emailField = new TextField();
        emailField.setPromptText("e.g. name@yourcompany.com");
        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Choose password");
        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));
        grid.add(new Label("Email"), 0, 0);
        grid.add(emailField, 1, 0);
        grid.add(new Label("Password"), 0, 1);
        grid.add(passwordField, 1, 1);
        ColumnConstraints cc = new ColumnConstraints();
        cc.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(new ColumnConstraints(), cc);

        d.getDialogPane().setContent(grid);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        Button okBtn = (Button) d.getDialogPane().lookupButton(ButtonType.OK);
        okBtn.setText("Create");
        okBtn.addEventFilter(ActionEvent.ACTION, ev -> {
            if (emailField.getText().trim().isEmpty() || passwordField.getText().isEmpty()) {
                ev.consume();
                showAlert("Create employee", "Enter both email and password.");
            }
        });

        d.showAndWait().ifPresent(bt -> {
            if (bt != ButtonType.OK) return;
            String email = emailField.getText().trim();
            String password = passwordField.getText();
            if (email.isEmpty() || password.isEmpty()) return;

            new Thread(() -> {
                try {
                    FullRequest req = staffReq(FullRequestType.ADD_EMPLOYEE, new LoginPayload(email, password));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        if (res.isSuccess()) {
                            showAlert("Done", "Employee created. They can use Employee Login with this email and password.");
                            if (refreshStaffTable != null) refreshStaffTable.run();
                        } else {
                            showAlert("Error", res.getMessage() != null ? res.getMessage() : "Could not create account.");
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        });
    }

    private void showAddCityDialog() {
        if (currentEmployee == null || currentEmployee.getUserId() <= 0) {
            showAlert("Login", "Sign in as an employee first.");
            return;
        }
        TextInputDialog d = new TextInputDialog();
        d.setTitle("Add city");
        d.setContentText("City name:");
        d.showAndWait().ifPresent(name -> {
            if (name.trim().isEmpty()) return;
            new Thread(() -> {
                try {
                    FullRequest req = staffReq(FullRequestType.ADD_CITY,
                            new AddCityPayload(name.trim(), currentEmployee.getUserId()));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        if (res.isSuccess()) {
                            String msg = res.getMessage();
                            boolean pending = msg != null && msg.contains("approval");
                            showAlert("Done", pending ? msg : "City added.");
                            loadCities();
                        } else {
                            showAlert("Error", res.getMessage());
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        });
    }

    private void showRequestCityUpdateDialog(CityDTO city) {
        if (currentEmployee == null || currentEmployee.getUserId() <= 0) {
            showAlert("Login", "Sign in as an employee first.");
            return;
        }
        Dialog<ButtonType> d = new Dialog<>();
        d.setTitle("Update city");
        d.initOwner(mainStage);
        d.initModality(Modality.APPLICATION_MODAL);
        d.setHeaderText(city.getCityName() + " — changes go live immediately for managers and content managers; employees submit for approval.");
        TextField nameField = new TextField(city.getCityName());
        nameField.setPromptText("Display name");
        TextField latField = new TextField();
        latField.setPromptText("Latitude (optional, e.g. 31.77)");
        TextField lonField = new TextField();
        lonField.setPromptText("Longitude (optional, e.g. 35.21)");
        VBox form = new VBox(10,
                new Label("City name"),
                nameField,
                new Label("Map coordinates (optional — leave blank to leave unchanged; set both):"),
                new HBox(8, latField, lonField));
        form.setPadding(new Insets(16));
        d.getDialogPane().setContent(form);
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.showAndWait().ifPresent(bt -> {
            if (bt != ButtonType.OK) return;
            String newName = nameField.getText() != null ? nameField.getText().trim() : "";
            if (newName.isEmpty()) {
                showAlert("Update city", "Name cannot be empty.");
                return;
            }
            String latS = latField.getText().trim();
            String lonS = lonField.getText().trim();
            Double lat = null;
            Double lon = null;
            try {
                if (!latS.isEmpty() || !lonS.isEmpty()) {
                    if (latS.isEmpty() || lonS.isEmpty()) {
                        showAlert("Update city", "Enter both latitude and longitude, or leave both blank.");
                        return;
                    }
                    lat = Double.parseDouble(latS);
                    lon = Double.parseDouble(lonS);
                }
            } catch (NumberFormatException nf) {
                showAlert("Update city", "Coordinates must be numbers.");
                return;
            }
            Double latFinal = lat;
            Double lonFinal = lon;
            new Thread(() -> {
                try {
                    UpdateCityPayload payload = new UpdateCityPayload(city.getCityId(), newName, latFinal, lonFinal,
                            currentEmployee.getUserId());
                    FullRequest req = staffReq(FullRequestType.UPDATE_CITY, payload);
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        if (res.isSuccess()) {
                            String msg = res.getMessage();
                            boolean pending = msg != null && msg.contains("approval");
                            showAlert("Done", pending ? msg : (msg != null ? msg : "City updated."));
                            loadCities();
                        } else {
                            showAlert("Error", res.getMessage());
                        }
                    });
                } catch (Exception ex) {
                    Platform.runLater(() -> showAlert("Error", ex.getMessage()));
                }
            }).start();
        });
    }

    private void showAddMapDialog(int cityId) {
        Dialog<String[]> d = new Dialog<>();
        d.setTitle("Add map");
        d.setHeaderText("Add a new map (optional: choose an image file)");
        TextField titleField = new TextField();
        titleField.setPromptText("Map title");
        TextArea descArea = new TextArea();
        descArea.setPromptText("Short description");
        descArea.setPrefRowCount(2);
        Label pathLabel = new Label("No image chosen");
        final String[] chosenImagePath = new String[1];
        Button chooseBtn = new Button("Choose map image...");
        chooseBtn.setOnAction(e2 -> {
            FileChooser fc = new FileChooser();
            fc.getExtensionFilters().add(new FileChooser.ExtensionFilter("Images", "*.png", "*.jpg", "*.jpeg", "*.gif"));
            java.io.File f = fc.showOpenDialog(d.getDialogPane().getScene().getWindow());
            if (f != null) {
                try {
                    Path targetDir = Paths.get(MAP_IMAGES_DIR);
                    Files.createDirectories(targetDir);
                    String ext = "";
                    int i = f.getName().lastIndexOf('.');
                    if (i >= 0) ext = f.getName().substring(i);
                    Path dest = targetDir.resolve(System.currentTimeMillis() + ext);
                    Files.copy(f.toPath(), dest);
                    chosenImagePath[0] = dest.toAbsolutePath().toString();
                    pathLabel.setText(chosenImagePath[0]);
                } catch (IOException ex) { pathLabel.setText("Copy failed: " + ex.getMessage()); }
            }
        });
        d.getDialogPane().setContent(new VBox(10, new Label("Title:"), titleField, new Label("Description:"), descArea, new Label("Map image (optional):"), new HBox(chooseBtn, pathLabel)));
        d.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        d.setResultConverter(bt -> bt == ButtonType.OK ? new String[]{titleField.getText().trim(), descArea.getText().trim(), chosenImagePath[0] != null ? chosenImagePath[0] : ""} : null);
        d.showAndWait().ifPresent(arr -> {
            if (arr[0].isEmpty()) { showAlert("Error", "Title is required."); return; }
            if (currentEmployee == null || currentEmployee.getUserId() <= 0) {
                showAlert("Login", "Sign in as an employee first.");
                return;
            }
            String imagePath = (arr.length > 2 && arr[2] != null && !arr[2].isEmpty()) ? arr[2] : null;
            new Thread(() -> {
                try {
                    FullRequest req = staffReq(FullRequestType.ADD_MAP,
                            new AddMapPayload(cityId, arr[0], arr[1], imagePath, currentEmployee.getUserId()));
                    Response res = client.send(req);
                    Platform.runLater(() -> {
                        if (res.isSuccess()) {
                            String msg = res.getMessage();
                            boolean pending = msg != null && msg.contains("approval");
                            showAlert("Done", pending ? msg : "Map saved to catalog.");
                            loadCities();
                            CityDTO sel = cityTable.getSelectionModel().getSelectedItem();
                            if (sel != null) loadMapsForCity(sel.getCityId());
                        } else showAlert("Error", res.getMessage());
                    });
                } catch (Exception ex) { Platform.runLater(() -> showAlert("Error", ex.getMessage())); }
            }).start();
        });
    }

    private void showAlert(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg == null ? "" : msg);
        a.showAndWait();
    }

    /** Bbox + marker page for a real desktop browser (JavaFX {@link WebView} usually cannot render OSM pages). */
    private static String buildOsmEmbedPageUrl(double lat, double lon) {
        double latSpan = 0.32;
        double lonSpan = 0.52;
        double minLat = Math.max(-85.0, lat - latSpan / 2.0);
        double maxLat = Math.min(85.0, lat + latSpan / 2.0);
        double minLon = Math.max(-180.0, lon - lonSpan / 2.0);
        double maxLon = Math.min(180.0, lon + lonSpan / 2.0);
        return String.format(Locale.US,
                "https://www.openstreetmap.org/export/embed.html?bbox=%f%%2C%f%%2C%f%%2C%f&layer=mapnik&marker=%f%%2C%f",
                minLon, minLat, maxLon, maxLat, lat, lon);
    }

    /**
     * One-shot PNG preview (community staticmap service). JavaFX {@link ImageView} loads this reliably;
     * {@link WebEngine#load(String)} to osm.org / embed often shows a blank white panel.
     */
    private static String buildOsmStaticRasterUrl(double lat, double lon, int width, int height) {
        int w = Math.min(1024, Math.max(1, width));
        int h = Math.min(1024, Math.max(1, height));
        return String.format(Locale.US,
                "https://staticmap.openstreetmap.de/staticmap.php?center=%.6f,%.6f&zoom=12&size=%dx%d&maptype=mapnik",
                lat, lon, w, h);
    }

    /** Hide unused {@link WebView} and show OSM-based map as a raster in {@link ImageView}. */
    private static void showOsmRasterPreview(WebView webView, ImageView imageView,
                                            double lat, double lon, double fitW, double fitH) {
        if (webView != null) {
            webView.setVisible(false);
            webView.setManaged(false);
            webView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
        }
        if (imageView == null) {
            return;
        }
        int w = (int) Math.round(fitW);
        int h = (int) Math.round(fitH);
        imageView.setFitWidth(fitW);
        imageView.setFitHeight(fitH);
        imageView.setPreserveRatio(true);
        imageView.setMouseTransparent(false);
        String url = buildOsmStaticRasterUrl(lat, lon, w, h);
        imageView.setImage(new Image(url, fitW, fitH, true, true, true));
    }

    /**
     * Catalog / buy preview: OSM-based static map image when the city row has coordinates;
     * otherwise load the first uploaded map image from the server.
     */
    private void applyOsmOrStaticCityPreview(CityCatalogDTO selected, WebView webView, ImageView imageView,
                                           Label caption, double fitW, double fitH) {
        if (selected == null) {
            return;
        }
        Double la = selected.getLatitude();
        Double lo = selected.getLongitude();
        if (la != null && lo != null) {
            caption.setText(selected.getCityName()
                    + " — OpenStreetMap preview (© OSM contributors; requires internet)");
            showOsmRasterPreview(webView, imageView, la, lo, fitW, fitH);
        } else {
            if (webView != null) {
                webView.setVisible(false);
                webView.setManaged(false);
                webView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
            }
            imageView.setMouseTransparent(false);
            loadStaticCityMapImage(selected.getCityId(), selected.getCityName(), imageView, caption);
        }
    }

    /**
     * Customer / employee views: load OSM when {@link FullRequestType#GET_CITY_COORDS} returns lat/lon;
     * otherwise same as {@link #loadStaticCityMapImage(int, String, ImageView, Label)}.
     */
    private void showCityOsmOrStaticByCityId(int cityId, String cityName, WebView webView, ImageView imageView,
                                             Label caption, int mapW, int mapH) {
        new Thread(() -> {
            try {
                FullRequest coordReq = new FullRequest(FullRequestType.GET_CITY_COORDS, cityId);
                Response coordRes = client.send(coordReq);
                double[] coords = coordRes.isSuccess() && coordRes.getData() instanceof double[]
                        ? (double[]) coordRes.getData()
                        : null;
                Platform.runLater(() -> {
                    if (coords != null && coords.length >= 2 && imageView != null) {
                        CityCatalogDTO row = new CityCatalogDTO(cityId, cityName != null ? cityName : "",
                                0, "", 0, 0, 0, 0, coords[0], coords[1]);
                        applyOsmOrStaticCityPreview(row, webView, imageView, caption, mapW, mapH);
                    } else {
                        if (webView != null) {
                            webView.setVisible(false);
                            webView.setManaged(false);
                            webView.getEngine().loadContent("<html><body bgcolor='#f0f0f0'></body></html>");
                        }
                        imageView.setMouseTransparent(false);
                        loadStaticCityMapImage(cityId, cityName, imageView, caption);
                    }
                });
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    if (webView != null) {
                        webView.setVisible(false);
                        webView.setManaged(false);
                    }
                    imageView.setMouseTransparent(false);
                    loadStaticCityMapImage(cityId, cityName, imageView, caption);
                });
            }
        }).start();
    }

    /** Load first static map image (if any) for a city and show it in the given ImageView. */
    @SuppressWarnings("unchecked")
    private void loadStaticCityMapImage(int cityId, String cityName, ImageView imageView, Label caption) {
        imageView.setImage(null);
        caption.setText("Loading map image for " + cityName + "...");
        new Thread(() -> {
            try {
                FullRequest req = mapsForCityReq(cityId);
                Response res = client.send(req);
                if (!res.isSuccess() || !(res.getData() instanceof List)) {
                    Platform.runLater(() -> caption.setText("No map image for this city."));
                    return;
                }
                List<MapWithImageDTO> maps = (List<MapWithImageDTO>) res.getData();
                MapWithImageDTO chosen = null;
                if (maps != null) {
                    for (MapWithImageDTO m : maps) {
                        if (m.getImagePath() != null && !m.getImagePath().isEmpty()) {
                            chosen = m;
                            break;
                        }
                    }
                }
                MapWithImageDTO finalChosen = chosen;
                Platform.runLater(() -> {
                    if (finalChosen == null) {
                        caption.setText("No map image for this city.");
                    } else {
                        try {
                            Image img = new Image(Paths.get(finalChosen.getImagePath()).toUri().toString());
                            imageView.setImage(img);
                            caption.setText(finalChosen.getTitle() != null && !finalChosen.getTitle().isEmpty()
                                    ? finalChosen.getTitle()
                                    : "Map of " + cityName);
                        } catch (Exception e) {
                            caption.setText("Failed to load map image.");
                        }
                    }
                });
            } catch (Exception e) {
                Platform.runLater(() -> caption.setText("Failed to load map image."));
            }
        }).start();
    }

    public static void main(String[] args) {
        Application.launch(args);
    }
}
