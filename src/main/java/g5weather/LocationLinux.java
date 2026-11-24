package g5weather;

import org.freedesktop.dbus.DBusPath;
import org.freedesktop.dbus.annotations.DBusInterfaceName;
import org.freedesktop.dbus.connections.impl.DBusConnection;
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder;
import org.freedesktop.dbus.interfaces.DBusInterface;
import org.freedesktop.dbus.interfaces.Properties;
import org.freedesktop.dbus.types.UInt32;
import org.freedesktop.dbus.types.Variant;

import java.io.IOException;
import java.time.Duration;

// Get the current location from GeoClue on Linux
public final class LocationLinux {
    private static final String SERVICE = "org.freedesktop.GeoClue2";
    private static final String CLIENT_INTERFACE = "org.freedesktop.GeoClue2.Client";
    private static final String LOCATION_INTERFACE = "org.freedesktop.GeoClue2.Location";
    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @DBusInterfaceName("org.freedesktop.GeoClue2.Manager")
    public interface Manager extends DBusInterface {
        DBusPath GetClient();
    }

    @DBusInterfaceName("org.freedesktop.GeoClue2.Client")
    public interface Client extends DBusInterface {
        void Start();
        void Stop();
    }

    public LocationCoordinates detect() throws IOException, InterruptedException {
        DBusConnection connection = null;
        Client client = null;
        try {
            // Connect to the system's location service
            connection = DBusConnectionBuilder.forSystemBus().withShared(false).build();
            Manager manager = connection.getRemoteObject(SERVICE, "/org/freedesktop/GeoClue2/Manager", Manager.class, true);
            DBusPath clientPath = manager.GetClient();
            client = connection.getRemoteObject(SERVICE, clientPath.getPath(), Client.class, true);
            Properties properties = connection.getRemoteObject(SERVICE, clientPath.getPath(), Properties.class, true);

            // Identify the application and request a precise location
            properties.Set(CLIENT_INTERFACE, "DesktopId", new Variant<>("g5-weather"));
            properties.Set(CLIENT_INTERFACE, "RequestedAccuracyLevel", new Variant<>(new UInt32(8)));
            client.Start();

            // Wait until GeoClue has a location ready
            long deadline = System.nanoTime() + TIMEOUT.toNanos();
            while (System.nanoTime() < deadline) {
                Object locationPath = unwrap(properties.Get(CLIENT_INTERFACE, "Location"));
                if (locationPath instanceof DBusPath path && !path.getPath().equals("/")) {
                    Properties location = connection.getRemoteObject(SERVICE, path.getPath(), Properties.class, true);
                    double latitude = number(location.Get(LOCATION_INTERFACE, "Latitude"));
                    double longitude = number(location.Get(LOCATION_INTERFACE, "Longitude"));
                    double accuracy = number(location.Get(LOCATION_INTERFACE, "Accuracy"));
                    return new LocationCoordinates(latitude, longitude, accuracy);
                }
                Thread.sleep(250);
            }
            throw new IOException("Linux location request timed out");
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw exception;
        } catch (IOException exception) {
            throw exception;
        } catch (Exception exception) {
            throw new IOException("Linux location unavailable: " + exception.getMessage(), exception);
        } finally {
            if (client != null) {
                try {
                    client.Stop();
                } catch (Exception ignored) {
                }
            }
            if (connection != null) {
                try {
                    connection.close();
                } catch (Exception ignored) {
                }
            }
        }
    }

    private static Object unwrap(Object value) {
        return value instanceof Variant<?> variant ? variant.getValue() : value;
    }

    private static double number(Object value) throws IOException {
        Object result = unwrap(value);
        if (result instanceof Number number)
            return number.doubleValue();
        throw new IOException("Linux location returned an invalid number");
    }
}
