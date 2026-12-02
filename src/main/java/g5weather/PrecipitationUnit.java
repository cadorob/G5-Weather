package g5weather;

public enum PrecipitationUnit {
    INCHES("in"),
    MILLIMETERS("mm");

    private final String symbol;

    PrecipitationUnit(String symbol) {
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