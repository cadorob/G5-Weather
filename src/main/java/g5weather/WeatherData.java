package g5weather;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

// All measurements are stored in their original metric units: Celsius, meters per second, millimeters and meters - Cosmin
@JsonIgnoreProperties(ignoreUnknown = true) // added this so if it runs into any unused JSON it wont explode -ashley
public class WeatherData {
    @JsonProperty("latitude")
    private double latitude;
    @JsonProperty("longitude")
    private double longitude;


    private Current current;
    private Hourly hourly;
    private Daily daily;
    // these class names have to correspond to the JSON objects -ashley

    public double getLatitude() { return latitude; }
    public double getLongitude() { return longitude; }
    public Current getCurrent() { return current; }
    public Hourly getHourly() { return hourly; }
    public Daily getDaily() { return daily; }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Current {
        private String time;

        // this is how you will get a property from JSON. as this is in the
        // "current" class, jackson knows to get it from the "current" JSON
        // object in the .json file. you use:
        //  @JsonProperty("property-name")
        //  private type variableName
        // to declare a variable from the json. property-name represents the
        // property we are obtaining from the json object we are within, if
        // that makes sense. -ashley

        @JsonProperty("temperature_2m")
        private double temperature;

        // for example, this^ grabs a current temperature from this portion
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
        private int humidity;

        @JsonProperty("precipitation")
        private double precipitation;

        @JsonProperty("wind_speed_10m")
        private double windSpeed;

        @JsonProperty("weather_code")
        private int weatherCode;

        @JsonProperty("is_day")
        private Integer isDay;

        public String getTime() { return time; }
        public double getTemperature() { return temperature; }
        public int getHumidity() { return humidity; }
        public double getPrecipitation() { return precipitation; }
        public double getWindSpeed() { return windSpeed; }
        public int getWeatherCode() { return weatherCode; }
        public Integer getIsDay() { return isDay; }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Hourly {
        // TODO figure out how this corresponds to each hour; where it all pairs.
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
