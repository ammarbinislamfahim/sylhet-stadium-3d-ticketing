package com.sics.desktop.view;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatAlreadyBookedException;
import com.sics.core.text.DisplayText;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.DataSourceMode;
import com.sics.desktop.model.LightingMode;
import com.sics.server.db.DatabaseConfig;
import javafx.animation.FadeTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import java.util.function.Consumer;

/** Covers the whole ground with glass while something has to be filled in: a booking, or where seats come from. */
final class Sheet extends Glass {

    private enum Showing { NOTHING, BOOKING, TICKET, SOURCE }

    private final MainController controller;
    private final PictureStore pictures;
    private final StackPane place = new StackPane();
    private final TextField name = new TextField();
    private final TextField phone = new TextField();
    private Runnable onChanged = () -> {};
    private Runnable onBooked = () -> {};
    private Consumer<String> onTaken = words -> {};
    private DatabaseConfig config;
    private DataSourceMode wanted;
    private DataSourceMode asked;
    private Button connect;
    private Label connectionError;
    private Showing showing = Showing.NOTHING;

    Sheet(MainController controller, StadiumPictureView picture, DatabaseConfig config) {
        super(picture, 0);
        this.controller = controller;
        this.pictures = picture.getPictures();
        this.config = config;
        getStyleClass().add("sheet");
        ScrollPane scroll = new ScrollPane(place);
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("sheet-scroll");
        place.getStyleClass().add("sheet-place");
        getChildren().add(scroll);
        name.setPromptText("As on your ID");
        phone.setPromptText("01712 345678");
        setVisible(false);
    }

    void setOnChanged(Runnable r) { onChanged = r; }
    void setOnBooked(Runnable r) { onBooked = r; }
    void setOnTaken(Consumer<String> c) { onTaken = c; }
    boolean isOpen() { return showing != Showing.NOTHING; }

    void close() {
        if (showing == Showing.TICKET) {
            showing = Showing.NOTHING;
            controller.getModel().setSelectedSeat(null);
            controller.backToStadiumOverview();
        }
        showing = Showing.NOTHING;
        onChanged.run();
    }

    private void open(Showing what, Node content) {
        boolean fresh = showing == Showing.NOTHING;
        showing = what;
        place.getChildren().setAll(content);
        if (fresh) {
            content.setTranslateY(46);
            Motion.run(content, "rise", 680, Motion.SETTLE, null, content.translateYProperty(), 0.0);
        }
        onChanged.run();
    }

    // ------------------------------------------------------------------ booking

    void openBooking() {
        Seat seat = controller.getModel().getSelectedSeat();
        MatchEvent match = controller.getModel().getActiveMatch();
        if (seat == null || match == null) return;
        TicketCard ticket = new TicketCard(pictures, match, seat,
                controller.getModel().getLightingMode() == LightingMode.FLOODLIT_NIGHT);
        ticket.setHolder(name.getText());
        name.textProperty().addListener((o, was, now) -> ticket.setHolder(now));

        Label nameError = error("Enter the name for the ticket.");
        Label phoneError = error("Enter an 11-digit mobile number that starts with 01.");
        Label failed = error("");
        String words = "Reserve for\u2002" + DisplayText.taka(seat.getPriceBdt());
        Button confirm = Parts.button(words, "cta", () -> {});
        confirm.setMaxWidth(Double.MAX_VALUE);
        VBox side = new VBox(18);
        Runnable submit = () -> {
            // Enter in a field gets here even while a booking is on its way
            if (confirm.isDisabled()) return;
            boolean nameOk = !name.getText().isBlank();
            boolean phoneOk = DisplayText.isBangladeshMobile(phone.getText().trim());
            Parts.show(nameError, !nameOk);
            Parts.show(phoneError, !phoneOk);
            Parts.show(failed, false);
            if (!nameOk) name.requestFocus();
            else if (!phoneOk) phone.requestFocus();
            if (!nameOk || !phoneOk) return;
            confirm.setDisable(true);
            confirm.setText("Reserving");
            controller.getBookingController().bookSelectedSeatAsync(name.getText().trim(), phone.getText().trim(), booking -> {
                showing = Showing.TICKET;
                onBooked.run();
                ticket.reserved(booking.getBookingRef());
                thanks(side, booking.getBookingRef());
            }, err -> {
                confirm.setDisable(false);
                confirm.setText(words);
                if (err instanceof SeatAlreadyBookedException) {
                    showing = Showing.NOTHING;
                    onTaken.accept("Somebody reserved row " + seat.getRowLabel() + ", seat " + seat.getSeatNumber()
                            + " a moment ago. Your name and number are kept: choose another seat.");
                    controller.refreshSeatsAsync();
                    onChanged.run();
                    return;
                }
                failed.setText("The seat was not reserved: " + err.getMessage() + ". Try again.");
                Parts.show(failed, true);
            });
        };
        confirm.setOnAction(e -> submit.run());
        name.setOnAction(e -> phone.requestFocus());
        phone.setOnAction(e -> submit.run());

        side.getStyleClass().add("sheet-side");
        side.getChildren().addAll(Parts.label("Make it yours", "sheet-title"),
                field("Full name", name, nameError), field("Mobile number", phone, phoneError), failed, confirm,
                quiet("This is a demonstration. No payment is taken."), back("Back to the seat"));
        HBox both = new HBox(56, ticket, side);
        both.setAlignment(Pos.CENTER);
        open(Showing.BOOKING, both);
        name.requestFocus();
    }

