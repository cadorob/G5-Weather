package g5weather;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

// Run the Windows location helper
public final class LocationWindows {
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final long HELPER_TIMEOUT_SECONDS = 40;

    // Hold coordinates from Windows
    public record Coordinates(double latitude, double longitude, double accuracyMeters) {}

    // Read one location from the helper
    public Coordinates detect() throws IOException, InterruptedException {
        String configuredPath = System.getProperty("g5weather.windows.helper", "").strip();
        Path helper = configuredPath.isBlank() ? Path.of("bin", "LocationWindows.exe").toAbsolutePath().normalize() : Path.of(configuredPath).toAbsolutePath().normalize();	// use the custom path if set
        if (!Files.isRegularFile(helper))
            throw new IOException("Windows location helper executable missing");

        // Start the Windows helper
        Process process = new ProcessBuilder(helper.toString()).redirectErrorStream(true).start();
        try {
            if (!process.waitFor(HELPER_TIMEOUT_SECONDS, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                process.waitFor();
                throw new IOException("Windows location request timed out");
            }
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).strip();
            if (output.isBlank())
                throw new IOException("Windows location helper returned no result");
            JsonNode reply = JSON.readTree(output);
            String status = reply.path("status").asText("error");
            if (!status.equals("ok"))
                throw new IOException(status.equals("denied") ? "Windows location access denied" : "Windows location unavailable (" + status + ")");
            double latitude = reply.path("latitude").asDouble(Double.NaN);
            double longitude = reply.path("longitude").asDouble(Double.NaN);
            double accuracy = reply.path("accuracyMeters").isNumber() ? reply.path("accuracyMeters").asDouble(Double.NaN) : Double.NaN;
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)
                throw new IOException("Windows location helper returned invalid coordinates");
            return new Coordinates(latitude, longitude, Double.isFinite(accuracy) && accuracy >= 0 ? accuracy : Double.NaN);
        } finally {
            if (process.isAlive())
                process.destroyForcibly();
        }
    }
}
