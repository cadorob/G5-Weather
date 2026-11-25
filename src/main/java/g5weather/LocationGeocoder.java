package g5weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

// Find location name(s) from coordinates
public final class LocationGeocoder {
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();

    // Hold one suggested place
    private record Place(String city, String region, String country, String countryCode, String provider) {}

    public List<LocationResult> lookup(LocationCoordinates coordinates, String source) {
        // Ask two services for place names
        CompletableFuture<Place> bigDataCloud = CompletableFuture.supplyAsync(() -> fromBigDataCloud(coordinates));
        CompletableFuture<Place> nominatim = CompletableFuture.supplyAsync(() -> fromNominatim(coordinates));
        CompletableFuture.allOf(bigDataCloud, nominatim).join();
        List<Place> places = new ArrayList<>();
        if (bigDataCloud.join() != null)
            places.add(bigDataCloud.join());
        if (nominatim.join() != null)
            places.add(nominatim.join());

        // Ask GeoNames if the first results differ
        String geonamesUsername = System.getProperty("g5weather.geonames.username", "").strip();
        if (!geonamesUsername.isBlank() && (places.size() < 2 || !samePlace(places.get(0), places.get(1)))) {
            Place geonames = fromGeoNames(coordinates, geonamesUsername);
            if (geonames != null)
                places.add(geonames);
        }

        if (places.isEmpty())
            return List.of(new LocationResult("", "", "", "", coordinates.latitude(), coordinates.longitude(), finiteAccuracy(coordinates.accuracyMeters()), source, 1, 1, source + " coordinates"));

        // Group the matching city names
        List<List<Place>> groups = new ArrayList<>();
        for (Place place : places) {
            List<Place> group = groups.stream().filter(existing -> samePlace(existing.getFirst(), place)).findFirst().orElse(null);
            if (group == null) {
                group = new ArrayList<>();
                groups.add(group);
            }
            group.add(place);
        }
        return groups.stream().map(group -> {
            Place first = group.getFirst();
            String providers = group.stream().map(Place::provider).collect(Collectors.joining(", "));
            return new LocationResult(first.city(), first.region(), first.country(), first.countryCode(), coordinates.latitude(), coordinates.longitude(), finiteAccuracy(coordinates.accuracyMeters()), source, group.size(), places.size(), providers);
        }).sorted(Comparator.comparingInt(LocationResult::agreement).reversed().thenComparing(LocationResult::displayName)).toList();	// put matching results first
    }

    // Search for a city or postal code
    public List<LocationResult> search(String query) throws IOException, InterruptedException {
        String uri = "https://geocoding-api.open-meteo.com/v1/search?name=" + URLEncoder.encode(query.strip(), StandardCharsets.UTF_8) + "&count=20&language=en&format=json";
        JsonNode data = request(uri);
        List<LocationResult> locations = new ArrayList<>();

        if (data.path("error").asBoolean(false))
            throw new IOException("Location search failed");

        for (JsonNode item : data.path("results")) {
            double latitude = item.path("latitude").asDouble(Double.NaN);
            double longitude = item.path("longitude").asDouble(Double.NaN);

            if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)
                continue;

            String city = item.path("name").asText("");
            String region = firstText(item, "admin1", "admin2");
            String country = item.path("country").asText("");
            String countryCode = item.path("country_code").asText("");

            if (!city.isBlank())
                locations.add(new LocationResult(city, region, country, countryCode, latitude, longitude, null, "Manual", 1, 1, "Open-Meteo"));
        }

