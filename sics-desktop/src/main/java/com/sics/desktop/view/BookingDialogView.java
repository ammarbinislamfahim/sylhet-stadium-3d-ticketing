package com.sics.desktop.view;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.desktop.controller.MainController;
import javafx.geometry.Insets;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

/** Modal dialog for confirming a single-seat booking at Sylhet International Cricket Stadium. */
public final class BookingDialogView {

    private BookingDialogView() {
    }

    public static void show(MainController controller, Runnable onBooked) {
        Seat seat = controller.getModel().getSelectedSeat();
        MatchEvent match = controller.getModel().getActiveMatch();
        if (seat == null || match == null) return;

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Confirm SICS Ticket Booking");
        dialog.setHeaderText(match.getTitle() + "\n" + seat.summaryLabel() + " — " + seat.formatPriceBdt());

        ButtonType confirmType = new ButtonType("Confirm & Pay " + seat.formatPriceBdt(), ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(confirmType, ButtonType.CANCEL);

        GridPane grid = new GridPane();
        grid.setHgap(10);
        grid.setVgap(10);
        grid.setPadding(new Insets(16));

        TextField nameField = new TextField();
        nameField.setPromptText("Full Name");
        TextField phoneField = new TextField();
        phoneField.setPromptText("+8801XXXXXXXXX");

        grid.add(new Label("Ticket Price:"), 0, 0);
        grid.add(new Label(seat.formatPriceBdt() + " (BDT)"), 1, 0);
        grid.add(new Label("Spectator Name:"), 0, 1);
        grid.add(nameField, 1, 1);
        grid.add(new Label("Mobile Number:"), 0, 2);
        grid.add(phoneField, 1, 2);

        dialog.getDialogPane().setContent(grid);

        dialog.showAndWait().ifPresent(btn -> {
            if (btn == confirmType) {
                controller.getBookingController().bookSelectedSeatAsync(
                        nameField.getText(),
                        phoneField.getText(),
                        booking -> {
                            onBooked.run();
                            Alert ok = new Alert(Alert.AlertType.INFORMATION);
                            ok.setTitle("Booking Confirmed");
                            ok.setHeaderText("Ticket Reference: " + booking.getBookingRef());
                            ok.setContentText("Seat: " + seat.summaryLabel()
                                    + "\nAmount Paid: ৳" + String.format("%,d", booking.getPricePaidBdt())
                                    + "\nSpectator: " + booking.getCustomerName());
                            ok.show();
                        },
                        err -> {
                            Alert fail = new Alert(Alert.AlertType.ERROR);
                            fail.setTitle("Booking Failed");
                            fail.setHeaderText("Could not complete booking");
                            fail.setContentText(err.getMessage());
                            fail.show();
                        }
                );
            }
        });
    }
}
