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
    private static final long HELPER_TIMEOUT_SECONDS = 60;

    public LocationCoordinates detect() throws IOException, InterruptedException {
        String configuredPath = System.getProperty("g5weather.macos.helper", "").strip();
        Path bundle = configuredPath.isBlank() ? Path.of("bin", "LocationMacOS.app").toAbsolutePath().normalize() : Path.of(configuredPath).toAbsolutePath().normalize();
        // Accept an override pointing to the bundle or its internal executable
        if (Files.isRegularFile(bundle) && bundle.getParent() != null && bundle.getParent().endsWith("MacOS") && bundle.getParent().getParent() != null && bundle.getParent().getParent().endsWith("Contents"))
            bundle = bundle.getParent().getParent().getParent();
        Path helper = bundle.resolve("Contents/MacOS/LocationMacOS");
        if (!Files.isExecutable(helper) || !Files.isRegularFile(bundle.resolve("Contents/Info.plist")))
            throw new IOException("macOS location helper application missing or not executable");

        // Launch the application through Launch Services and keep JSON separate from diagnostics
        Path directory = Files.createTempDirectory("g5weather-location-");
        Path outputFile = directory.resolve("result.json");
        Path errorFile = directory.resolve("diagnostics.log");
        Process process = null;
        try {
            Files.createFile(outputFile);
            Files.createFile(errorFile);
            process = new ProcessBuilder("/usr/bin/open", "-n", "-W", "--stdout", outputFile.toString(), "--stderr", errorFile.toString(), bundle.toString()).redirectOutput(ProcessBuilder.Redirect.INHERIT).redirectError(ProcessBuilder.Redirect.INHERIT).start();
            if (!process.waitFor(HELPER_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                throw new IOException("macOS location request timed out");
            if (process.exitValue() != 0)
                throw new IOException("macOS location helper could not be launched");
            String output = Files.readString(outputFile, StandardCharsets.UTF_8).strip();
            if (output.isBlank())
                throw new IOException("macOS location helper returned no result");
            JsonNode reply = JSON.readTree(output);
            String status = reply.path("status").asText("error");
            if (!status.equals("ok"))
                throw new IOException(status.equals("denied") ? "macOS location access denied" : "macOS location unavailable (" + status + ")");
            double latitude = reply.path("latitude").asDouble(Double.NaN);
            double longitude = reply.path("longitude").asDouble(Double.NaN);
            double accuracy = reply.path("accuracyMeters").isNumber() ? reply.path("accuracyMeters").asDouble(Double.NaN) : Double.NaN;
            if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || Math.abs(latitude) > 90 || Math.abs(longitude) > 180)
                throw new IOException("macOS location helper returned invalid coordinates");
            return new LocationCoordinates(latitude, longitude, accuracy);
        } finally {
            if (process != null && process.isAlive())
                process.destroyForcibly();
            // The helper has its own timeout; killing open does not terminate the application
            try {
                if (Files.isRegularFile(errorFile)) {
                    String diagnostics = Files.readString(errorFile, StandardCharsets.UTF_8).strip();
                    if (!diagnostics.isBlank())
                        System.err.println(diagnostics);
                }
            } catch (IOException ignored) {}
            try { Files.deleteIfExists(outputFile); } catch (IOException ignored) {}
            try { Files.deleteIfExists(errorFile); } catch (IOException ignored) {}
            try { Files.deleteIfExists(directory); } catch (IOException ignored) {}
        }
    }
}
