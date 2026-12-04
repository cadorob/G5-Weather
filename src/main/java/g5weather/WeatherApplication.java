package g5weather;

import javafx.application.Application;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.stage.Stage;
import javafx.application.Platform;

import java.io.IOException;

public class WeatherApplication extends Application {
    private WeatherController controller;

    @Override
    public void start(Stage stage) throws IOException {
        FXMLLoader fxmlLoader = new FXMLLoader(WeatherApplication.class.getResource("weather-view.fxml"));
        Scene scene = new Scene(fxmlLoader.load());
        controller = fxmlLoader.getController();
        controller.setHostServices(getHostServices());
        stage.setTitle("G5 Weather");
        stage.setScene(scene);
        stage.setResizable(false);
        stage.show();
        Platform.runLater(controller::start);
    }

    @Override
    public void stop() {
        if (controller != null)
            controller.shutdown();
    }
}
