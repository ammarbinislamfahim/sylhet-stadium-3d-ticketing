package com.sics.desktop.view;

import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.DataSourceMode;
import com.sics.server.db.DatabaseConfig;
import javafx.geometry.Insets;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

/** Allows switching between MySQL JDBC, Server Sync HTTP, and Offline Demo modes. */
public final class ConnectionDialogView {

    private ConnectionDialogView() {
    }

    public static void show(MainController controller, DatabaseConfig currentConfig) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Database & Server Connection");
        dialog.setHeaderText("Choose how SICS Desktop connects to MySQL / sics-server");

        ButtonType connectType = new ButtonType("Connect", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(connectType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        ComboBox<DataSourceMode> modeBox = new ComboBox<>();
        modeBox.getItems().addAll(DataSourceMode.values());
        modeBox.setValue(controller.getModel().getActiveMode());

        TextField jdbcField = new TextField(currentConfig.getJdbcUrl());
        jdbcField.setPrefWidth(360);
        TextField userField = new TextField(currentConfig.getUser());
        PasswordField passField = new PasswordField();
        passField.setText(currentConfig.getPassword());
        TextField serverUrlField = new TextField(currentConfig.getServerUrl());

        grid.add(new Label("Connection Mode:"), 0, 0);
        grid.add(modeBox, 1, 0);
        grid.add(new Label("MySQL JDBC URL:"), 0, 1);
        grid.add(jdbcField, 1, 1);
        grid.add(new Label("MySQL User:"), 0, 2);
        grid.add(userField, 1, 2);
        grid.add(new Label("MySQL Password:"), 0, 3);
        grid.add(passField, 1, 3);
        grid.add(new Label("REST Server URL:"), 0, 4);
        grid.add(serverUrlField, 1, 4);

        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == connectType) {
                DatabaseConfig nextConfig = new DatabaseConfig(
                        jdbcField.getText().trim(),
                        userField.getText().trim(),
                        passField.getText(),
                        currentConfig.getServerPort(),
                        serverUrlField.getText().trim(),
                        modeBox.getValue().name()
                );
                controller.connectAsync(modeBox.getValue(), nextConfig);
            }
        });
    }
}
