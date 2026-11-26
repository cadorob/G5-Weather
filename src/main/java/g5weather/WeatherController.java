package g5weather;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Toggle;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ComboBox;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.net.URL;

public class WeatherController {
    private static final DateTimeFormatter HOUR_FORMAT = DateTimeFormatter.ofPattern("h a");

    private static final int WEATHER_UPDATE_MINUTES = 15;
    private static final int LOCATION_UPDATE_MINUTES = 60;

    private final LocationPreferences locationPreferences = new LocationPreferences();
    private final LocationManager locationManager = new LocationManager();

    private final WeatherPreferences weatherPreferences = new WeatherPreferences();
    private TemperatureUnit temperatureUnit = TemperatureUnit.FAHRENHEIT;

    private LocationPreferences.Settings settings = new LocationPreferences.Settings(null, false, 0);
    private WeatherData latestWeather;

    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(runnable -> {
        Thread thread = new Thread(runnable, "G5-Weather-Scheduler");
        thread.setDaemon(true);
        return thread;
    });

    private ScheduledFuture<?> weatherTimer;
    private ScheduledFuture<?> locationTimer;

    private boolean weatherUpdating;
    private boolean locationUpdating;
    private boolean locationDialogOpen;
    private boolean stopped;

    private long weatherRevision;
    private long locationRevision;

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
    private ImageView imgView;

    @FXML
    private StackPane spContent;

    @FXML
    private ToggleGroup weatherTabs;

    @FXML
    private ToggleButton btnTogOverview;

    @FXML
    private ToggleButton btnTogWeeklyForecast;

    @FXML
    private ToggleButton btnTogPrecipitation;

    @FXML
    private ToggleButton btnTogAbout;

    @FXML
    private ComboBox<String> cmbUnit;

    @FXML
    private VBox overviewPane;

    @FXML
    private VBox weeklyForecastPane;

    @FXML
    private VBox precipitationPane;

    @FXML
    private VBox aboutPane;

    @FXML
    private void initialize() {
        dashboardLocationLabel.setText("");
        weatherTabs.selectedToggleProperty().addListener((observable, oldToggle, selectedToggle) -> showOverview(selectedToggle));
        showOverview(weatherTabs.getSelectedToggle());

        // Load the saved temperature unit
        temperatureUnit = weatherPreferences.loadTemperatureUnit();
        cmbUnit.setValue(temperatureUnit.getSymbol());
        cmbUnit.valueProperty().addListener((observable, previous, selected) -> changeTemperatureUnit(selected));

        clearWeather();
    }

    // Change and save the temperature unit
    private void changeTemperatureUnit(String selected) {
        if (selected == null)
            return;

        temperatureUnit = TemperatureUnit.fromSymbol(selected);

        boolean saved = weatherPreferences.saveTemperatureUnit(temperatureUnit);
        cmbUnit.setTooltip(saved ? null : new Tooltip("Could not save temperature unit"));

        if (latestWeather != null)
            updateTemperatures(latestWeather);
    }

    private void showOverview(Toggle selectedToggle) {
        boolean showOverview = selectedToggle == btnTogOverview;
        boolean showWeeklyForecast = selectedToggle == btnTogWeeklyForecast;
        boolean showPrecipitation = selectedToggle == btnTogPrecipitation;
        boolean showAbout = selectedToggle == btnTogAbout;

        overviewPane.setVisible(showOverview);
        overviewPane.setManaged(showOverview);
        weeklyForecastPane.setVisible(showWeeklyForecast);
        weeklyForecastPane.setManaged(showWeeklyForecast);
        precipitationPane.setVisible(showPrecipitation);
        precipitationPane.setManaged(showPrecipitation);
        aboutPane.setVisible(showAbout);
        aboutPane.setManaged(showAbout);

    }

    // Clear the displayed weather
    private void clearWeather() {
        latestWeather = null;
        lblLeftTemperature.setText("");
        lblLeftConditions.setText("");
        humidityLabel.setText("");
        windLabel.setText("");
        hourlyForecast.getChildren().clear();
        imgView.setImage(null);
        spContent.setVisible(false);
    }

