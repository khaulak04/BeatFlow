package com.beatflow.musicplayer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Locale;

public class SongAdapter extends ArrayAdapter<Song> {

    public SongAdapter(Context context, ArrayList<Song> songs) {
        super(context, 0, songs);
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {

        if (convertView == null) {
            convertView = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_song, parent, false);
        }

        Song song = getItem(position);

        TextView title = convertView.findViewById(R.id.itemSongTitle);
        TextView artist = convertView.findViewById(R.id.itemArtistName);
        TextView duration = convertView.findViewById(R.id.itemSongDuration);

        if (song != null) {
            title.setText(song.getTitle());
            artist.setText(song.getArtist());
            duration.setText(formatDuration(song.getDuration()));
        }

        return convertView;
    }

    private String formatDuration(long duration) {

        long totalSeconds = duration / 1000;
        long minutes = totalSeconds / 60;
        long seconds = totalSeconds % 60;

        return String.format(Locale.getDefault(),
                "%02d:%02d", minutes, seconds);
    }
}