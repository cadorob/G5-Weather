package g5weather;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

// OS defined location (just Windows, for now) or IP fallback
public final class LocationManager {
    private final LocationWindows windows = new LocationWindows();
    private final LocationIP ip = new LocationIP();
    private final LocationGeocoder geocoder = new LocationGeocoder();

    // Hold the results and selected row
    public record Detection(List<LocationResult> locations, int selectedIndex, String status) {}

    // Try Windows first, then IP lookup
    public Detection detect(Consumer<String> onProgress) {
        String fallbackReason = "";
        if (System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("windows")) {
            onProgress.accept("Checking Windows location and permissions...");
            try {
                LocationWindows.Coordinates position = windows.detect();
                onProgress.accept("Windows coordinates obtained. Looking up the nearest city...");
                List<LocationResult> places = geocoder.lookup(position);
                int best = places.size() == 1 || places.getFirst().agreement() > 1 ? 0 : -1;
                String status = places.size() == 1 && places.getFirst().city().isBlank() ? "Windows location found, but its city name could not be determined" : "Windows location found. " + (places.size() > 1 ? "Choose a matching locality" : "Location suggested");
                return new Detection(places, best, status);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return new Detection(List.of(), -1, "Location detection interrupted");
            } catch (Exception exception) {
                fallbackReason = exception.getMessage() == null ? "Windows location unavailable" : exception.getMessage();
            }
        } else
            fallbackReason = "Native geolocation is not implemented for this OS";

        onProgress.accept(fallbackReason + ". Checking approximate IP locations...");
        try {
            // Get the available IP location(s)
            List<LocationResult> alternatives = ip.detect();
            if (alternatives.isEmpty())
                return new Detection(List.of(), -1, "Windows location unavailable, and all three IP providers failed");
            int best = alternatives.getFirst().agreement() >= 2 ? 0 : -1;	// only preselect when two services agree
            int sources = alternatives.stream().mapToInt(LocationResult::agreement).sum();
            String status = "IP fallback (" + fallbackReason + "): " + sources + "/3 providers" + (best < 0 ? ". Select a location" : ". Consensus selected");
            return new Detection(alternatives, best, status);
        } catch (Exception exception) {
            return new Detection(List.of(), -1, "Location lookup failed. Check your Internet connection");
        }
    }
}
