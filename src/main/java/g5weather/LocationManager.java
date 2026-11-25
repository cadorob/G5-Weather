package g5weather;

import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.io.IOException;

// Detect and compare locations
public final class LocationManager {
    private static final double MIN_LOCATION_CHANGE_KM = 10;
    private static final double MAX_NATIVE_ACCURACY_METERS = 25_000;
    private final LocationWindows windows = new LocationWindows();
    private final LocationLinux linux = new LocationLinux();
    private final LocationMacOS macos = new LocationMacOS();
    private final LocationIP ip = new LocationIP();
    private final LocationGeocoder geocoder = new LocationGeocoder();

    // Hold the results and selected row
    public record Detection(List<LocationResult> locations, int selectedIndex, String status) {}

    // Search for a location
    public List<LocationResult> search(String query) throws IOException, InterruptedException {
        return geocoder.search(query);
    }

    // Detect the current location
    public synchronized Detection detect(Consumer<String> onProgress) {
        return detect(onProgress, null, false);
    }

    // Check the current location automatically
    public synchronized Detection detectAutomatically(LocationResult previous) {
        return detect(status -> {}, previous, true);
    }

    // Try the OS location, then IP lookup
    private Detection detect(Consumer<String> onProgress, LocationResult previous, boolean automatic) {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        String source = os.contains("windows") ? "Windows" : os.contains("mac") ? "macOS" : os.contains("linux") ? "Linux" : "";
        String fallbackReason;

        if (!source.isBlank()) {
            onProgress.accept("Checking " + source + " location and permissions...");
            try {
                LocationCoordinates position = switch (source) {
                    case "Windows" -> windows.detect();
                    case "macOS" -> macos.detect();
                    default -> linux.detect();
                };

                if (automatic) {
                    Double accuracy = Double.isFinite(position.accuracyMeters()) && position.accuracyMeters() >= 0 ? position.accuracyMeters() : null;
                    LocationResult detected = new LocationResult("", "", "", "", position.latitude(), position.longitude(), accuracy, source, 1, 1, source);

                    if (!isReliable(detected))
                        return new Detection(List.of(), -1, "Native location is too inaccurate");

                    if (previous != null && !canAutomaticallyReplace(previous, detected))
                        return new Detection(List.of(previous), 0, "Location unchanged");

                    return new Detection(geocoder.lookupAutomatically(position, source), 0, "Location updated");
                }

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

            if (automatic && best >= 0 && previous != null && !canAutomaticallyReplace(previous, alternatives.getFirst())) {
                if (previous.source().equals("IP"))
                    return new Detection(List.of(previous), 0, "Location unchanged");
                return new Detection(alternatives, -1, "Keeping saved location instead of IP fallback");
            }

            return new Detection(alternatives, best, status);
        } catch (Exception exception) {
            return new Detection(List.of(), -1, "Location lookup failed. Check your Internet connection");
        }
    }

    // Check the reliability of a location
    private static boolean isReliable(LocationResult location) {
        if (location.source().equals("IP"))
            return location.agreement() >= 2;

        return location.accuracyMeters() != null && Double.isFinite(location.accuracyMeters()) && location.accuracyMeters() >= 0 && location.accuracyMeters() <= MAX_NATIVE_ACCURACY_METERS;
    }

    // Check if the saved location should be replaced
    public static boolean canAutomaticallyReplace(LocationResult previous, LocationResult detected) {
        if (!isReliable(detected))
            return false;

        if (previous == null)
            return true;

        if (previous.source().equals("Manual"))
            return false;

        if (detected.source().equals("IP") && !previous.source().equals("IP"))
            return false;    // keep the native location

        if (previous.source().equals("IP") && !detected.source().equals("IP"))
            return true;     // prefer a reliable native location

        if (!detected.source().equals("IP") && !isReliable(previous))
            return true;

        double previousAccuracy = accuracyKm(previous);
        double detectedAccuracy = accuracyKm(detected);
        double threshold = Math.max(MIN_LOCATION_CHANGE_KM, previousAccuracy + detectedAccuracy);

        return distanceKm(previous, detected) > threshold;
    }

    // Convert the accuracy to kilometers
    private static double accuracyKm(LocationResult location) {
        Double accuracy = location.accuracyMeters();
        return accuracy != null && Double.isFinite(accuracy) && accuracy > 0 ? accuracy / 1000 : 0;
    }

    // Calculate the distance between two locations
    private static double distanceKm(LocationResult first, LocationResult second) {
        double lat = Math.toRadians(second.latitude() - first.latitude());
        double lon = Math.toRadians(second.longitude() - first.longitude());
        double a = Math.pow(Math.sin(lat / 2), 2) + Math.cos(Math.toRadians(first.latitude())) * Math.cos(Math.toRadians(second.latitude())) * Math.pow(Math.sin(lon / 2), 2);
        return 6371 * 2 * Math.asin(Math.min(1, Math.sqrt(a)));
    }
}
