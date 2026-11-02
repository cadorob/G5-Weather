package g5weather;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.stage.Stage;

public class LocationController {
    @FXML
    private Button btnCancel;

    @FXML
    private void cancelLocationView() {
        Stage stage = (Stage) btnCancel.getScene().getWindow();
        stage.close();
    }
}
