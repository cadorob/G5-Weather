package g5weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.net.URI;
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

// Get location(s) from three IP services (for higher accuracy probability)
public final class LocationIP {
    private static final int PROVIDER_COUNT = 3;
    private static final ObjectMapper JSON = new ObjectMapper();
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();

    // Hold one IP location result
    private record Estimate(String city, String region, String country, String countryCode, double latitude, double longitude, Double accuracyMeters, String provider) {}

    public List<LocationResult> detect() {
        // RQMT 3.2.1.1: IP Detection: User will be identified via IP address before application startup. This IP will be fed as a parameter  to the Open-Meteo API call to determine which location to display.
        // Get the public IP and check all services
        String ip = resolvePublicIp();
        String pathIp = ip.isBlank() ? "" : ip;
        CompletableFuture<Estimate> whois = CompletableFuture.supplyAsync(() -> fromWhois(pathIp));
        CompletableFuture<Estimate> info = CompletableFuture.supplyAsync(() -> fromIpinfo(pathIp));
        CompletableFuture<Estimate> geojs = CompletableFuture.supplyAsync(() -> fromGeojs(pathIp));
        CompletableFuture.allOf(whois, info, geojs).join();
        List<Estimate> estimates = new ArrayList<>();
        for (CompletableFuture<Estimate> request : List.of(whois, info, geojs)) {
            Estimate value = request.join();
            if (value != null)
                estimates.add(value);
        }
        return groupEstimates(estimates);
    }

    // Group results from the same place
    private static List<LocationResult> groupEstimates(List<Estimate> estimates) {
        List<List<Estimate>> groups = new ArrayList<>();
        for (Estimate estimate : estimates) {
            List<Estimate> group = groups.stream().filter(existing -> sameLocality(existing.getFirst(), estimate)).findFirst().orElse(null);
            if (group == null) {
                group = new ArrayList<>();
                groups.add(group);
            }
            group.add(estimate);
        }
        return groups.stream().map(group -> {
            Estimate representative = group.stream().filter(value -> value.accuracyMeters() != null).findFirst().orElse(group.getFirst());
            String providers = group.stream().map(Estimate::provider).collect(Collectors.joining(", "));
            return new LocationResult(representative.city(), representative.region(), representative.country(), representative.countryCode(), representative.latitude(), representative.longitude(), representative.accuracyMeters(), "IP", group.size(), PROVIDER_COUNT, providers);
        }).sorted(Comparator.comparingInt(LocationResult::agreement).reversed().thenComparing(LocationResult::displayName)).toList();
    }

    // Compare names and coordinate distances
    private static boolean sameLocality(Estimate first, Estimate second) {
        return normalized(first.city()).equals(normalized(second.city())) && normalized(first.countryCode()).equals(normalized(second.countryCode())) && distanceKm(first.latitude(), first.longitude(), second.latitude(), second.longitude()) <= 150;	// avoid grouping far-apart places
    }

    private static String normalized(String text) {
        return Normalizer.normalize(text == null ? "" : text, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").strip().toLowerCase(Locale.ROOT);
    }

    private static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double lat = Math.toRadians(lat2 - lat1);
        double lon = Math.toRadians(lon2 - lon1);
        double a = Math.pow(Math.sin(lat / 2), 2) + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.pow(Math.sin(lon / 2), 2);
        return 6371 * 2 * Math.asin(Math.min(1, Math.sqrt(a)));
    }

    // Get the public IP address
    private String resolvePublicIp() {
        try {
            String ip = request("https://api64.ipify.org?format=json").path("ip").asText("").strip();
            return ip.matches("[0-9a-fA-F:.]{3,45}") ? ip : "";
        } catch (Exception ignored) {
            return "";
        }
    }

    // Get a location from ipwho.is
    private Estimate fromWhois(String ip) {
        try {
            JsonNode data = request("https://ipwho.is/" + ip);
            if (!data.path("success").asBoolean(false))
                return null;
            return create(data.path("city").asText(""), data.path("region").asText(""), data.path("country").asText(""), data.path("country_code").asText(""), data.path("latitude").asDouble(Double.NaN), data.path("longitude").asDouble(Double.NaN), null, "ipwho.is");
        } catch (Exception ignored) {
            return null;
        }
    }

    // Get a location from IPinfo
    private Estimate fromIpinfo(String ip) {
        try {
            String endpoint = ip.isBlank() ? "https://ipinfo.io/json" : "https://ipinfo.io/" + ip + "/json";
            JsonNode data = request(endpoint);
            String[] location = data.path("loc").asText("").split(",");
            if (location.length != 2)
                return null;
            String countryCode = data.path("country").asText("");
            String country = countryName(countryCode);
            return create(data.path("city").asText(""), data.path("region").asText(""), country, countryCode, Double.parseDouble(location[0]), Double.parseDouble(location[1]), null, "IPinfo");
        } catch (Exception ignored) {
            return null;
        }
    }

    // Get a location from GeoJS
    private Estimate fromGeojs(String ip) {
        try {
            String endpoint = ip.isBlank() ? "https://get.geojs.io/v1/ip/geo.json" : "https://get.geojs.io/v1/ip/geo/" + ip + ".json";
            JsonNode data = request(endpoint);
            double accuracyKm = data.path("accuracy").asDouble(Double.NaN);
            Double accuracyMeters = Double.isFinite(accuracyKm) && accuracyKm > 0 ? accuracyKm * 1000 : null;
            return create(data.path("city").asText(""), data.path("region").asText(""), data.path("country").asText(""), data.path("country_code").asText(""), data.path("latitude").asDouble(Double.NaN), data.path("longitude").asDouble(Double.NaN), accuracyMeters, "GeoJS");
        } catch (Exception ignored) {
            return null;
        }
    }

    // Check the returned coordinates
    private static Estimate create(String city, String region, String country, String countryCode, double latitude, double longitude, Double accuracyMeters, String provider) {
        if (city.isBlank() || countryCode.isBlank() || !Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)
            return null;
        return new Estimate(city.strip(), region.strip(), country.strip(), countryCode.strip().toUpperCase(Locale.ROOT), latitude, longitude, accuracyMeters, provider);
    }

    private static String countryName(String code) {
        try {
            return new Locale.Builder().setRegion(code).build().getDisplayCountry(Locale.ENGLISH);
        } catch (IllegalArgumentException ignored) {
            return code;
        }
    }

    // Send the IP lookup request
    private JsonNode request(String uri) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(uri)).timeout(Duration.ofSeconds(6)).header("Accept", "application/json").header("User-Agent", "G5-Weather/0.1 (JavaFX student project)").GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() != 200 || response.body().length() > 200_000)
            throw new IOException("IP lookup rejected: HTTP " + response.statusCode());
        return JSON.readTree(response.body());
    }
}
