package g5weather;

// Hold coordinates from a native location service
public record LocationCoordinates(double latitude, double longitude, double accuracyMeters) {
    public LocationCoordinates {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude) || latitude < -90 || latitude > 90 || longitude < -180 || longitude > 180)
            throw new IllegalArgumentException("Invalid native location coordinates");
        if (!Double.isFinite(accuracyMeters) || accuracyMeters < 0)
            accuracyMeters = Double.NaN;
    }
}
