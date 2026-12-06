package com.sics.android.view;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.sics.android.R;
import com.sics.core.model.StandSection;

import java.util.ArrayList;
import java.util.List;

/** Displays SICS stand categories with live availability and BDT ticket prices. */
public final class StandAdapter extends RecyclerView.Adapter<StandAdapter.StandHolder> {

    public interface OnStandClickListener {
        void onStandClick(StandSection stand);
    }

    private final List<StandSection> items = new ArrayList<>();
    private final OnStandClickListener listener;

    public StandAdapter(OnStandClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<StandSection> stands) {
        items.clear();
        items.addAll(stands);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public StandHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_stand_card, parent, false);
        return new StandHolder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull StandHolder holder, int position) {
        StandSection s = items.get(position);
        holder.name.setText(s.getDisplayName());
        holder.meta.setText(s.getCompassSide() + " • " + s.getAvailableSeats() + " / " + s.getTotalSeats() + " seats available");
        holder.price.setText("৳" + String.format("%,d", s.getPriceBdt()));
        holder.itemView.setOnClickListener(v -> listener.onStandClick(s));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class StandHolder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView meta;
        final TextView price;

        StandHolder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.txtStandName);
            meta = itemView.findViewById(R.id.txtStandMeta);
            price = itemView.findViewById(R.id.txtStandPrice);
        }
    }
}
