package g5weather;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

public final class WeatherPreferences {
    private static final Preferences PREFS = Preferences.userNodeForPackage(WeatherPreferences.class);
    private static final String SETTINGS_KEY = "weatherUnits";
    private static final String LEGACY_TEMPERATURE_UNIT_KEY = "temperatureUnit";

    // Hold the selected measurement units
    public record Settings(TemperatureUnit temperatureUnit, WindSpeedUnit windSpeedUnit, PrecipitationUnit precipitationUnit) {}

    // Load the saved measurement units
    public Settings load() {
        String saved = PREFS.get(SETTINGS_KEY, "");
        String[] units = saved.split(",", -1);

        if (units.length == 3)
            return new Settings(
                    readUnit(TemperatureUnit.class, units[0], TemperatureUnit.FAHRENHEIT),
                    readUnit(WindSpeedUnit.class, units[1], WindSpeedUnit.MPH),
                    readUnit(PrecipitationUnit.class, units[2], PrecipitationUnit.INCHES));

        // Preserve the previously saved temperature preference
        TemperatureUnit temperatureUnit = readUnit(TemperatureUnit.class, PREFS.get(LEGACY_TEMPERATURE_UNIT_KEY, ""), TemperatureUnit.FAHRENHEIT);

        return new Settings(temperatureUnit, WindSpeedUnit.MPH, PrecipitationUnit.INCHES);
    }

    // Read a saved unit or use its default
    private static <E extends Enum<E>> E readUnit(Class<E> type, String value, E defaultUnit) {
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException exception) {
            return defaultUnit;
        }
    }

    // Save the selected measurement units
    public boolean save(Settings settings) {
        try {
            PREFS.put(SETTINGS_KEY, settings.temperatureUnit().name() + "," + settings.windSpeedUnit().name() + "," + settings.precipitationUnit().name());
            PREFS.flush();
            return true;
        } catch (BackingStoreException | RuntimeException exception) {
            System.err.println("Could not save weather settings");
            return false;
        }
    }
}