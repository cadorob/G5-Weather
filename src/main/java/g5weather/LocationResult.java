package g5weather;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

// Hold one location choice
public record LocationResult(String city, String region, String country, String countryCode, double latitude, double longitude, Double accuracyMeters, String source, int agreement, int providerCount, String providers) {

    // Check coordinates and clean up names
    public LocationResult {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)
            throw new IllegalArgumentException("Invalid location coordinates");
        city = city == null ? "" : city.strip();
        region = region == null ? "" : region.strip();
        country = country == null ? "" : country.strip();
        countryCode = countryCode == null ? "" : countryCode.strip().toUpperCase(Locale.ROOT);
        source = source == null ? "" : source.strip();
        providers = providers == null ? "" : providers.strip();
    }

    // Build a readable location name
    public String displayName() {
        List<String> parts = new ArrayList<>();
        for (String value : List.of(city, region, country)) {
            if (!value.isBlank() && parts.stream().noneMatch(part -> part.equalsIgnoreCase(value)))
                parts.add(value);
        }
        return parts.isEmpty() ? String.format(Locale.ROOT, "%.5f, %.5f", latitude, longitude) : String.join(", ", parts);
    }

    // Format the text shown in the list
    @Override
    public String toString() {
        String detail = source.equals("IP") ? agreement + "/" + providerCount + " IP sources" : source.equals("Windows") ? "Windows location" + (accuracyMeters != null ? String.format(Locale.ROOT, ", ±%.0f m", accuracyMeters) : "") : source;	// add source and accuracy information
        return displayName() + (detail.isBlank() ? "" : " (" + detail + ")");
    }
}
