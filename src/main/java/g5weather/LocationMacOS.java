package g5weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

// Run the macOS Core Location helper
public final class LocationMacOS {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final long HELPER_TIMEOUT_SECONDS = 40;

    public LocationCoordinates detect() throws IOException, InterruptedException {
        String configuredPath = System.getProperty("g5weather.macos.helper", "").strip();
        Path helper = configuredPath.isBlank() ? Path.of("bin", "LocationMacOS").toAbsolutePath().normalize() : Path.of(configuredPath).toAbsolutePath().normalize();
        if (!Files.isRegularFile(helper))
            throw new IOException("macOS location helper executable missing");

        // Start the native helper and wait for one result
        Process process = new ProcessBuilder(helper.toString()).redirectErrorStream(false).start();
        try {
            if (!process.waitFor(HELPER_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor();
                throw new IOException("macOS location request timed out");
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            if (output.isBlank())
                throw new IOException("macOS location helper returned no result");
            JsonNode reply = JSON.readTree(output);
            String status = reply.path("status").asText("error");
            if (!status.equals("ok"))
                throw new IOException(status.equals("denied") ? "macOS location access denied" : "macOS location unavailable (" + status + ")");
            double latitude = reply.path("latitude").asDouble(Double.NaN);
            double longitude = reply.path("longitude").asDouble(Double.NaN);
            double accuracy = reply.path("accuracyMeters").isNumber() ? reply.path("accuracyMeters").asDouble(Double.NaN) : Double.NaN;
            return new LocationCoordinates(latitude, longitude, accuracy);
        } finally {
            if (process.isAlive())
                process.destroyForcibly();
        }
    }
}
