package com.sics.android.view;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.sics.android.R;
import com.sics.android.controller.MobileBookingController;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;

import java.util.ArrayList;
import java.util.List;

/** Entry activity displaying SICS matches, stand ticket prices (BDT), and launching the 3D view. */
public final class MainActivity extends AppCompatActivity {

    private final MobileBookingController controller = new MobileBookingController();
    private TextView txtStatus;
    private Spinner spinnerMatches;
    private StandAdapter standAdapter;
    private boolean updatingSpinner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        txtStatus = findViewById(R.id.txtConnectionStatus);
        spinnerMatches = findViewById(R.id.spinnerMatches);
        Button btnServer = findViewById(R.id.btnServerSettings);
        Button btnExplore = findViewById(R.id.btnExplore3D);
        RecyclerView recycler = findViewById(R.id.recyclerStands);

        recycler.setLayoutManager(new LinearLayoutManager(this));
        standAdapter = new StandAdapter(stand -> {
            Seat seat = controller.getModel().findFirstAvailableInStand(stand.getCode());
            controller.getModel().setSelectedSeat(seat);
            startActivity(new Intent(this, Stadium3DActivity.class));
        });
        recycler.setAdapter(standAdapter);

        btnExplore.setOnClickListener(v -> {
            controller.getModel().setSelectedSeat(null);
            startActivity(new Intent(this, Stadium3DActivity.class));
        });

        btnServer.setOnClickListener(v -> showServerDialog());

        spinnerMatches.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int pos, long id) {
                if (updatingSpinner) return;
                List<MatchEvent> matches = controller.getModel().getMatches();
                if (pos >= 0 && pos < matches.size()) {
                    controller.selectMatch(matches.get(pos), MainActivity.this::refreshUi);
                }
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });

        controller.connect(controller.getModel().getServerUrl(), this::refreshUi);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!controller.getModel().getMatches().isEmpty()) {
            refreshUi();
        }
    }

    private void refreshUi() {
        txtStatus.setText(controller.getModel().getStatusText());
        standAdapter.submitList(controller.getModel().getStands());

        List<MatchEvent> matches = controller.getModel().getMatches();
        List<String> titles = new ArrayList<>();
        int selectedIdx = 0;
        MatchEvent active = controller.getModel().getActiveMatch();
        for (int i = 0; i < matches.size(); i++) {
            titles.add(matches.get(i).getTitle());
            if (active != null && matches.get(i).getId() == active.getId()) {
                selectedIdx = i;
            }
        }
        updatingSpinner = true;
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, titles);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerMatches.setAdapter(adapter);
        if (!titles.isEmpty()) {
            spinnerMatches.setSelection(selectedIdx);
        }
        updatingSpinner = false;
    }

    private void showServerDialog() {
        EditText input = new EditText(this);
        input.setText(controller.getModel().getServerUrl());
        input.setHint("http://192.168.1.10:8080");
        new AlertDialog.Builder(this)
                .setTitle("SICS Server URL")
                .setMessage("Point to sics-server (MySQL JDBC bridge). Use http://10.0.2.2:8080 on Android Emulator.")
                .setView(input)
                .setPositiveButton("Connect", (d, w) ->
                        controller.connect(input.getText().toString(), this::refreshUi))
                .setNegativeButton("Cancel", null)
                .show();
    }
}