    // Load the saved location at startup
    public void start() {
        applySettings(locationPreferences.load());
        scheduleLocationUpdates();

        if (settings.autoUpdate())
            checkCurrentLocation();
        else if (settings.location() == null)
            openLocationView();
    }

    // Schedule weather updates
    private void scheduleWeatherUpdates() {
        if (weatherTimer != null)
            weatherTimer.cancel(false);

        if (settings.location() != null)
            weatherTimer = scheduler.scheduleAtFixedRate(() -> Platform.runLater(this::refreshWeather), WEATHER_UPDATE_MINUTES, WEATHER_UPDATE_MINUTES, TimeUnit.MINUTES);
    }

    // Schedule location updates
    private void scheduleLocationUpdates() {
        if (locationTimer != null)
            locationTimer.cancel(false);

        if (settings.autoUpdate())
            locationTimer = scheduler.scheduleAtFixedRate(() -> Platform.runLater(this::checkCurrentLocation), LOCATION_UPDATE_MINUTES, LOCATION_UPDATE_MINUTES, TimeUnit.MINUTES);
    }

    // Apply the selected location and settings
    private void applySettings(LocationPreferences.Settings next) {
        LocationResult previous = settings.location();
        settings = next;
        locationRevision++;

        LocationResult location = settings.location();
        if (!Objects.equals(previous, location)) {
            weatherRevision++;
            weatherUpdating = false;
            clearWeather();

            dashboardLocationLabel.setText(location == null ? "" : location.displayName());
            dashboardLocationLabel.setTooltip(null);

            scheduleWeatherUpdates();
            refreshWeather();
        }
    }

    // Save the selected location
    private boolean saveSelectedLocation(LocationPreferences.Settings next) {
        if (!locationPreferences.save(next))
            return false;

        applySettings(next);
        scheduleLocationUpdates();
        return true;
    }

    // Check for a location change
    private void checkCurrentLocation() {
        if (stopped || !settings.autoUpdate() || locationUpdating || locationDialogOpen)
            return;

        locationUpdating = true;

        LocationResult previous = settings.location();
        long revision = locationRevision;

        CompletableFuture.supplyAsync(() -> locationManager.detectAutomatically(previous)).whenComplete((result, error) -> Platform.runLater(() -> {
            locationUpdating = false;

            if (stopped || revision != locationRevision || locationDialogOpen || !settings.autoUpdate())
                return;

            if (error != null || result == null || result.selectedIndex() < 0 || result.selectedIndex() >= result.locations().size()) {
                dashboardLocationLabel.setTooltip(new Tooltip(result == null ? "Automatic location check failed" : result.status()));

                if (previous == null)
                    openLocationView();

                return;
            }

            LocationResult detected = result.locations().get(result.selectedIndex());

            if (Objects.equals(previous, detected) || LocationManager.canAutomaticallyReplace(previous, detected)) {
                LocationPreferences.Settings next = new LocationPreferences.Settings(detected, true, System.currentTimeMillis());

                if (locationPreferences.save(next)) {
                    applySettings(next);
                    dashboardLocationLabel.setTooltip(new Tooltip(result.status()));
                } else
                    dashboardLocationLabel.setTooltip(new Tooltip("Could not save the updated location"));
            }
        }));
    }

    // Retrieve the weather for the selected location
    private void refreshWeather() {
        if (stopped || weatherUpdating || settings.location() == null)
            return;

        weatherUpdating = true;

        LocationResult location = settings.location();
        long revision = weatherRevision;

        if (latestWeather == null)
            lblLeftTemperature.setText("Loading...");

        CompletableFuture.supplyAsync(() -> {
            try {
                WeatherData weather = WeatherRequest.fetch(location);

                if (weather == null || weather.getCurrent() == null)
                    throw new IOException("Weather data missing");

                return weather;
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new CompletionException(exception);
            } catch (IOException exception) {
                throw new CompletionException(exception);
            }
        }).whenComplete((weather, error) -> Platform.runLater(() -> {
            if (stopped || revision != weatherRevision)
                return;

            weatherUpdating = false;

            if (error != null || weather == null) {
                if (latestWeather == null) {
                    lblLeftTemperature.setText("--");
                    lblLeftConditions.setText("Weather unavailable");
                } else
                    lblLeftConditions.setText(weatherDescription(latestWeather.getCurrent().getWeatherCode()) + " (refresh failed)");

                return;
            }

            latestWeather = weather;
            displayWeather();
        }));
    }

