package g5weather;

import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.CompletableFuture;

import java.util.Objects;
import java.util.concurrent.CompletionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.Locale;

import javafx.scene.control.Tooltip;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;

import javafx.application.Platform;
import javafx.application.HostServices;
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
import javafx.scene.control.Hyperlink;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.StageStyle;

import java.net.URL;

public class WeatherController {
    private static final DateTimeFormatter HOUR_FORMAT = DateTimeFormatter.ofPattern("h a", Locale.US);
    private static final DateTimeFormatter DAY_FORMAT = DateTimeFormatter.ofPattern("EEE", Locale.US);
    private static final String DEFAULT_BACKGROUND_GRADIENT = "linear-gradient(to top, #87ceeb 0%, #5b9bd5 100%)";

    private static final int WEATHER_UPDATE_MINUTES = 15;
    private static final int LOCATION_UPDATE_MINUTES = 60;

    private final LocationPreferences locationPreferences = new LocationPreferences();
    private final LocationManager locationManager = new LocationManager();

    private final WeatherPreferences weatherPreferences = new WeatherPreferences();
    private WeatherPreferences.Settings unitSettings;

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

    private HostServices hostServices;

    @FXML
    private Button btnLeftSearch;

    @FXML
    private StackPane spMain;

    @FXML
    private Label dashboardLocationLabel;

    @FXML
    private HBox hourlyForecast;

    @FXML
    private HBox weeklyForecast;

    @FXML
    private HBox hourlyPrecipitationFirstRow;

    @FXML
    private HBox hourlyPrecipitationSecondRow;

    @FXML
    private Label currentPrecipitationLabel;

    @FXML
    private Label dailyPrecipitationLabel;

    @FXML
    private Label precipitationWindLabel;

    @FXML
    private Label uvIndexLabel;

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
    private Button btnSettings;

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
    private Hyperlink lnkWeatherSource;

    @FXML
    private void initialize() {
        dashboardLocationLabel.setText("");
        weatherTabs.selectedToggleProperty().addListener((observable, oldToggle, selectedToggle) -> {
            if (selectedToggle == null && oldToggle != null) {
                weatherTabs.selectToggle(oldToggle);
                return;
            }
            showOverview(selectedToggle);
        });
        showOverview(weatherTabs.getSelectedToggle());

        // Load the saved measurement units
        unitSettings = weatherPreferences.load();
        cmbUnit.setValue(unitSettings.temperatureUnit().getSymbol());
        cmbUnit.valueProperty().addListener((observable, previous, selected) -> changeTemperatureUnit(selected));

        clearWeather();
    }

    // Change the temperature unit using the main window shortcut
    private void changeTemperatureUnit(String selected) {
        if (selected == null)
            return;

        TemperatureUnit temperatureUnit = TemperatureUnit.fromSymbol(selected);
        if (temperatureUnit == unitSettings.temperatureUnit())
            return;

        WeatherPreferences.Settings next = new WeatherPreferences.Settings(temperatureUnit, unitSettings.windSpeedUnit(), unitSettings.precipitationUnit());

        if (!saveUnitSettings(next)) {
            cmbUnit.setValue(unitSettings.temperatureUnit().getSymbol());
            cmbUnit.setTooltip(new Tooltip("Could not save temperature unit"));
        }
    }

    // Save and apply the selected measurement units
    private boolean saveUnitSettings(WeatherPreferences.Settings next) {
        if (!weatherPreferences.save(next))
            return false;

        unitSettings = next;
        cmbUnit.setValue(unitSettings.temperatureUnit().getSymbol());
        cmbUnit.setTooltip(null);

        if (latestWeather != null)
            updateUnitDisplays(latestWeather);

        return true;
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
        spContent.setVisible(latestWeather != null || showAbout);
    }

