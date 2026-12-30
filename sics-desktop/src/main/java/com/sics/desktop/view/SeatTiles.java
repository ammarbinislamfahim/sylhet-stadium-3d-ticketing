package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.stadium.SeatIntelligenceEngine;
import com.sics.core.stadium.StadiumShot;
import com.sics.core.stadium.StadiumShots;
import com.sics.core.stadium.ViewScale;
import com.sics.core.text.DisplayText;
import com.sics.desktop.controller.MainController;
import com.sics.desktop.model.LightingMode;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.ImageView;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Beside the stand: its seats coloured by view, and what the chosen seat is like. */
final class SeatTiles extends VBox {

    static final double WIDTH = 344.0;
    private static final double PHOTO = 148.0;

    private final MainController controller;
    private final PictureStore pictures;
    private final Segments blocks = new Segments();
    private final SeatPlanView plan;
    private final ScoreRing ring = new ScoreRing(100, 10);
    private final Label verdict = Parts.label("", "tile-strong");
    private final Label angle = Parts.label("", "tile-quiet");
    private final GroundPlan ground = new GroundPlan(137, 112);
    private final Label distance = Parts.label("", "tile-strong");
    private final Label cover = Parts.label("", "tile-quiet");
    private final ImageView photo = new ImageView();
    private final Button photoButton = new Button();
    private final HBox pair;
    private final Label taken = Parts.label("", "notice");
    private final Glass takenTile;
    private String standShown = "";
    private String blockShown = "";
    private List<Seat> seatsShown = List.of();

    SeatTiles(MainController controller, StadiumPictureView picture) {
        this.controller = controller;
        this.pictures = picture.getPictures();
        this.plan = new SeatPlanView(controller::pickSeatOnPlan, controller::hoverSeat,
                s -> controller.analyzeSeat(s).getSightlineScore());
        getStyleClass().add("tiles");
        setPickOnBounds(false);
        setMinWidth(WIDTH);
        setMaxWidth(WIDTH);
        setMaxHeight(USE_PREF_SIZE);
        setSpacing(10);

        Region scale = new Region();
        scale.getStyleClass().add("scale");
        StringBuilder colours = new StringBuilder("-fx-background-color: linear-gradient(to right");
        for (int c : ViewScale.stops()) colours.append(String.format(", #%06x", c));
        scale.setStyle(colours.append(");").toString());
        HBox.setHgrow(scale, Priority.ALWAYS);
        HBox legend = new HBox(10, Parts.label("Fair view", "tile-quiet"), scale, Parts.label("Best view", "tile-quiet"));
        legend.setAlignment(Pos.CENTER);
        Label front = Parts.label("Pitch side", "pitch-side");
        front.setMaxWidth(Double.MAX_VALUE);
        front.setAlignment(Pos.CENTER);
        VBox map = new VBox(12, blocks, new VBox(7, plan, front), legend);
        map.getStyleClass().add("tile");

        taken.setWrapText(true);
        StackPane.setAlignment(taken, Pos.CENTER_LEFT);
        takenTile = new Glass(picture, 22, taken);

        VBox scoreWords = new VBox(verdict, angle);
        VBox score = new VBox(12, ring, scoreWords);
        score.getStyleClass().add("tile");
        angle.setWrapText(true);
        VBox lie = new VBox(6, ground, new VBox(distance, cover));
        lie.getStyleClass().add("tile");
        cover.setWrapText(true);
        Glass left = new Glass(picture, 22, score);
        Glass right = new Glass(picture, 22, lie);
        for (Glass g : new Glass[]{left, right}) {
            g.setMinWidth((WIDTH - 10) / 2.0);
            g.setMaxWidth((WIDTH - 10) / 2.0);
        }
        pair = new HBox(10, left, right);

        photo.setClip(Parts.rounded(WIDTH, PHOTO, 22));
        Label sit = Parts.label("Sit here and look", "photo-words");
        StackPane.setAlignment(sit, Pos.BOTTOM_LEFT);
        photoButton.setGraphic(new StackPane(photo, sit));
        photoButton.getStyleClass().setAll("button", "photo-button");
        photoButton.setAccessibleText("Sit here and look at the pitch");
        photoButton.setOnAction(e -> controller.previewSelectedSeatIn3D());

        getChildren().addAll(new Glass(picture, 22, map), takenTile, pair, photoButton);
    }

    String blockShown() { return blockShown; }

    void setNotice(String words) {
        taken.setText(words == null ? "" : words);
    }

    /** Shows this stand; seats are read again when they changed. */
    void refresh(String standCode, boolean tall) {
        List<Seat> inStand = controller.getModel().getSeats().stream()
                .filter(s -> s.getStandCode().equals(standCode)).toList();
        if (inStand.isEmpty()) return;
        Seat chosen = controller.getModel().getSelectedSeat();
        Map<String, List<Seat>> byBlock = new LinkedHashMap<>();
        for (Seat s : inStand) byBlock.computeIfAbsent(s.getBlockLabel(), k -> new java.util.ArrayList<>()).add(s);
        String block = chosen != null ? chosen.getBlockLabel() : controller.getCamera().currentShot().getBlockLabel();
        if (!byBlock.containsKey(block)) block = byBlock.containsKey(blockShown) ? blockShown
                : MainController.middleOf(inStand).getBlockLabel();
        if (!standShown.equals(standCode) || !seatsShown.equals(inStand)) {
            blocks.clear();
            for (Map.Entry<String, List<Seat>> e : byBlock.entrySet()) {
                blocks.add(e.getKey(), null, e.getKey().equals(block), () -> controller.lookAtBlock(e.getValue()))
                        .setAccessibleText("Block " + e.getKey());
            }
            blockShown = "";
        }
        if (!blockShown.equals(block)) {
            plan.setSeats(byBlock.get(block));
            blocks.select(block);
        }
        standShown = standCode;
        seatsShown = inStand;
        blockShown = block;
        refreshSeat(tall);
    }

    void refreshSeat(boolean tall) {
        Seat chosen = controller.getModel().getSelectedSeat();
        plan.mark(chosen, controller.getModel().getHoveredSeat());
        Parts.show(takenTile, !taken.getText().isEmpty());
        Parts.show(pair, chosen != null);
        Parts.show(photoButton, chosen != null && tall);
        if (chosen == null) return;
        SeatIntelligenceEngine.SeatReport report = controller.analyzeSeat(chosen);
        boolean dark = controller.getModel().getLightingMode() == LightingMode.FLOODLIT_NIGHT;
        ring.setScore(report.getSightlineScore(), true);
        verdict.setText(ViewScale.inWords(report.getSightlineScore()) + " view");
        angle.setText(DisplayText.angle(report));
        ground.show(chosen, report.getSightlineScore(), dark);
        distance.setText(Math.round(report.getDistanceMeters()) + " m away");
        cover.setText(DisplayText.cover(report));
        StadiumShot from = StadiumShots.fromBlock(chosen.getBlockLabel());
        if (from != null) Parts.cover(photo, pictures.small(from, dark, 760), WIDTH, PHOTO);
    }
}
