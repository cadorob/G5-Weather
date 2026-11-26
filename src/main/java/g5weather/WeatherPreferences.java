package g5weather;

import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

public final class WeatherPreferences {
    private static final Preferences PREFS = Preferences.userNodeForPackage(WeatherPreferences.class);
    private static final String TEMPERATURE_UNIT_KEY = "temperatureUnit";

    // Load the saved temperature unit
    public TemperatureUnit loadTemperatureUnit() {
        try {
            return TemperatureUnit.valueOf(PREFS.get(TEMPERATURE_UNIT_KEY, TemperatureUnit.FAHRENHEIT.name()));
        } catch (IllegalArgumentException exception) {
            return TemperatureUnit.FAHRENHEIT;
        }
    }

    // Save the selected temperature unit
    public boolean saveTemperatureUnit(TemperatureUnit unit) {
        try {
            PREFS.put(TEMPERATURE_UNIT_KEY, unit.name());
            PREFS.flush();
            return true;
        } catch (BackingStoreException | RuntimeException exception) {
            System.err.println("Could not save temperature unit");
            return false;
        }
    }
}