module g5weather {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.net.http;

    opens g5weather to javafx.fxml;
    exports g5weather;
}