    // Clear the displayed weather
    private void clearWeather() {
        latestWeather = null;
        spMain.setStyle("-fx-background-color: " + DEFAULT_BACKGROUND_GRADIENT + ";");
        lblLeftTemperature.setStyle("");
        lblLeftConditions.setStyle("");
        dashboardLocationLabel.setStyle("");
        lnkWeatherSource.setStyle("-fx-padding: 0; -fx-font-size: 10px; -fx-text-fill: #000000;");
        lblLeftTemperature.setText("");
        lblLeftConditions.setText("");
        humidityLabel.setText("");
        windLabel.setText("");
        hourlyForecast.getChildren().clear();
        weeklyForecast.getChildren().clear();
        hourlyPrecipitationFirstRow.getChildren().clear();
        hourlyPrecipitationSecondRow.getChildren().clear();
        currentPrecipitationLabel.setText("--");
        dailyPrecipitationLabel.setText("--");
        precipitationWindLabel.setText("--");
        uvIndexLabel.setText("--");
        imgView.setImage(null);
        spContent.setVisible(weatherTabs.getSelectedToggle() == btnTogAbout);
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

                // RQMT 3.2.1.2: Location fallback: If IP detection fails, the software will prompt for location input.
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

                WeatherData.Current current = weather.getCurrent();
                if (current.getTime() == null || current.getTemperature() == null || current.getHumidity() == null || current.getPrecipitation() == null || current.getWindSpeed() == null || current.getWeatherCode() == null)
                    throw new IOException("Current weather data incomplete");

                LocalDateTime.parse(current.getTime());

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

        // RQMT 3.1.1: Local Weather Report: software must generate local weather report, providing current weather conditions and future weather conditions for the following 7 days.
        updateOverview(latestWeather);
        updateUnitDisplays(latestWeather);
        updateWeatherIcon(latestWeather.getCurrent().getWeatherCode(), latestWeather.getCurrent().getIsDay() != null && latestWeather.getCurrent().getIsDay() == 0);
        updateBackground(latestWeather.getCurrent());
        spContent.setVisible(true);
    }

    // RQMT 3.1.2: Weather conditions: weather conditions include details such as temperature, precipitation, wind speed, etc.
    // Update all weather measurements using the selected units
    private void updateUnitDisplays(WeatherData weather) {
        windLabel.setText(UnitConverter.format(weather.getCurrent().getWindSpeed(), unitSettings.windSpeedUnit()));

        updateTemperatures(weather);
        updateWeeklyForecast(weather);
        updatePrecipitation(weather);
    }

    // RQMT 3.2.3.3: Dynamic Background: The application background color will dynamically adapt based on the time of day and precipitation conditions.
    private void updateBackground(WeatherData.Current current) {
        int weatherCode = current.getWeatherCode();
        boolean nighttime = current.getIsDay() != null && current.getIsDay() == 0;
        String gradient = switch (weatherCode) {
            // RQMT 3.2.3.3.4: White during snowy conditions.
            case 71, 73, 75, 77, 85, 86 -> "linear-gradient(to top, #e9f4f9 0%, #c5dce9 100%)";
            // RQMT 3.2.3.3.3: Gray during precipitation/storm conditions.
            case 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "linear-gradient(to top, #8b9399 0%, #5e6366 100%)";
            case 95, 96, 99 -> "linear-gradient(to bottom, #b7c9d6 0%, #8fa9bd 100%)";
            // RQMT 3.2.3.3.1: Light blue during daytime.
            // RQMT 3.2.3.3.2: Dark blue during nighttime.
            default -> nighttime
                    ? "linear-gradient(to bottom, #172a4a 0%, #355c7d 100%)"
                    : DEFAULT_BACKGROUND_GRADIENT;
        };
        spMain.setStyle("-fx-background-color: " + gradient + ";");
        boolean snowy = weatherCode == 71 || weatherCode == 73 || weatherCode == 75 || weatherCode == 77
                || weatherCode == 85 || weatherCode == 86;
        String overviewTextColor = nighttime && !snowy ? "#d3d3d3" : "#000000";
        String overviewTextStyle = "-fx-text-fill: " + overviewTextColor + ";";
        lblLeftTemperature.setStyle(overviewTextStyle);
        lblLeftConditions.setStyle(overviewTextStyle);
        dashboardLocationLabel.setStyle(overviewTextStyle);
        lnkWeatherSource.setStyle("-fx-padding: 0; -fx-font-size: 10px; " + overviewTextStyle);
    }

    private void addForecastHour(String timeText, String temperatureText, Integer weatherCode, boolean nighttime) {
        addForecastCard(hourlyForecast, timeText, temperatureText, weatherCode, nighttime);
    }

    // RQMT 3.2.3.2.2: Weekly Forecast Tab: Displays the max temp, min temp, and overall precipitation for the next 7 days.
    private void updateWeeklyForecast(WeatherData weather) {
        weeklyForecast.getChildren().clear();

        WeatherData.Daily daily = weather.getDaily();
        if (daily == null || daily.getTime() == null || daily.getMaxTemperature() == null || daily.getMinTemperature() == null)
            return;

        int days = Math.min(daily.getTime().size(), Math.min(daily.getMaxTemperature().size(), daily.getMinTemperature().size()));
        for (int day = 0; day < days; day++) {
            LocalDate date = LocalDate.parse(daily.getTime().get(day));
            Double high = daily.getMaxTemperature().get(day);
            Double low = daily.getMinTemperature().get(day);
            Double precipitation = daily.getPrecipitationSum() != null && day < daily.getPrecipitationSum().size()
                    ? daily.getPrecipitationSum().get(day)
                    : null;
            Integer weatherCode = daily.getWeatherCode() != null && day < daily.getWeatherCode().size()
                    ? daily.getWeatherCode().get(day)
                    : null;
            addWeeklyForecastCard(date.format(DAY_FORMAT), high, low, precipitation, weatherCode);
        }
    }

