package client.ui;

import client.SimpleClient;
import common.dto.CityDTO;
import common.dto.MapDTO;
import common.protocol.*;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.beans.property.SimpleDoubleProperty;
import javafx.beans.property.SimpleIntegerProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.List;

public class Main extends Application {

    private SimpleClient client;

    private String serverHost = System.getProperty("server.host", "localhost");
    private int serverPort;

    // --- Main UI controls ---
    private final TableView<CityDTO> cityTable = new TableView<>();
    private final ListView<String> mapsList = new ListView<>();
    private final TextField priceField = new TextField();
    private final Button updatePriceBtn = new Button("Update Price");

    // Keep a reference so we can show it only after login
    private Stage mainStage;

    @Override
    public void start(Stage stage) {
        // Parse server host/port
        try {
            serverPort = Integer.parseInt(System.getProperty("server.port", "55555"));
        } catch (NumberFormatException e) {
            serverPort = 55555;
        }

        for (String raw : getParameters().getRaw()) {
            if (raw.startsWith("--host=")) {
                serverHost = raw.substring("--host=".length()).trim();
            } else if (raw.startsWith("--port=")) {
                try {
                    serverPort = Integer.parseInt(raw.substring("--port=".length()).trim());
                } catch (NumberFormatException ignored) {}
            }
        }

        this.client = new SimpleClient(serverHost, serverPort);

        // Prepare main stage but do NOT show it yet
        this.mainStage = stage;
        configureMainStage(mainStage);

        // Show login stage first
        showLoginStage(() -> {
            // On successful login:
            mainStage.show();
            loadCities();
        });
    }

    // ------------------ LOGIN WINDOW ------------------

    private void showLoginStage(Runnable onSuccess) {
        Stage loginStage = new Stage();
        loginStage.setTitle("Login - GCM Prototype");
        loginStage.initModality(Modality.APPLICATION_MODAL); // blocks main stage
        loginStage.setResizable(false);

        TextField emailField = new TextField();
        emailField.setPromptText("Email");

        PasswordField passwordField = new PasswordField();
        passwordField.setPromptText("Password");

        Label statusLabel = new Label();
        statusLabel.setWrapText(true);

        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setVisible(false);
        spinner.setPrefSize(24, 24);

        Button loginBtn = new Button("Login");
        loginBtn.setDefaultButton(true);

        Button exitBtn = new Button("Exit");

        HBox actions = new HBox(10, loginBtn, exitBtn, spinner);
        actions.setAlignment(Pos.CENTER_RIGHT);

        VBox root = new VBox(10,
                new Label("Please login to continue"),
                emailField,
                passwordField,
                statusLabel,
                actions
        );
        root.setPadding(new Insets(16));
        root.setPrefWidth(360);

        loginBtn.setOnAction(e -> {
            String email = emailField.getText().trim();
            String password = passwordField.getText();

            if (email.isEmpty() || password.isEmpty()) {
                statusLabel.setText("Please enter both email and password.");
                return;
            }

            // UI lock
            loginBtn.setDisable(true);
            exitBtn.setDisable(true);
            emailField.setDisable(true);
            passwordField.setDisable(true);
            spinner.setVisible(true);
            statusLabel.setText("");

            doLogin(email, password,
                    () -> {
                        // success
                        loginStage.close();
                        onSuccess.run();
                    },
                    (err) -> {
                        // failure
                        statusLabel.setText(err);
                        loginBtn.setDisable(false);
                        exitBtn.setDisable(false);
                        emailField.setDisable(false);
                        passwordField.setDisable(false);
                        spinner.setVisible(false);
                    }
            );
        });

        exitBtn.setOnAction(e -> Platform.exit());

        loginStage.setScene(new Scene(root));
        loginStage.show();
    }

    private void doLogin(String email, String password, Runnable onSuccess, java.util.function.Consumer<String> onFail) {
        new Thread(() -> {
            try {
                Response res = client.send(new Request(
                        RequestType.LOGIN,
                        new LoginPayload(email, password)
                ));

                if (!res.isSuccess()) {
                    Platform.runLater(() -> onFail.accept(res.getMessage() == null ? "Login failed." : res.getMessage()));
                    return;
                }

                Platform.runLater(onSuccess);

            } catch (Exception ex) {
                Platform.runLater(() -> onFail.accept("Connection error: " + ex.getMessage()));
            }
        }).start();
    }

    // ------------------ MAIN WINDOW ------------------

