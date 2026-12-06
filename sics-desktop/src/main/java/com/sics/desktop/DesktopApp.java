package com.sics.desktop;

import com.sics.desktop.controller.CameraRigController;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.DataSourceMode;
import com.sics.desktop.model.DesktopSessionModel;
import com.sics.desktop.view.MainWindowView;
import com.sics.server.db.DatabaseConfig;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** JavaFX 3D entry point for Sylhet International Cricket Stadium Ticketing (Linux / Windows / macOS). */
public final class DesktopApp extends Application {

    private MainController controller;
    private MainWindowView rootView;

    @Override
    public void start(Stage stage) {
        DatabaseConfig config = DatabaseConfig.loadDefault();
        DesktopSessionModel model = new DesktopSessionModel();
        CameraRigController cameraRig = new CameraRigController();
        this.controller = new MainController(model, cameraRig, Platform::runLater);
        this.rootView = new MainWindowView(controller, config);

        Scene scene = new Scene(rootView, 1280, 780);
        var cssUrl = DesktopApp.class.getResource("/sics-ui.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }
        var iconStream = DesktopApp.class.getResourceAsStream("/icons/sics-icon.png");
        if (iconStream != null) {
            stage.getIcons().add(new javafx.scene.image.Image(iconStream));
        }
        stage.setTitle("Sylhet International Cricket Stadium — 3D Seat Sightline & Ticketing");
        stage.setScene(scene);
        stage.show();

        DataSourceMode initialMode;
        try {
            initialMode = DataSourceMode.valueOf(config.getDesktopMode());
        } catch (IllegalArgumentException ex) {
            initialMode = DataSourceMode.DIRECT_JDBC;
        }
        controller.connectAsync(initialMode, config);
    }

    @Override
    public void stop() {
        if (rootView != null) {
            rootView.stop();
        }
        if (controller != null) {
            controller.shutdown();
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
