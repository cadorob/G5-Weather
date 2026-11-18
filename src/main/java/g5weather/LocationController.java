package g5weather;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.stage.Stage;

public class LocationController {
    @FXML
    private Button btnCancel;

    @FXML
    private Button btnDetectLocation;

    @FXML
    private Label lblLocationStatus;

    @FXML
    private ListView<LocationResult> lstLocations;

    private final LocationManager locationManager = new LocationManager();

    // Detect the current location
    @FXML
    private void detectCurrentLocation() {
        btnDetectLocation.setDisable(true);
        lstLocations.getItems().clear();
        lblLocationStatus.setText("Starting location detection...");

        // Run detection (asynchronously, without freezing the window)
        CompletableFuture.supplyAsync(() -> locationManager.detect(status -> Platform.runLater(() -> lblLocationStatus.setText(status)))).whenComplete((result, error) -> Platform.runLater(() -> {
            btnDetectLocation.setDisable(false);
            if (error != null || result == null) {
                lblLocationStatus.setText("Location detection failed");
                return;
            }
            // Show the detected location(s)
            lstLocations.getItems().setAll(result.locations());
            if (result.selectedIndex() >= 0)	// select the suggested location
                lstLocations.getSelectionModel().select(result.selectedIndex());
            lblLocationStatus.setText(result.status());
        }));
    }

    // Close location window
    @FXML
    private void cancelLocationView() {
        Stage stage = (Stage) btnCancel.getScene().getWindow();
        stage.close();
    }

    // LocationController
    private Consumer<LocationResult> onLocationSelected = location -> {};

    public void setOnLocationSelected(Consumer<LocationResult> callback) {
        onLocationSelected = callback;
    }

    @FXML
    private void saveLocation() {
        LocationResult selected = lstLocations.getSelectionModel().getSelectedItem();
        if (selected == null) {
            lblLocationStatus.setText("Select a location first.");
            return;
        }

        onLocationSelected.accept(selected);
        ((Stage) btnCancel.getScene().getWindow()).close();
    }
}