    private void configureMainStage(Stage stage) {
        stage.setTitle("GCM Prototype");

        configureCityTable();
        configureActions();

        VBox left = new VBox(10, new Label("Cities"), cityTable);
        left.setPadding(new Insets(10));
        left.setPrefWidth(420);

        VBox right = new VBox(10, new Label("Maps (selected city)"), mapsList);
        right.setPadding(new Insets(10));
        right.setPrefWidth(420);

        HBox bottom = new HBox(10,
                new Label("New one-time price:"),
                priceField,
                updatePriceBtn
        );
        bottom.setPadding(new Insets(10));

        BorderPane root = new BorderPane();
        root.setLeft(left);
        root.setCenter(right);
        root.setBottom(bottom);

        stage.setScene(new Scene(root, 880, 520));
        // IMPORTANT: do not stage.show() here
    }

    private void configureCityTable() {
        TableColumn<CityDTO, String> nameCol = new TableColumn<>("City");
        nameCol.setCellValueFactory(c -> new SimpleStringProperty(c.getValue().getCityName()));
        nameCol.setPrefWidth(160);

        TableColumn<CityDTO, Number> mapsCol = new TableColumn<>("#Maps");
        mapsCol.setCellValueFactory(c -> new SimpleIntegerProperty(c.getValue().getMapsCount()));
        mapsCol.setPrefWidth(80);

        TableColumn<CityDTO, Number> priceCol = new TableColumn<>("Price");
        priceCol.setCellValueFactory(c -> new SimpleDoubleProperty(c.getValue().getOneTimePrice()));
        priceCol.setPrefWidth(100);

        cityTable.getColumns().addAll(nameCol, mapsCol, priceCol);
        cityTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY);
    }

    private void configureActions() {
        cityTable.getSelectionModel().selectedItemProperty().addListener((obs, oldV, newV) -> {
            if (newV == null) {
                mapsList.getItems().clear();
                updatePriceBtn.setDisable(true);
                return;
            }
            updatePriceBtn.setDisable(false);
            loadMapsForCity(newV.getCityId());
        });

        updatePriceBtn.setDisable(true);

        updatePriceBtn.setOnAction(e -> {
            CityDTO selected = cityTable.getSelectionModel().getSelectedItem();
            if (selected == null) return;

            String txt = priceField.getText().trim();
            double newPrice;
            try {
                newPrice = Double.parseDouble(txt);
                if (newPrice <= 0) throw new NumberFormatException();
            } catch (Exception ex) {
                showAlert("Invalid price", "Please enter a positive number.");
                return;
            }

            updateCityPrice(selected.getCityId(), newPrice);
        });
    }

    private void loadCities() {
        new Thread(() -> {
            try {
                Response res = client.send(new Request(RequestType.GET_CITIES, null));
                if (!res.isSuccess()) {
                    Platform.runLater(() -> showAlert("Server error", res.getMessage()));
                    return;
                }

                @SuppressWarnings("unchecked")
                List<CityDTO> cities = (List<CityDTO>) res.getData();

                Platform.runLater(() -> {
                    cityTable.setItems(FXCollections.observableArrayList(cities));
                    mapsList.getItems().clear();
                    priceField.clear();
                    updatePriceBtn.setDisable(true);
                });

            } catch (Exception e) {
                Platform.runLater(() -> showAlert("Connection error", e.getMessage()));
            }
        }).start();
    }

    private void loadMapsForCity(int cityId) {
        new Thread(() -> {
            try {
                Response res = client.send(new Request(RequestType.GET_CITY_MAPS, new GetCityMapsPayload(cityId)));
                if (!res.isSuccess()) {
                    Platform.runLater(() -> showAlert("Server error", res.getMessage()));
                    return;
                }

                @SuppressWarnings("unchecked")
                List<MapDTO> maps = (List<MapDTO>) res.getData();

                Platform.runLater(() -> {
                    mapsList.getItems().clear();
                    for (MapDTO m : maps) {
                        mapsList.getItems().add(m.getTitle() + " — " + m.getShortDescription());
                    }
                });

            } catch (Exception e) {
                Platform.runLater(() -> showAlert("Connection error", e.getMessage()));
            }
        }).start();
    }

    private void updateCityPrice(int cityId, double newPrice) {
        new Thread(() -> {
            try {
                Response res = client.send(new Request(
                        RequestType.UPDATE_CITY_PRICE,
                        new UpdateCityPricePayload(cityId, newPrice)
                ));

                if (!res.isSuccess()) {
                    Platform.runLater(() -> showAlert("Update failed", res.getMessage()));
                    return;
                }

                Platform.runLater(() -> showAlert("Success", "Price updated."));
                loadCities();

            } catch (Exception e) {
                Platform.runLater(() -> showAlert("Connection error", e.getMessage()));
            }
        }).start();
    }

    private void showAlert(String title, String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION);
        a.setTitle(title);
        a.setHeaderText(null);
        a.setContentText(msg == null ? "" : msg);
        a.showAndWait();
    }
}
