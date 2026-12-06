package com.sics.android.view;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.sics.android.R;
import com.sics.android.controller.MobileBookingController;
import com.sics.core.model.Booking;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatStatus;
import com.sics.core.stadium.SeatIntelligenceEngine;

/** Fullscreen 3D OpenGL ES activity showcasing SICS sightlines, Smart Pick value engine, 6-Hit Sim, and booking. */
public final class Stadium3DActivity extends AppCompatActivity {

    private final MobileBookingController controller = new MobileBookingController();
    private StadiumGLSurfaceView glView;
    private TextView txtSeatInfo;
    private TextView txtSeatIntel;
    private TextView txtSeatPrice;
    private Button btnPreview3D;
    private Button btnBook;
    private Button btnToggleNight;
    private Button btnBallSim;
    private boolean ballSimActive;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_stadium_3d);

        glView = findViewById(R.id.glStadiumView);
        txtSeatInfo = findViewById(R.id.txtSeatInfo);
        txtSeatIntel = findViewById(R.id.txtSeatIntel);
        txtSeatPrice = findViewById(R.id.txtSeatPrice);
        btnPreview3D = findViewById(R.id.btnPreview3D);
        btnBook = findViewById(R.id.btnBookSeat);
        btnToggleNight = findViewById(R.id.btnToggleNight);
        btnBallSim = findViewById(R.id.btnBallSim);
        Button btnSmartPick = findViewById(R.id.btnSmartPick);
        Button btnBack = findViewById(R.id.btnBackOverview);

        StadiumGLRenderer renderer = glView.getRenderer();
        renderer.setNightMode(controller.getModel().isNightFloodlights());
        renderer.updateSeats(controller.getModel().getSeats(), controller.getModel().getSelectedSeat());

        if (controller.getModel().getSelectedSeat() != null) {
            renderer.flyToBlock(controller.getModel().getSelectedSeat());
        }

        glView.setSeatPickedListener(seat -> {
            com.sics.core.stadium.CameraMode mode = renderer.getCameraMode();
            Seat prev = controller.getModel().getSelectedSeat();
            controller.getModel().setSelectedSeat(seat);
            if (mode == com.sics.core.stadium.CameraMode.OVERVIEW || mode == com.sics.core.stadium.CameraMode.FLY_TO_OVERVIEW) {
                renderer.flyToBlock(seat);
            } else if (mode == com.sics.core.stadium.CameraMode.BLOCK_SELECT || mode == com.sics.core.stadium.CameraMode.FLY_TO_BLOCK) {
                if (prev != null && prev.getId() == seat.getId()) {
                    renderer.flyToSeat(seat);
                } else {
                    renderer.selectSeatInBlock(seat);
                }
            } else {
                renderer.flyToSeat(seat);
            }
            refreshBottomSheet();
        });

        btnBack.setOnClickListener(v -> {
            controller.getModel().setSelectedSeat(null);
            renderer.updateSeats(controller.getModel().getSeats(), null);
            renderer.flyToOverview();
            refreshBottomSheet();
        });

        btnToggleNight.setText(controller.getModel().isNightFloodlights() ? "Daylight" : "Night");
        btnToggleNight.setOnClickListener(v -> {
            boolean next = !controller.getModel().isNightFloodlights();
            controller.getModel().setNightFloodlights(next);
            renderer.setNightMode(next);
            btnToggleNight.setText(next ? "Daylight" : "Night");
            refreshBottomSheet();
        });

        btnSmartPick.setOnClickListener(v -> {
            final String[] labels = {"Best Sightline Overall", "Best Value  (≤ ৳ 600)", "Budget Best  (≤ ৳ 300)"};
            final int[] budgets = {0, 600, 300};
            new AlertDialog.Builder(this)
                    .setTitle("Smart Seat Recommender")
                    .setItems(labels, (d, which) -> {
                        SeatIntelligenceEngine.SeatReport best = controller.pickBestValueSeat(budgets[which]);
                        if (best != null) {
                            renderer.flyToBlock(best.getSeat());
                            refreshBottomSheet();
                            Toast.makeText(this, "Picked: " + best.compactSummary(), Toast.LENGTH_SHORT).show();
                        }
                    })
                    .show();
        });

        btnBallSim.setOnClickListener(v -> {
            ballSimActive = !ballSimActive;
            renderer.setBallSimActive(ballSimActive);
            btnBallSim.setText(ballSimActive ? "Stop Sim" : "6-Hit Sim");
        });

        btnPreview3D.setOnClickListener(v -> {
            Seat s = controller.getModel().getSelectedSeat();
            if (s != null) {
                renderer.flyToSeat(s);
            }
        });

        btnBook.setOnClickListener(v -> openBookingDialog());
        refreshBottomSheet();
    }

    @Override
    protected void onResume() {
        super.onResume();
        glView.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        glView.onPause();
    }

    private void refreshBottomSheet() {
        Seat s = controller.getModel().getSelectedSeat();
        if (s == null) {
            txtSeatInfo.setText("Tap any seat in 3D to zoom to block & inspect price");
            txtSeatIntel.setText("Or tap Smart Pick to auto-find optimal sightline value");
            txtSeatPrice.setText("৳200 – ৳2,000");
            btnPreview3D.setEnabled(false);
            btnBook.setEnabled(false);
            btnBook.setText("Select a Seat");
            return;
        }
        String tag = s.getStatus() == SeatStatus.BOOKED ? " [BOOKED]" : " [AVAILABLE]";
        txtSeatInfo.setText(s.summaryLabel() + tag);
        SeatIntelligenceEngine.SeatReport report = controller.analyzeSeat(s);
        txtSeatIntel.setText(report != null ? report.compactSummary() : "");
        txtSeatPrice.setText(s.formatPriceBdt());
        btnPreview3D.setEnabled(true);
        btnBook.setEnabled(s.getStatus() == SeatStatus.AVAILABLE);
        btnBook.setText(s.getStatus() == SeatStatus.AVAILABLE
                ? "Book Seat (" + s.formatPriceBdt() + ")"
                : "Already Booked");
    }

    private void openBookingDialog() {
        Seat seat = controller.getModel().getSelectedSeat();
        if (seat == null) return;

        View dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_booking, null);
        TextView summary = dialogView.findViewById(R.id.txtDialogSummary);
        EditText nameEdt = dialogView.findViewById(R.id.edtCustomerName);
        EditText phoneEdt = dialogView.findViewById(R.id.edtCustomerPhone);
        summary.setText(seat.summaryLabel() + "\nPrice: " + seat.formatPriceBdt());

        new AlertDialog.Builder(this)
                .setTitle("Confirm SICS Ticket")
                .setView(dialogView)
                .setPositiveButton("Confirm " + seat.formatPriceBdt(), (d, w) -> {
                    controller.bookSelectedSeat(
                            nameEdt.getText().toString(),
                            phoneEdt.getText().toString(),
                            new MobileBookingController.Callback<>() {
                                @Override
                                public void onSuccess(Booking booking) {
                                    glView.getRenderer().updateSeats(
                                            controller.getModel().getSeats(),
                                            controller.getModel().getSelectedSeat());
                                    refreshBottomSheet();
                                    new AlertDialog.Builder(Stadium3DActivity.this)
                                            .setTitle("Ticket Confirmed")
                                            .setMessage("Ref: " + booking.getBookingRef()
                                                    + "\nPaid: ৳" + String.format("%,d", booking.getPricePaidBdt()))
                                            .setPositiveButton("OK", null)
                                            .show();
                                }

                                @Override
                                public void onError(Throwable error) {
                                    Toast.makeText(Stadium3DActivity.this,
                                            "Booking failed: " + error.getMessage(),
                                            Toast.LENGTH_LONG).show();
                                }
                            });
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
}
