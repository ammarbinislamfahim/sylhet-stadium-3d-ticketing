package com.sics.desktop;

import com.sics.core.stadium.StadiumCamera;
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
        for (String font : new String[]{"sics_board", "sics_label", "sics_text", "sics_text_bold"}) {
            try (var in = DesktopApp.class.getResourceAsStream("/fonts/" + font + ".ttf")) {
                if (in != null) javafx.scene.text.Font.loadFont(in, 14);
            } catch (java.io.IOException ignored) {
                // The system font stands in; nothing depends on this one being there
            }
        }
        DatabaseConfig config = DatabaseConfig.loadDefault();
        DesktopSessionModel model = new DesktopSessionModel();
        StadiumCamera camera = new StadiumCamera();
        this.controller = new MainController(model, camera, Platform::runLater);
        this.rootView = new MainWindowView(controller, config);

        Scene scene = new Scene(rootView, 1280, 800);
        var cssUrl = DesktopApp.class.getResource("/sics-ui.css");
        if (cssUrl != null) {
            scene.getStylesheets().add(cssUrl.toExternalForm());
        }
        var iconStream = DesktopApp.class.getResourceAsStream("/icons/sics-icon.png");
        if (iconStream != null) {
            stage.getIcons().add(new javafx.scene.image.Image(iconStream));
        }
        stage.setTitle("Sylhet International Cricket Stadium: choose your seat");
        stage.setMinWidth(960);
        stage.setMinHeight(640);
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