    // RQMT 3.2.3.2.3: Precipitation Tab: Displays information about precipitation in detail along with wind and UV.
    private void updatePrecipitation(WeatherData weather) {
        WeatherData.Current current = weather.getCurrent();
        currentPrecipitationLabel.setText(UnitConverter.format(current.getPrecipitation(), unitSettings.precipitationUnit()));
        precipitationWindLabel.setText(UnitConverter.format(current.getWindSpeed(), unitSettings.windSpeedUnit()));

        WeatherData.Daily daily = weather.getDaily();
        dailyPrecipitationLabel.setText(daily == null || daily.getPrecipitationSum() == null || daily.getPrecipitationSum().isEmpty()
                ? "--"
                : UnitConverter.format(daily.getPrecipitationSum().getFirst(), unitSettings.precipitationUnit()));

        uvIndexLabel.setText(daily == null || daily.getUvIndexMax() == null || daily.getUvIndexMax().isEmpty() || daily.getUvIndexMax().getFirst() == null
                ? "--"
                : String.format("%.0f", daily.getUvIndexMax().getFirst()));

        hourlyPrecipitationFirstRow.getChildren().clear();
        hourlyPrecipitationSecondRow.getChildren().clear();

        WeatherData.Hourly hourly = weather.getHourly();
        if (hourly == null || hourly.getTime() == null || hourly.getPrecipitation() == null)
            return;

        LocalDateTime currentHour = LocalDateTime.parse(current.getTime()).withMinute(0).withSecond(0).withNano(0);
        int hours = Math.min(hourly.getTime().size(), hourly.getPrecipitation().size());
        int displayed = 0;

        for (int hour = 0; hour < hours && displayed < 12; hour++) {
            LocalDateTime time = LocalDateTime.parse(hourly.getTime().get(hour));
            if (!time.isAfter(currentHour))
                continue;

            Double precipitation = hourly.getPrecipitation().get(hour);
            HBox row = displayed < 6 ? hourlyPrecipitationFirstRow : hourlyPrecipitationSecondRow;
            addForecastCard(row, time.format(HOUR_FORMAT), UnitConverter.format(precipitation, unitSettings.precipitationUnit()), null, false);
            displayed++;
        }
    }

    private void addWeeklyForecastCard(String day, Double high, Double low, Double precipitation, Integer weatherCode) {
        VBox card = new VBox(5);
        card.setAlignment(javafx.geometry.Pos.CENTER);
        card.setMaxWidth(Double.MAX_VALUE);
        card.setPadding(new Insets(8, 2, 8, 2));
        card.setStyle("-fx-background-color: rgba(255,255,255,0.22); -fx-background-radius: 4; -fx-border-color: rgba(25,50,74,0.22); -fx-border-radius: 4; -fx-border-width: 1;");
        HBox.setHgrow(card, Priority.ALWAYS);

        Label dayLabel = new Label(day);
        dayLabel.setStyle("-fx-font-size: 10px; -fx-text-fill: #36536b;");
        card.getChildren().add(dayLabel);

        if (weatherCode != null) {
            ImageView icon = new ImageView(weatherIcon(weatherCode, false));
            icon.setFitWidth(28);
            icon.setFitHeight(28);
            icon.setPreserveRatio(true);
            card.getChildren().add(icon);
        }

        addForecastValue(card, "Max temp", UnitConverter.format(high, unitSettings.temperatureUnit()));
        addForecastValue(card, "Min temp", UnitConverter.format(low, unitSettings.temperatureUnit()));
        addForecastValue(card, "Precip", UnitConverter.format(precipitation, unitSettings.precipitationUnit()));
        weeklyForecast.getChildren().add(card);
    }

    private static void addForecastValue(VBox card, String label, String value) {
        Label forecastValue = new Label(label + ": " + value);
        forecastValue.setStyle("-fx-font-size: 9px; -fx-text-fill: #19324a;");
        card.getChildren().add(forecastValue);
    }

