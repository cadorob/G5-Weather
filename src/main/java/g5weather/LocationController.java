package g5weather;

import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.function.Predicate;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.stage.Stage;

public class LocationController {
    @FXML
    private Button btnCancel;

    @FXML
    private Button btnSaveLocation;

    @FXML
    private Button btnSearch;

    @FXML
    private Button btnDetectLocation;

    @FXML
    private TextField txtCitySearch;

    @FXML
    private CheckBox chkAutoUpdateLocation;

    @FXML
    private Label lblLocationStatus;

    @FXML
    private ListView<LocationResult> lstLocations;

    private LocationManager locationManager;
    private Predicate<LocationPreferences.Settings> onLocationSelected = settings -> false;
    private long lastDetectionTime;
    private boolean busy;
    private boolean closed;

    // Watch the selected location
    @FXML
    private void initialize() {
        lstLocations.getSelectionModel().selectedItemProperty().addListener((observable, previous, selected) -> updateControls());
        chkAutoUpdateLocation.setTooltip(new Tooltip("Checks your device location at startup and every hour using native services or IP lookup. Online geocoding services may receive your coordinates."));
        updateControls();
    }

    // Load the current location and settings
    public void setInitialSettings(LocationPreferences.Settings settings, LocationManager manager) {
        locationManager = manager;
        lastDetectionTime = settings.lastDetectionTime();
        chkAutoUpdateLocation.setSelected(settings.autoUpdate());

        if (settings.location() != null) {
            lstLocations.getItems().setAll(settings.location());
            lstLocations.getSelectionModel().selectFirst();
            lblLocationStatus.setText("Saved location selected");
        }

        updateControls();
    }

    public void setOnLocationSelected(Predicate<LocationPreferences.Settings> callback) {
        onLocationSelected = callback;
    }

    // Enable or disable the controls
    private void updateControls() {
        LocationResult selected = lstLocations.getSelectionModel().getSelectedItem();
        boolean manual = selected != null && selected.source().equals("Manual");

        if (manual)
            chkAutoUpdateLocation.setSelected(false);

        btnSearch.setDisable(busy);
        btnDetectLocation.setDisable(busy);
        txtCitySearch.setDisable(busy);
        lstLocations.setDisable(busy);
        btnSaveLocation.setDisable(busy || selected == null);
        chkAutoUpdateLocation.setDisable(busy || selected == null || manual);
    }

    // Prepare the list for a new lookup
    private void beginLookup(String status) {
        busy = true;
        lstLocations.getItems().clear();
        lblLocationStatus.setText(status);
        updateControls();
    }

    // Search for a city or postal code
    // RQMT 3.2.1.3: Manual Location Search: The user shall be able to search for different locations and update what location’s information is displayed based on the selected location. The default location will be automatic.
    @FXML
    private void searchLocation() {
        if (busy)
            return;

        String query = txtCitySearch.getText().strip();
        if (query.length() < 2) {
            lblLocationStatus.setText("Enter a city or postal code");
            return;
        }

        beginLookup("Searching for locations...");

        CompletableFuture.supplyAsync(() -> {
            try {
                return locationManager.search(query);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new CompletionException(exception);
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }).whenComplete((locations, error) -> Platform.runLater(() -> {
            if (closed)
                return;

            busy = false;
            lastDetectionTime = 0;

            if (error != null || locations == null) {
                lblLocationStatus.setText("Location search failed");
                updateControls();
                return;
            }

            lstLocations.getItems().setAll(locations);
            if (locations.size() == 1)
                lstLocations.getSelectionModel().selectFirst();

            lblLocationStatus.setText(locations.isEmpty() ? "No matching locations found" : locations.size() + " matching location(s)");
            updateControls();
        }));
    }

    // Detect the current location
    @FXML
    private void detectCurrentLocation() {
        if (busy)
            return;

        beginLookup("Starting location detection...");

        CompletableFuture.supplyAsync(() -> locationManager.detect(status -> Platform.runLater(() -> {
            if (!closed)
                lblLocationStatus.setText(status);
        }))).whenComplete((result, error) -> Platform.runLater(() -> {
            if (closed)
                return;

            busy = false;

            if (error != null || result == null) {
                lblLocationStatus.setText("Location detection failed");
                updateControls();
                return;
            }

            lstLocations.getItems().setAll(result.locations());
            lastDetectionTime = result.locations().isEmpty() ? 0 : System.currentTimeMillis();

            if (result.selectedIndex() >= 0)
                lstLocations.getSelectionModel().select(result.selectedIndex());

            lblLocationStatus.setText(result.status());
            updateControls();
        }));
    }

    // Save the selected location and settings
    @FXML
    private void saveLocation() {
        LocationResult selected = lstLocations.getSelectionModel().getSelectedItem();
        if (busy || selected == null) {
            lblLocationStatus.setText("Select a location first");
            return;
        }

        boolean autoUpdate = chkAutoUpdateLocation.isSelected() && !selected.source().equals("Manual");
        LocationPreferences.Settings settings = new LocationPreferences.Settings(selected, autoUpdate, lastDetectionTime);

        if (!onLocationSelected.test(settings)) {
            lblLocationStatus.setText("Could not save location settings");
            return;
        }

        cancelLocationView();
    }

    // Close the location window
    @FXML
    private void cancelLocationView() {
        ((Stage) btnCancel.getScene().getWindow()).close();
    }

    // Ignore pending results after closing
    public void dispose() {
        closed = true;
    }
}