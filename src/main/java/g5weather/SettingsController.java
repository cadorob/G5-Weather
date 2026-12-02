package g5weather;

import java.util.function.Predicate;

import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.stage.Stage;

public class SettingsController {
    @FXML
    private ComboBox<TemperatureUnit> cmbTemperatureUnit;

    @FXML
    private ComboBox<WindSpeedUnit> cmbWindSpeedUnit;

    @FXML
    private ComboBox<PrecipitationUnit> cmbPrecipitationUnit;

    @FXML
    private Label lblSettingsStatus;

    @FXML
    private Button btnCancel;

    private Predicate<WeatherPreferences.Settings> onSettingsSaved = settings -> false;

    // Populate the available measurement units
    @FXML
    private void initialize() {
        cmbTemperatureUnit.getItems().setAll(TemperatureUnit.values());
        cmbWindSpeedUnit.getItems().setAll(WindSpeedUnit.values());
        cmbPrecipitationUnit.getItems().setAll(PrecipitationUnit.values());
    }

    // Load the currently active settings
    public void setInitialSettings(WeatherPreferences.Settings settings) {
        cmbTemperatureUnit.setValue(settings.temperatureUnit());
        cmbWindSpeedUnit.setValue(settings.windSpeedUnit());
        cmbPrecipitationUnit.setValue(settings.precipitationUnit());
    }

    public void setOnSettingsSaved(Predicate<WeatherPreferences.Settings> callback) {
        onSettingsSaved = callback;
    }

    // Save the selected settings
    @FXML
    private void saveSettings() {
        TemperatureUnit temperatureUnit = cmbTemperatureUnit.getValue();
        WindSpeedUnit windSpeedUnit = cmbWindSpeedUnit.getValue();
        PrecipitationUnit precipitationUnit = cmbPrecipitationUnit.getValue();

        if (temperatureUnit == null || windSpeedUnit == null || precipitationUnit == null) {
            lblSettingsStatus.setText("Select all measurement units");
            return;
        }

        WeatherPreferences.Settings settings = new WeatherPreferences.Settings(temperatureUnit, windSpeedUnit, precipitationUnit);

        if (!onSettingsSaved.test(settings)) {
            lblSettingsStatus.setText("Could not save weather settings");
            return;
        }

        cancelSettingsView();
    }

    // Close the settings window
    @FXML
    private void cancelSettingsView() {
        ((Stage) btnCancel.getScene().getWindow()).close();
    }
}