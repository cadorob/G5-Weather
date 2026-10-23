package g5weather;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;

class WeatherRequest {
    public static void main(String[] args) throws IOException, InterruptedException {
        double latitude = 42.093900, longitude = -86.489500; // temp coords -ashley
        HttpClient client = HttpClient.newHttpClient();
        String uri = "https://api.open-meteo.com/v1/forecast"
                + "?latitude=" + latitude
                + "&longitude=" + longitude
                + "&current=temperature_2m,relative_humidity_2m,precipitation,wind_speed_10m,weather_code"
                + "&hourly=temperature_2m,relative_humidity_2m,precipitation,visibility,wind_speed_10m,wind_direction_10m,weather_code"
                + "&daily=temperature_2m_max,temperature_2m_min,uv_index_max,sunrise,sunset,weather_code"
                + "&temperature_unit=fahrenheit"
                + "&wind_speed_unit=mph"
                + "&timezone=auto";
                // more arguments can be added here, i just put in some default ones. -ashley

        HttpRequest request = HttpRequest.newBuilder().uri(URI.create(uri)).GET().build();

        HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());

        Files.writeString(Path.of("weather.json"), response.body()); // output location can be changed -ashley
    }
}