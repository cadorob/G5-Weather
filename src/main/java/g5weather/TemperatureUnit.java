package g5weather;

public enum TemperatureUnit {
    FAHRENHEIT("°F"),
    CELSIUS("°C"),
    KELVIN("K");

    private final String symbol;

    TemperatureUnit(String symbol) {
        this.symbol = symbol;
    }

    public String getSymbol() {
        return symbol;
    }

    @Override
    public String toString() {
        return symbol;
    }

    // Get the unit from its symbol
    public static TemperatureUnit fromSymbol(String symbol) {
        for (TemperatureUnit unit : values())
            if (unit.symbol.equals(symbol))
                return unit;

        return FAHRENHEIT;
    }
}