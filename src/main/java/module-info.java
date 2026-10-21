module g5weather {
    requires javafx.controls;
    requires javafx.fxml;

    opens g5weather to javafx.fxml;
    exports g5weather;
}