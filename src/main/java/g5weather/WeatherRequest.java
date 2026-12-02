package g5weather;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;

import com.fasterxml.jackson.databind.ObjectMapper;

class WeatherRequest {
    private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private WeatherRequest() {}

    static WeatherData fetch(LocationResult location) throws IOException, InterruptedException {
        String uri = String.format(Locale.ROOT, "https://api.open-meteo.com/v1/forecast?latitude=%.6f&longitude=%.6f", location.latitude(), location.longitude())
                + "&current=temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m,weather_code,is_day"
                + "&hourly=temperature_2m,relative_humidity_2m,precipitation,visibility,wind_speed_10m,wind_direction_10m,weather_code,is_day"
                + "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,uv_index_max,sunrise,sunset,weather_code"
                + "&temperature_unit=celsius"
                + "&wind_speed_unit=ms"
                + "&precipitation_unit=mm"
                + "&timezone=auto";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(uri))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2)
            throw new IOException("Weather service returned HTTP " + response.statusCode());

        return MAPPER.readValue(response.body(), WeatherData.class);
    }
}