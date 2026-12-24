package com.atul.musicplayer.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.atul.musicplayer.App;
import com.atul.musicplayer.MPPreferences;
import com.atul.musicplayer.R;
import com.atul.musicplayer.helper.MusicLibraryHelper;
import com.atul.musicplayer.listener.MusicSelectListener;
import com.atul.musicplayer.model.Music;
import com.bumptech.glide.Glide;
import com.google.android.material.card.MaterialCardView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class SongsAdapter extends RecyclerView.Adapter<SongsAdapter.MyViewHolder> {

    public final MusicSelectListener listener;
    private final List<Music> musicList;
    private final boolean state;

    public SongsAdapter(MusicSelectListener listener, List<Music> musics) {
        this.listener = listener;
        this.musicList = musics;
        this.state = MPPreferences.getAlbumRequest(App.getContext());
    }

    @NonNull
    @Override
    public MyViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_songs, parent, false);
        return new MyViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MyViewHolder holder, int position) {
        Music music = musicList.get(position);

        holder.songName.setText(music.title);
        holder.albumName.setText(
                String.format(Locale.getDefault(), "%s • %s",
                        music.artist,
                        music.album)
        );

        holder.songDuration.setText(MusicLibraryHelper.formatDurationTimeStyle(music.duration));
        holder.songDate.setVisibility(music.dateAdded == -1 ? View.GONE : View.VISIBLE);
        if (music.dateAdded != -1)
            holder.songDate.setText(MusicLibraryHelper.formatDate(music.dateAdded));

        if (state) {
            if (!music.albumArt.isEmpty()) {
                Glide.with(holder.albumArt.getContext())
                        .load(music.albumArt)
                        .placeholder(R.drawable.ic_album_art)
                        .into(holder.albumArt);
            } else {
                holder.albumArt.setImageResource(R.drawable.ic_album_art);
            }
        } else {
            holder.albumArtLayout.setVisibility(View.GONE);
        }
    }

    @Override
    public int getItemCount() {
        return musicList.size();
    }

    public class MyViewHolder extends RecyclerView.ViewHolder {

        private final TextView songName;
        private final TextView albumName;
        private final TextView songDuration;
        private final TextView songDate;
        private final ImageView albumArt;
        private final MaterialCardView albumArtLayout;

        public MyViewHolder(@NonNull View itemView) {
            super(itemView);

            albumArt = itemView.findViewById(R.id.album_art);
            songDuration = itemView.findViewById(R.id.song_duration);
            songDate = itemView.findViewById(R.id.song_date);
            songName = itemView.findViewById(R.id.song_name);
            albumName = itemView.findViewById(R.id.song_album);
            albumArtLayout = itemView.findViewById(R.id.album_art_layout);


            itemView.findViewById(R.id.root_layout).setOnClickListener(v -> {
                        int position = getAdapterPosition();
                        if (listener == null || position < 0 || position >= musicList.size()) return;

                        List<Music> toPlay = new ArrayList<>();
                        boolean autoPlay = MPPreferences.getAutoPlay(itemView.getContext());
                        if (autoPlay) {
                            toPlay.addAll(musicList.subList(position, musicList.size()));
                        } else {
                            toPlay.add(musicList.get(position));
                        }
                        listener.playQueue(toPlay, false);
                    }
            );
        }
    }
}
