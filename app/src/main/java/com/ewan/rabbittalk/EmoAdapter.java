package com.ewan.rabbittalk;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

/** 이모티콘 고르는 격자 */
public class EmoAdapter extends RecyclerView.Adapter<EmoAdapter.VH> {

    public interface OnPick {
        void pick(String key);
    }

    private final OnPick onPick;
    private boolean dot = true;

    public EmoAdapter(OnPick onPick) {
        this.onPick = onPick;
    }

    public void setDot(boolean dot) {
        this.dot = dot;
        notifyDataSetChanged();
    }

    @Override
    public int getItemCount() {
        return Emo.LABELS.length;
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new VH(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_emo, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        String key = Emo.key(dot, pos);
        h.img.setImageDrawable(Emo.drawable(h.itemView.getContext(), key));
        h.img.setContentDescription(Emo.LABELS[pos]);
        h.img.setOnClickListener(v -> onPick.pick(key));
    }

    static class VH extends RecyclerView.ViewHolder {
        final ImageView img;

        VH(View v) {
            super(v);
            img = v.findViewById(R.id.img);
        }
    }
}
