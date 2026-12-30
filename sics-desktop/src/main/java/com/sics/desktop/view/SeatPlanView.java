package com.sics.desktop.view;

import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.stadium.ViewScale;
import com.sics.core.text.DisplayText;
import javafx.scene.control.Label;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.ToIntFunction;

/**
 * One block of a stand seen from the pitch: front row at the bottom, every free seat in the colour of its view.
 * One tab stop; arrow keys walk from seat to seat.
 */
public final class SeatPlanView extends Region {

    private static final double LETTER_WIDTH = 24.0;
    private static final double MAX_CELL = 32.0;
    private static final double GAP = 3.0;

    private final Consumer<Seat> onPick;
    private final Consumer<Seat> onHover;
    private final ToIntFunction<Seat> view;
    private final List<List<Seat>> rows = new ArrayList<>();
    private final Map<Long, Region> cells = new LinkedHashMap<>();
    private final List<Label> letters = new ArrayList<>();
    private long chosenId = -1L;
    private long hoveredId = -1L;

    public SeatPlanView(Consumer<Seat> onPick, Consumer<Seat> onHover, ToIntFunction<Seat> view) {
        this.view = view;
        this.onPick = onPick;
        this.onHover = onHover;
        getStyleClass().add("seat-plan");
        setFocusTraversable(true);
        setAccessibleText("Seat plan. Use the arrow keys to choose a seat.");
        addEventHandler(KeyEvent.KEY_PRESSED, this::onKey);
    }

    /** Seats of a single block, in any order. */
    public void setSeats(List<Seat> blockSeats) {
        rows.clear();
        cells.clear();
        letters.clear();
        getChildren().clear();
        Map<String, List<Seat>> byRow = new LinkedHashMap<>();
        for (Seat s : blockSeats) {
            byRow.computeIfAbsent(s.getRowLabel(), k -> new ArrayList<>()).add(s);
        }
        for (Map.Entry<String, List<Seat>> e : byRow.entrySet()) {
            rows.add(e.getValue());
            Label letter = new Label(e.getKey());
            letter.getStyleClass().add("plan-letter");
            letters.add(letter);
            getChildren().add(letter);
            for (Seat s : e.getValue()) {
                Region cell = new Region();
                cell.getStyleClass().add("plan-seat");
                boolean taken = s.getStatus() == SeatStatus.BOOKED;
                cell.getStyleClass().add(taken ? "plan-taken" : "plan-free");
                if (!taken) {
                    cell.setStyle("-seat: " + ViewScale.css(view.applyAsInt(s)) + ";");
                    cell.setOnMouseClicked(ev -> {
                        if (ev.getButton() == MouseButton.PRIMARY) {
                            requestFocus();
                            onPick.accept(s);
                        }
                    });
                }
                cell.setOnMouseEntered(ev -> onHover.accept(s));
                cell.setOnMouseExited(ev -> onHover.accept(null));
                cells.put(s.getId(), cell);
                getChildren().add(cell);
            }
        }
        chosenId = -1L;
        hoveredId = -1L;
        // The plan is often rebuilt from a click inside it, when the next layout pass may skip it
        if (getWidth() > 0) layoutChildren();
        requestLayout();
    }

    public void mark(Seat chosen, Seat hovered) {
        long nextChosen = chosen == null ? -1L : chosen.getId();
        long nextHover = hovered == null ? -1L : hovered.getId();
        if (nextChosen != chosenId) {
            style(chosenId, "plan-chosen", false);
            style(nextChosen, "plan-chosen", true);
            chosenId = nextChosen;
            if (chosen != null) {
                setAccessibleText("Row " + chosen.getRowLabel() + ", seat " + chosen.getSeatNumber() + ", "
                        + DisplayText.taka(chosen.getPriceBdt()));
            }
        }
        if (nextHover != hoveredId) {
            style(hoveredId, "plan-hover", false);
            style(nextHover, "plan-hover", true);
            hoveredId = nextHover;
        }
    }

    private void style(long id, String name, boolean on) {
        Region cell = cells.get(id);
        if (cell == null) return;
        cell.getStyleClass().remove(name);
        if (on) cell.getStyleClass().add(name);
    }

    private void onKey(KeyEvent e) {
        int dr = 0;
        int dc = 0;
        switch (e.getCode()) {
            case UP -> dr = 1;
            case DOWN -> dr = -1;
            case LEFT -> dc = -1;
            case RIGHT -> dc = 1;
            default -> {
                return;
            }
        }
        e.consume();
        if (rows.isEmpty()) return;
        int r = 0;
        int c = rows.get(0).size() / 2;
        boolean known = false;
        for (int i = 0; i < rows.size() && !known; i++) {
            for (int j = 0; j < rows.get(i).size(); j++) {
                if (rows.get(i).get(j).getId() == chosenId) {
                    r = i;
                    c = j;
                    known = true;
                    break;
                }
            }
        }
        if (!known) {
            dr = 0;
            dc = 0;
        }
        int step = dc != 0 ? dc : 1;
        r += dr;
        c += dc;
        // Walk over seats that are taken
        while (r >= 0 && r < rows.size() && c >= 0 && c < rows.get(r).size()) {
            Seat s = rows.get(r).get(c);
            if (s.getStatus() == SeatStatus.AVAILABLE) {
                onPick.accept(s);
                return;
            }
            if (dr != 0) r += dr; else c += step;
        }
    }

    private int columns() {
        return rows.stream().mapToInt(List::size).max().orElse(1);
    }

    private double cellSize(double width) {
        int cols = columns();
        return Math.min(MAX_CELL, Math.floor((width - LETTER_WIDTH - (cols - 1) * GAP) / cols));
    }

    @Override
    protected double computePrefHeight(double width) {
        double cell = cellSize(width > 0 ? width : 316.0);
        return rows.isEmpty() ? 0 : rows.size() * (cell + GAP) - GAP;
    }

    @Override
    protected double computePrefWidth(double height) {
        return 316.0;
    }

    @Override
    protected void layoutChildren() {
        double cell = cellSize(getWidth());
        double used = columns() * (cell + GAP) - GAP;
        double left = LETTER_WIDTH + Math.max(0, (getWidth() - LETTER_WIDTH - used) / 2.0);
        for (int r = 0; r < rows.size(); r++) {
            double y = (rows.size() - 1 - r) * (cell + GAP);
            letters.get(r).resizeRelocate(0, y, LETTER_WIDTH, cell);
            List<Seat> row = rows.get(r);
            for (int c = 0; c < row.size(); c++) {
                cells.get(row.get(c).getId()).resizeRelocate(left + c * (cell + GAP), y, cell, cell);
            }
        }
    }
}
