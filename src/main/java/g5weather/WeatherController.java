package g5weather;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

public class WeatherController {
    private static final DateTimeFormatter HOUR_FORMAT = DateTimeFormatter.ofPattern("h a");

    @FXML
    private Button btnLeftSearch;

    @FXML
    private Label dashboardLocationLabel;

    @FXML
    private HBox hourlyForecast;

    @FXML
    private Label lblLeftTemperature;

    @FXML
    private Label lblLeftConditions;

    @FXML
    private Label humidityLabel;

    @FXML
    private Label windLabel;

    @FXML
    private void initialize() {
        LocalTime currentHour = LocalTime.now().withMinute(0).withSecond(0).withNano(0);

        for (int hour = 0; hour < 12; hour++) {
            addForecastHour(currentHour.plusHours(hour).format(HOUR_FORMAT), "--");
        }
    }

    private void addForecastHour(String timeText, String temperatureText) {
            VBox forecastHour = new VBox(8);
            forecastHour.setAlignment(javafx.geometry.Pos.CENTER);
            forecastHour.setMaxWidth(Double.MAX_VALUE);
            forecastHour.setPadding(new Insets(4, 2, 4, 2));
            forecastHour.setStyle("-fx-background-color: rgba(255,255,255,0.22); -fx-background-radius: 4; -fx-border-color: rgba(25,50,74,0.22); -fx-border-radius: 4; -fx-border-width: 1;");
            HBox.setHgrow(forecastHour, Priority.ALWAYS);

            Label time = new Label(timeText);
            time.setStyle("-fx-font-size: 10px; -fx-text-fill: #36536b;");

            Label temperature = new Label(temperatureText);
            temperature.setStyle("-fx-font-size: 15px; -fx-font-weight: bold; -fx-text-fill: #19324a;");

            forecastHour.getChildren().addAll(time, temperature);
            hourlyForecast.getChildren().add(forecastHour);
    }

    private void updateOverview(WeatherData weather) {
        WeatherData.Current current = weather.getCurrent();
        lblLeftConditions.setText(weatherDescription(current.getWeatherCode()));
        humidityLabel.setText(current.getHumidity() + "%");
        windLabel.setText(String.format("%.0f mph", current.getWindSpeed()));

        hourlyForecast.getChildren().clear();
        WeatherData.Hourly hourly = weather.getHourly();
        int hours = Math.min(12, Math.min(hourly.getTime().size(), hourly.getTemperature().size()));
        for (int hour = 0; hour < hours; hour++) {
            String time = LocalDateTime.parse(hourly.getTime().get(hour)).format(HOUR_FORMAT);
            String temperature = String.format("%.0f°", hourly.getTemperature().get(hour));
            addForecastHour(time, temperature);
        }
    }

    private static String weatherDescription(int code) {
        return switch (code) {
            case 0 -> "Clear sky";
            case 1, 2 -> "Partly cloudy";
            case 3 -> "Overcast";
            case 45, 48 -> "Foggy";
            case 51, 53, 55, 56, 57 -> "Drizzle";
            case 61, 63, 65, 66, 67, 80, 81, 82 -> "Rain";
            case 71, 73, 75, 77, 85, 86 -> "Snow";
            case 95, 96, 99 -> "Thunderstorm";
            default -> "Unknown conditions";
        };
    }

    @FXML
    private void openLocationView() throws IOException {
        FXMLLoader loader = new FXMLLoader(getClass().getResource("location-view.fxml"));

        Stage dialog = new Stage();
        dialog.setTitle("Choose Location");
        dialog.setScene(new Scene(loader.load()));
        LocationController locationController = loader.getController();
        // Callback for when location is selected
        locationController.setOnLocationSelected(location -> {
            dashboardLocationLabel.setText(location.displayName());
            lblLeftTemperature.setText("Loading...");

            CompletableFuture.supplyAsync(() -> {
                try {
                    return WeatherRequest.fetch(location);
                } catch (IOException | InterruptedException exception) {
                    throw new RuntimeException(exception);
                }
            }).thenAccept(weather -> Platform.runLater(() -> {
                double temperature = weather.getCurrent().getTemperature();
                lblLeftTemperature.setText(String.format("%.0f°", temperature));
                updateOverview(weather);
            })).exceptionally(error -> {
                Platform.runLater(() -> {
                    lblLeftTemperature.setText("--");
                    lblLeftConditions.setText("Weather unavailable");
                    humidityLabel.setText("--");
                    windLabel.setText("--");
                });
                return null;
            });
        });
        dialog.initOwner(btnLeftSearch.getScene().getWindow());
        dialog.initModality(Modality.WINDOW_MODAL);
        dialog.setResizable(false);
        dialog.setOnShown(event -> dialog.getScene().lookup("#btnSearch").requestFocus());
        dialog.showAndWait();
    }
}
