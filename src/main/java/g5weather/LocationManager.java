package g5weather;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

// OS defined location (just Windows, for now) or IP fallback
public final class LocationManager {
    private final LocationWindows windows = new LocationWindows();
    private final LocationLinux linux = new LocationLinux();
    private final LocationMacOS macos = new LocationMacOS();
    private final LocationIP ip = new LocationIP();
    private final LocationGeocoder geocoder = new LocationGeocoder();

    // Hold the results and selected row
    public record Detection(List<LocationResult> locations, int selectedIndex, String status) {}

    // Try the current OS location, then IP lookup
    public Detection detect(Consumer<String> onProgress) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String source = os.contains("windows") ? "Windows" : os.contains("mac") ? "macOS" : os.contains("linux") ? "Linux" : "";
        String fallbackReason = "";

        if (!source.isBlank()) {
            onProgress.accept("Checking " + source + " location and permissions...");
            try {
                LocationCoordinates position = switch (source) {
                    case "Windows" -> windows.detect();
                    case "macOS" -> macos.detect();
                    default -> linux.detect();
                };
                onProgress.accept(source + " coordinates obtained. Looking up the nearest city...");
                List<LocationResult> places = geocoder.lookup(position, source);
                int best = places.size() == 1 || places.getFirst().agreement() > 1 ? 0 : -1;
                String status = places.size() == 1 && places.getFirst().city().isBlank() ? source + " location found, but its city name could not be determined" : source + " location found. " + (places.size() > 1 ? "Choose a matching locality" : "Location suggested");
                return new Detection(places, best, status);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                return new Detection(List.of(), -1, "Location detection interrupted");
            } catch (Exception exception) {
                fallbackReason = exception.getMessage() == null ? source + " location unavailable" : exception.getMessage();
            }
        } else
            fallbackReason = "Native geolocation is not implemented for this OS";

        onProgress.accept(fallbackReason + ". Checking approximate IP locations...");
        try {
            List<LocationResult> alternatives = ip.detect();
            if (alternatives.isEmpty())
                return new Detection(List.of(), -1, "Native location unavailable, and all three IP providers failed");
            int best = alternatives.getFirst().agreement() >= 2 ? 0 : -1;
            int sources = alternatives.stream().mapToInt(LocationResult::agreement).sum();
            String status = "IP fallback (" + fallbackReason + "): " + sources + "/3 providers" + (best < 0 ? ". Select a location" : ". Consensus selected");
            return new Detection(alternatives, best, status);
        } catch (Exception exception) {
            return new Detection(List.of(), -1, "Location lookup failed. Check your Internet connection");
        }
    }
}