    private static void addForecastCard(HBox destination, String timeText, String temperatureText, Integer weatherCode,
            boolean nighttime) {
        VBox forecastCard = new VBox(8);
        forecastCard.setAlignment(javafx.geometry.Pos.CENTER);
        forecastCard.setMaxWidth(Double.MAX_VALUE);
        forecastCard.setPadding(new Insets(8, 2, 8, 2));
        forecastCard.setStyle("-fx-background-color: rgba(255,255,255,0.22); -fx-background-radius: 4; -fx-border-color: rgba(25,50,74,0.22); -fx-border-radius: 4; -fx-border-width: 1;");
        HBox.setHgrow(forecastCard, Priority.ALWAYS);

        Label time = new Label(timeText);
        time.setStyle("-fx-font-size: 10px; -fx-text-fill: #36536b;");
        forecastCard.getChildren().add(time);
        if (weatherCode != null) {
            Image image = weatherIcon(weatherCode, nighttime);
            if (image != null) {
                ImageView icon = new ImageView(image);
                icon.setFitWidth(24);
                icon.setFitHeight(24);
                icon.setPreserveRatio(true);
                forecastCard.getChildren().add(icon);
            }
        }
        Label temperature = new Label(temperatureText);
        temperature.setStyle("-fx-font-size: 12px; -fx-font-weight: bold; -fx-text-fill: #19324a;");

        forecastCard.getChildren().add(temperature);
        destination.getChildren().add(forecastCard);
    }

    // Display the weather overview
    private void updateOverview(WeatherData weather) {
        WeatherData.Current current = weather.getCurrent();
        lblLeftConditions.setText(weatherDescription(current.getWeatherCode()));
        humidityLabel.setText(current.getHumidity() + "%");
    }

    // Display temperatures in the selected unit
    private void updateTemperatures(WeatherData weather) {
        lblLeftTemperature.setText(UnitConverter.format(weather.getCurrent().getTemperature(), unitSettings.temperatureUnit()));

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
            Integer weatherCode = hourly.getWeatherCode() != null && hour < hourly.getWeatherCode().size()
                    ? hourly.getWeatherCode().get(hour)
                    : null;
            boolean nighttime = hourly.getIsDay() != null && hour < hourly.getIsDay().size()
                    && hourly.getIsDay().get(hour) != null && hourly.getIsDay().get(hour) == 0;
            addForecastHour(time.format(HOUR_FORMAT), UnitConverter.format(temperature, unitSettings.temperatureUnit()), weatherCode, nighttime);

            displayed++;
        }
    }

    // Display the weather icon
    private void updateWeatherIcon(int code, boolean nighttime) {
        imgView.setImage(weatherIcon(code, nighttime));
    }

    private static Image weatherIcon(int code, boolean nighttime) {
        String filename = switch (code) {
            case 0 -> nighttime ? "007-night.png" : "036-sun.png";
            case 1, 2 -> nighttime ? "031-cloudy-night-1.png" : "009-cloudy-day.png";
            case 3 -> nighttime ? "027-cloudy-night.png" : "018-cloudy-day-1.png";
            case 45, 48 -> nighttime ? "008-foggy-night.png" : "005-foggy-day.png";
            case 51, 53, 55, 56, 57, 61, 63, 65, 66, 67, 80, 81, 82 -> "003-rain.png";
            case 71, 73, 75, 77, 85, 86 -> "019-snowing.png";
            case 95, 96, 99 -> "028-storm.png";
            default -> "";
        };

        URL resource = filename.isBlank() ? null : WeatherController.class.getResource("images/" + filename);
        return resource == null ? null : new Image(resource.toExternalForm());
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

    // Open the settings window
    @FXML
    private void openSettingsView() {
        try {
            FXMLLoader loader = new FXMLLoader(getClass().getResource("settings-view.fxml"));

            Stage dialog = new Stage(StageStyle.UTILITY);
            dialog.setTitle("Settings");
            dialog.setScene(new Scene(loader.load()));

            SettingsController settingsController = loader.getController();
            settingsController.setInitialSettings(unitSettings);
            settingsController.setOnSettingsSaved(this::saveUnitSettings);

            dialog.initOwner(btnSettings.getScene().getWindow());
            dialog.initModality(Modality.WINDOW_MODAL);
            dialog.setResizable(false);
            btnSettings.setTooltip(null);
            dialog.showAndWait();
        } catch (IOException exception) {
            btnSettings.setTooltip(new Tooltip("Could not open settings window"));
            exception.printStackTrace();
        }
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

    // Set the application host services
    public void setHostServices(HostServices hostServices) {
        this.hostServices = hostServices;
    }

    // Open the weather data source website
    @FXML
    private void openWeatherSource() {
        if (hostServices != null)
            hostServices.showDocument("https://open-meteo.com/");
    }

    // Open the weather data license
    @FXML
    private void openWeatherLicense() {
        if (hostServices != null)
            hostServices.showDocument("https://creativecommons.org/licenses/by/4.0/");
    }
}
