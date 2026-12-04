package com.eman.fivemore;

import android.content.Context;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.media3.common.MediaItem;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.ui.PlayerView;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;

public class ReelAdapter extends RecyclerView.Adapter<ReelAdapter.Holder> {

    private final int[] rawIds;
    private final String pkg;
    private final Set<Holder> attached = new HashSet<>();
    private int current = 0;
    private boolean active = false;

    public ReelAdapter(Context ctx, int[] rawIds) {
        this.rawIds = rawIds;
        this.pkg = ctx.getPackageName();
    }

    static class Holder extends RecyclerView.ViewHolder {
        final PlayerView playerView;
        ExoPlayer player;

        Holder(View v) {
            super(v);
            playerView = v.findViewById(R.id.playerView);
        }
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_reel, parent, false);
        return new Holder(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        // nothing to bind: the player is created when the page is attached
    }

    @Override
    public void onViewAttachedToWindow(@NonNull Holder h) {
        super.onViewAttachedToWindow(h);
        int pos = h.getBindingAdapterPosition();
        if (pos == RecyclerView.NO_POSITION || rawIds.length == 0) return;
        release(h);

        Uri uri = Uri.parse("android.resource://" + pkg + "/" + rawIds[pos % rawIds.length]);
        h.player = new ExoPlayer.Builder(h.itemView.getContext()).build();
        h.player.setMediaItem(MediaItem.fromUri(uri));
        h.player.setRepeatMode(Player.REPEAT_MODE_ONE); // loops
        h.player.prepare();
        h.playerView.setPlayer(h.player);
        attached.add(h);
        refresh();
    }

    @Override
    public void onViewDetachedFromWindow(@NonNull Holder h) {
        super.onViewDetachedFromWindow(h);
        release(h);
        attached.remove(h);
    }

    private void release(Holder h) {
        if (h.player != null) {
            h.playerView.setPlayer(null);
            h.player.release();
            h.player = null;
        }
    }

    /** Which page is on screen. */
    public void setCurrent(int position) {
        current = position;
        refresh();
    }

    /** false = pause everything (app in background or locked). */
    public void setActive(boolean isActive) {
        active = isActive;
        refresh();
    }

    private void refresh() {
        for (Holder h : attached) {
            if (h.player != null) {
                h.player.setPlayWhenReady(active && h.getBindingAdapterPosition() == current);
            }
        }
    }

    public void releaseAll() {
        for (Holder h : new ArrayList<>(attached)) release(h);
        attached.clear();
    }

    @Override
    public int getItemCount() {
        return rawIds.length == 0 ? 0 : rawIds.length * 1000; // endless scroll
    }
}