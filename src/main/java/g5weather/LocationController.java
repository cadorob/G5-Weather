package g5weather;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.stage.Stage;

import java.util.concurrent.CompletableFuture;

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
}