        return locations;
    }

    // Get the name of a newly detected location
    public List<LocationResult> lookupAutomatically(LocationCoordinates coordinates, String source) {
        Place place = fromBigDataCloud(coordinates);

        if (place == null)
            return List.of(new LocationResult("", "", "", "", coordinates.latitude(), coordinates.longitude(), finiteAccuracy(coordinates.accuracyMeters()), source, 1, 1, source + " coordinates"));

        return List.of(new LocationResult(place.city(), place.region(), place.country(), place.countryCode(), coordinates.latitude(), coordinates.longitude(), finiteAccuracy(coordinates.accuracyMeters()), source, 1, 1, place.provider()));
    }

    private static Double finiteAccuracy(double accuracy) {
        return Double.isFinite(accuracy) && accuracy >= 0 ? accuracy : null;
    }

    private static boolean samePlace(Place first, Place second) {
        return normalized(first.city()).equals(normalized(second.city())) && normalized(first.countryCode()).equals(normalized(second.countryCode()));
    }

    // Ignore accents and letter case when matching names
    private static String normalized(String value) {
        return Normalizer.normalize(value == null ? "" : value, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT).strip();
    }

    // Get a place name from BigDataCloud
    private Place fromBigDataCloud(LocationCoordinates position) {
        try {
            String uri = String.format(Locale.ROOT, "https://api.bigdatacloud.net/data/reverse-geocode-client?latitude=%.6f&longitude=%.6f&localityLanguage=en", position.latitude(), position.longitude());
            JsonNode data = request(uri);
            return create(firstText(data, "city", "locality", "localityName"), data.path("principalSubdivision").asText(""), data.path("countryName").asText(""), data.path("countryCode").asText(""), "BigDataCloud");
        } catch (Exception ignored) {
            return null;
        }
    }

    // Get a place name from Nominatim
    private Place fromNominatim(LocationCoordinates position) {
        try {
            String uri = String.format(Locale.ROOT, "https://nominatim.openstreetmap.org/reverse?format=jsonv2&zoom=10&addressdetails=1&lat=%.6f&lon=%.6f", position.latitude(), position.longitude());
            JsonNode address = request(uri).path("address");
            String city = firstText(address, "city", "town", "village", "municipality", "hamlet", "county");
            return create(city, firstText(address, "state", "region", "state_district"), address.path("country").asText(""), address.path("country_code").asText(""), "OpenStreetMap/Nominatim");
        } catch (Exception ignored) {
            return null;
        }
    }

    // Get a nearby city from GeoNames
    private Place fromGeoNames(LocationCoordinates position, String username) {
        try {
            String uri = String.format(Locale.ROOT, "https://secure.geonames.org/findNearbyPlaceNameJSON?lat=%.6f&lng=%.6f&username=%s&maxRows=1", position.latitude(), position.longitude(), URLEncoder.encode(username, StandardCharsets.UTF_8));
            JsonNode locations = request(uri).path("geonames");
            if (!locations.isArray() || locations.isEmpty())
                return null;
            JsonNode city = locations.get(0);
            String countryCode = city.path("countryCode").asText("");
            return create(city.path("name").asText(""), city.path("adminName1").asText(""), countryName(countryCode), countryCode, "GeoNames");
        } catch (Exception ignored) {
            return null;
        }
    }

    private static String countryName(String code) {
        try {
            return new Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH);
        } catch (IllegalArgumentException ignored) {
            return code;
        }
    }

    private static String firstText(JsonNode node, String... fields) {
        for (String field : fields) {
            String value = node.path(field).asText("").strip();
            if (!value.isBlank())
                return value;
        }
        return "";
    }

    private static Place create(String city, String region, String country, String countryCode, String provider) {
        if (city.isBlank() || countryCode.isBlank())
            return null;
        return new Place(city.strip(), region.strip(), country.strip(), countryCode.strip().toUpperCase(Locale.ROOT), provider);
    }

    // Send the geocoding request
    private JsonNode request(String uri) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(uri)).timeout(Duration.ofSeconds(6)).header("Accept", "application/json").header("User-Agent", "G5-Weather/0.1 (JavaFX student project)").GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200 || response.body().length() > 200_000)
            throw new IOException("Geocoding rejected: HTTP " + response.statusCode());
        return JSON.readTree(response.body());
    }
}
