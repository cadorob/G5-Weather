package g5weather;

public enum WindSpeedUnit {
    MPH("mph"),
    KMH("km/h"),
    MS("m/s"),
    KNOTS("kt");

    private final String symbol;

    WindSpeedUnit(String symbol) {
        this.symbol = symbol;
    }

    public String getSymbol() {
        return symbol;
    }

    @Override
    public String toString() {
        return symbol;
    }
}