    // Display the latest weather
    private void displayWeather() {
        if (latestWeather == null)
            return;

        updateOverview(latestWeather);
        updateTemperatures(latestWeather);
        updateWeatherIcon(latestWeather.getCurrent().getWeatherCode());
        spContent.setVisible(true);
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

    // Display the weather overview
    private void updateOverview(WeatherData weather) {
        WeatherData.Current current = weather.getCurrent();
        lblLeftConditions.setText(weatherDescription(current.getWeatherCode()));
        humidityLabel.setText(current.getHumidity() + "%");
        windLabel.setText(String.format("%.0f mph", current.getWindSpeed()));
    }

    // Display temperatures in the selected unit
    private void updateTemperatures(WeatherData weather) {
        lblLeftTemperature.setText(TemperatureConverter.format(weather.getCurrent().getTemperature(), temperatureUnit));

        hourlyForecast.getChildren().clear();

        WeatherData.Hourly hourly = weather.getHourly();
        if (hourly == null || hourly.getTime() == null || hourly.getTemperature() == null)
            return;

        LocalDateTime currentHour = LocalDateTime.parse(weather.getCurrent().getTime()).withMinute(0).withSecond(0).withNano(0);
        int hours = Math.min(hourly.getTime().size(), hourly.getTemperature().size());
        int displayed = 0;

        // Display twelve hours starting with the current hour
        for (int hour = 0; hour < hours && displayed < 12; hour++) {
            LocalDateTime time = LocalDateTime.parse(hourly.getTime().get(hour));

            if (time.isBefore(currentHour))
                continue;

            Double temperature = hourly.getTemperature().get(hour);
            addForecastHour(time.format(HOUR_FORMAT), TemperatureConverter.format(temperature, temperatureUnit));
            displayed++;
        }
    }

    // Display the weather icon
    private void updateWeatherIcon(int code) {
        String filename = switch (code) {
            case 0 -> "036-sun.png";
            case 1, 2 -> "partly_cloudy.png";
            case 3 -> "018-cloudy-day-1.png";
            case 45, 48 -> "005-foggy-day.png";
            case 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "003-rain.png";
            case 71, 73, 75, 77, 85, 86 -> "019-snowing.png";
            case 95, 96, 99 -> "028-storm.png";
            default -> "";
        };

        URL resource = filename.isBlank() ? null : getClass().getResource("images/" + filename);
        imgView.setImage(resource == null ? null : new Image(resource.toExternalForm()));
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

    // Open the location window
    @FXML
    private void openLocationView() {
        if (locationDialogOpen)
            return;

        locationDialogOpen = true;
        locationRevision++;

        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("location-view.fxml"));

            Stage dialog = new Stage();
            dialog.setTitle("Choose Location");
            dialog.setScene(new Scene(loader.load()));

            LocationController locationController = loader.getController();
            locationController.setInitialSettings(settings, locationManager);
            locationController.setOnLocationSelected(this::saveSelectedLocation);

            dialog.initOwner(btnLeftSearch.getScene().getWindow());
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.setResizable(false);
            dialog.setOnShown(event -> dialog.getScene().lookup("#btnSearch").requestFocus());
            dialog.setOnHidden(event -> locationController.dispose());
            dialog.showAndWait();
        } catch (IOException exception) {
            lblLeftConditions.setText("Could not open location window");
            exception.printStackTrace();
        } finally {
            locationDialogOpen = false;
        }
    }

    // Stop the scheduled updates
    public void shutdown() {
        stopped = true;
        weatherRevision++;
        locationRevision++;
        scheduler.shutdownNow();
    }
}
