package g5weather;

import java.util.Locale;

public final class UnitConverter {
    private UnitConverter() {}

    // RQMT 3.2.2.4: Unit conversion: The application will allow the user to convert the default unit from Fahrenheit to Celsius or Kelvin.
    // Convert C to the selected temperature unit
    public static double convert(double celsius, TemperatureUnit unit) {
        return switch (unit) {
            case FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0;
            case CELSIUS -> celsius;
            case KELVIN -> celsius + 273.15;
        };
    }

    // Convert m/s to the selected wind speed unit
    public static double convert(double metersPerSecond, WindSpeedUnit unit) {
        return switch (unit) {
            case MPH -> metersPerSecond * 3600 / 1609.344;
            case KMH -> metersPerSecond * 3.6;
            case MS -> metersPerSecond;
            case KNOTS -> metersPerSecond * 3600 / 1852;
        };
    }

    // Convert mm to the selected precipitation unit
    public static double convert(double millimeters, PrecipitationUnit unit) {
        return switch (unit) {
            case INCHES -> millimeters / 25.4;
            case MILLIMETERS -> millimeters;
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

    // Format the converted wind speed
    public static String format(Double metersPerSecond, WindSpeedUnit unit) {
        if (metersPerSecond == null || !Double.isFinite(metersPerSecond))
            return "--";

        double speed = convert(metersPerSecond, unit);
        String pattern = unit == WindSpeedUnit.MS ? "%.1f %s" : "%.0f %s";

        return String.format(Locale.ROOT, pattern, speed, unit.getSymbol());
    }

    // Format the converted precipitation amount
    public static String format(Double millimeters, PrecipitationUnit unit) {
        if (millimeters == null || !Double.isFinite(millimeters))
            return "--";

        double precipitation = convert(millimeters, unit);
        String pattern = unit == PrecipitationUnit.INCHES ? "%.2f %s" : "%.1f %s";

        return String.format(Locale.ROOT, pattern, precipitation, unit.getSymbol());
    }
}