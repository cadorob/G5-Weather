module g5weather {
    // RQMT 3.3.1.3: GUI Stack: Graphical interface will be implemented using JavaFX/OpenFX.
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;
    requires transitive javafx.graphics;
    requires com.fasterxml.jackson.annotation;
    requires com.fasterxml.jackson.core;
    requires com.fasterxml.jackson.databind;
    requires org.freedesktop.dbus;
    requires java.prefs;

    opens g5weather to javafx.fxml, com.fasterxml.jackson.databind;
    exports g5weather;
}