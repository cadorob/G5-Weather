package g5weather;

import java.util.Locale;

public final class TemperatureConverter {
    private TemperatureConverter() {}

    // Convert Celsius to the selected unit
    public static double convert(double celsius, TemperatureUnit unit) {
        return switch (unit) {
            case FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0;
            case CELSIUS -> celsius;
            case KELVIN -> celsius + 273.15;
        };
    }

    // Format the converted temperature
    public static String format(Double celsius, TemperatureUnit unit) {
        if (celsius == null || !Double.isFinite(celsius))
            return "--";

        double temperature = convert(celsius, unit);
        String symbol = unit == TemperatureUnit.KELVIN ? "" : "°";

        return String.format(Locale.ROOT, "%.0f%s", temperature, symbol);
    }
}