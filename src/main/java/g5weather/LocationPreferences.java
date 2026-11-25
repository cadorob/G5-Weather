package g5weather;

import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

public final class LocationPreferences {
    private static final Preferences PREFS = Preferences.userNodeForPackage(LocationPreferences.class);
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final String SETTINGS_KEY = "locationSettings";

    // Hold the saved location and settings
    public record Settings(LocationResult location, boolean autoUpdate, long lastDetectionTime) {}

    // Load the saved settings
    public Settings load() {
        String saved = PREFS.get(SETTINGS_KEY, "");
        if (!saved.isBlank()) {
            try {
                return JSON.readValue(saved, Settings.class);
            } catch (IOException exception) {
                System.err.println("Could not load location settings");
            }
        }

        return new Settings(null, false, 0);
    }

    // Save the location and settings
    public boolean save(Settings settings) {
        try {
            PREFS.put(SETTINGS_KEY, JSON.writeValueAsString(settings));
            PREFS.flush();
            return true;
        } catch (IOException | BackingStoreException | RuntimeException exception) {
            System.err.println("Could not save location settings");
            return false;
        }
    }
}