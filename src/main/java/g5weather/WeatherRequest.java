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
        // RQMT 3.2.2.1: API Request: The application will make a call to the Open-Meteo API passing a set of coordinates as parameters.
        // RQMT 3.2.2.2: Acquiring Data: The application shall request information for temperature, hourly forecast, 7-day forecast and precipitation measurements.
        String uri = String.format(Locale.ROOT, "https://api.open-meteo.com/v1/forecast?latitude=%.6f&longitude=%.6f", location.latitude(), location.longitude())
                + "&current=temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m,weather_code,is_day"
                + "&hourly=temperature_2m,relative_humidity_2m,precipitation,visibility,wind_speed_10m,wind_direction_10m,weather_code,is_day"
                + "&daily=temperature_2m_max,temperature_2m_min,precipitation_sum,uv_index_max,sunrise,sunset,weather_code"
                + "&temperature_unit=celsius"
                + "&wind_speed_unit=ms"
                + "&precipitation_unit=mm"
                + "&forecast_days=7"
                + "&timezone=auto";

        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(uri))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2)
            throw new IOException("Weather service returned HTTP " + response.statusCode());

        // RQMT 3.2.2.3: JSON Parsing: The application will parse the JSON data received by the API call and use FasterXML/Jackson library to parse the data into Java variables.
        return MAPPER.readValue(response.body(), WeatherData.class);
    }
}