    private void thanks(VBox side, String reference) {
        Button copy = Parts.button("Copy the reference", "ghost", () -> {});
        copy.setOnAction(e -> {
            ClipboardContent clip = new ClipboardContent();
            clip.putString(reference);
            Clipboard.getSystemClipboard().setContent(clip);
            copy.setText("Copied");
        });
        Button another = Parts.button("Choose another seat", "cta", this::close);
        copy.setMaxWidth(Double.MAX_VALUE);
        another.setMaxWidth(Double.MAX_VALUE);
        Label note = quiet("This is a demonstration ticket. No payment was taken and it is not valid for entry.");
        side.getChildren().setAll(Parts.lines("Your seat\nis reserved", "sheet-title"), note, copy, another);
        FadeTransition in = new FadeTransition(Duration.millis(420), side);
        in.setFromValue(0.0);
        in.setToValue(1.0);
        in.play();
        another.requestFocus();
        onChanged.run();
    }

    // ------------------------------------------------------------------ where seats come from

    void openSource() {
        wanted = controller.getModel().getActiveMode();
        TextField jdbc = new TextField(config.getJdbcUrl());
        TextField user = new TextField(config.getUser());
        PasswordField pass = new PasswordField();
        pass.setText(config.getPassword());
        TextField server = new TextField(config.getServerUrl());
        VBox database = new VBox(12, field("Database address", jdbc, null),
                new HBox(12, field("User", user, null), field("Password", pass, null)));
        VBox address = new VBox(field("Server address", server, null));
        connectionError = error("");
        connect = Parts.button("Connect", "cta", () -> {});
        connect.setMaxWidth(Double.MAX_VALUE);
        Runnable update = () -> {
            Parts.show(database, wanted == DataSourceMode.DIRECT_JDBC);
            Parts.show(address, wanted == DataSourceMode.SERVER_SYNC);
            connect.setText(wanted == DataSourceMode.OFFLINE_DEMO ? "Use the offline demo" : "Connect");
        };
        ToggleGroup group = new ToggleGroup();
        HBox choices = new HBox(12,
                source(group, DataSourceMode.OFFLINE_DEMO, "Offline demo", "Sample matches on this\ncomputer, forgotten when\nyou close the app", update),
                source(group, DataSourceMode.SERVER_SYNC, "Ticket server", "Live seats, shared with\nthe phone app", update),
                source(group, DataSourceMode.DIRECT_JDBC, "MySQL database", "Talks to the database\ndirectly", update));
        update.run();
        connect.setOnAction(e -> {
            Parts.show(connectionError, false);
            asked = wanted;
            config = new DatabaseConfig(jdbc.getText().trim(), user.getText().trim(), pass.getText(),
                    config.getServerPort(), server.getText().trim(), wanted.name());
            connect.setDisable(true);
            connect.setText("Connecting");
            controller.connectAsync(wanted, config);
        });
        VBox all = new VBox(20, Parts.label("Where do seats come from?", "sheet-title"), choices, address, database,
                connectionError, connect, back("Back to the ground"));
        all.setMaxWidth(640);
        all.setAlignment(Pos.CENTER_LEFT);
        open(Showing.SOURCE, all);
    }

    /** New data came in; ends a wait for a connection whichever way it went. */
    void dataArrived() {
        if (asked == null) return;
        boolean reached = controller.getModel().getActiveMode() == asked;
        asked = null;
        connect.setDisable(false);
        connect.setText(wanted == DataSourceMode.OFFLINE_DEMO ? "Use the offline demo" : "Connect");
        if (reached) {
            close();
            return;
        }
        connectionError.setText("No answer from that address. Check it and that the server is running. "
                + "You are on the offline demo until then.");
        Parts.show(connectionError, true);
    }

    private ToggleButton source(ToggleGroup group, DataSourceMode mode, String title, String what, Runnable update) {
        VBox words = new VBox(6, Parts.label(title, "tile-strong"), Parts.label(what, "tile-quiet"));
        ToggleButton b = new ToggleButton();
        b.setGraphic(words);
        b.getStyleClass().setAll("toggle-button", "source-card");
        b.setAccessibleText(title + ". " + what.replace('\n', ' '));
        b.setToggleGroup(group);
        b.setSelected(wanted == mode);
        b.setPrefWidth(205);
        b.setOnAction(e -> {
            b.setSelected(true);
            wanted = mode;
            update.run();
        });
        return b;
    }

    // ------------------------------------------------------------------ small parts

    private Button back(String words) {
        Button b = Parts.button(words, "link", this::close);
        b.setGraphic(Parts.icon(Parts.BACK));
        return b;
    }

    private static Label quiet(String words) {
        Label l = Parts.label(words, "tile-quiet");
        l.setWrapText(true);
        return l;
    }

    private static Label error(String words) {
        Label l = Parts.label(words, "error");
        l.setWrapText(true);
        Parts.show(l, false);
        return l;
    }

    private static VBox field(String caption, TextField input, Label error) {
        Label l = Parts.label(caption, "tile-strong");
        l.setLabelFor(input);
        VBox box = new VBox(7, l, input);
        if (error != null) box.getChildren().add(error);
        HBox.setHgrow(box, Priority.ALWAYS);
        box.setMinWidth(Region.USE_COMPUTED_SIZE);
        return box;
    }
}
