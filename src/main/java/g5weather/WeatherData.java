package g5weather;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// All measurements are stored in their original metric units: Celsius, meters per second, millimeters and meters - Cosmin
@JsonIgnoreProperties(ignoreUnknown = true) // If any unused JSON is detected, it is ignored. - Ashley
public class WeatherData {
    @JsonProperty("latitude")
    private double latitude;
    @JsonProperty("longitude")
    private double longitude;


    private Current current;
    private Hourly hourly;
    private Daily daily;
    // These class names have to correspond to the JSON objects. -Ashley

    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public Current getCurrent() { return current; }
    public Hourly getHourly() { return hourly; }
    public Daily getDaily() { return daily; }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Current {
        private String time;

        // This is how you will get a property from JSON. As this is in the
        // "current" class, Jackson knows to get it from the "current" JSON
        // object in the .json file. You use:
        //  @JsonProperty("property-name")
        //  private type variableName
        // to declare a variable from the JSON. property-name represents the
        // property we are obtaining from the JSON object we are within.

        @JsonProperty("temperature_2m")
        private Double temperature;

        // For example, this (above) grabs a current temperature from this portion
        // of JSON:
        //          "current": {
        //            "time": "2026-10-23T17:15",
        //                    "interval": 900,
        //        (this one)  "temperature_2m": 63.8,
        //                    "relative_humidity_2m": 66,
        //                    "precipitation": 0,
        //                    "wind_speed_10m": 4.8,
        //                    "weather_code": 0
        //        },

        @JsonProperty("relative_humidity_2m")
        private Integer humidity;

        @JsonProperty("precipitation")
        private Double precipitation;

        @JsonProperty("wind_speed_10m")
        private Double windSpeed;

        @JsonProperty("weather_code")
        private Integer weatherCode;

        @JsonProperty("is_day")
        private Integer isDay;

        public String getTime() { return time; }
        public Double getTemperature() { return temperature; }
        public Integer getHumidity() { return humidity; }
        public Double getPrecipitation() { return precipitation; }
        public Double getWindSpeed() { return windSpeed; }
        public Integer getWeatherCode() { return weatherCode; }
        public Integer getIsDay() { return isDay; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Hourly {
        private List<String> time;

        @JsonProperty("temperature_2m")
        private List<Double> temperature;

        @JsonProperty("relative_humidity_2m")
        private List<Integer> humidity;

        @JsonProperty("wind_speed_10m")
        private List<Double> windSpeed;

        private List<Double> precipitation;

        private List<Double> visibility;

        @JsonProperty("wind_direction_10m")
        private List<Double> windDirection;

        @JsonProperty("weather_code")
        private List<Integer> weatherCode;

        @JsonProperty("is_day")
        private List<Integer> isDay;

        public List<String> getTime(){ return time; }
        public List<Double> getTemperature() { return temperature; }
        public List<Integer> getHumidity() { return humidity; }
        public List<Double> getWindSpeed() { return windSpeed; }
        public List<Double> getVisibility() { return visibility; }
        public List<Double> getWindDirection() { return windDirection; }
        public List<Double> getPrecipitation() { return precipitation; }
        public List<Integer> getWeatherCode() { return weatherCode; }
        public List<Integer> getIsDay() { return isDay; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Daily {
        private List<String> time;

        @JsonProperty("temperature_2m_max")
        private List<Double> maxTemperature;

        @JsonProperty("temperature_2m_min")
        private List<Double> minTemperature;

        @JsonProperty("precipitation_sum")
        private List<Double> precipitationSum;

        @JsonProperty("weather_code")
        private List<Integer> weatherCode;

        @JsonProperty("uv_index_max")
        private List<Double> uvIndexMax;

        @JsonProperty("sunrise")
        private List<String> sunrise;

        @JsonProperty("sunset")
        private List<String> sunset;

        public List<String> getTime() { return time; }
        public List<Double> getMaxTemperature() { return maxTemperature; }
        public List<Double> getMinTemperature() { return minTemperature; }
        public List<Double> getPrecipitationSum() { return precipitationSum; }
        public List<Integer> getWeatherCode() { return weatherCode; }
        public List<Double> getUvIndexMax() { return uvIndexMax; }
        public List<String> getSunrise() { return sunrise; }
        public List<String> getSunset() { return sunset; }
    }

}
