package g5weather;

import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.io.IOException;

public class WeatherController {
    @FXML
    private Button btnLeftSearch;

    @FXML
    private void openLocationView() throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("location-view.fxml"));

        Stage dialog = new Stage();
        dialog.setTitle("Choose Location");
        dialog.setScene(new Scene(loader.load()));
        dialog.initOwner(btnLeftSearch.getScene().getWindow());
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setResizable(false);
        dialog.setOnShown(event -> dialog.getScene().lookup("#btnSearch").requestFocus());
        dialog.showAndWait();
    }
}
