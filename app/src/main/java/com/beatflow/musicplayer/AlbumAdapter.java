package com.beatflow.musicplayer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.ArrayList;

public class AlbumAdapter extends ArrayAdapter<Album> {

    public AlbumAdapter(Context context, ArrayList<Album> albums) {
        super(context, 0, albums);
    }

    @Override
    public View getView(int position, View convertView,
                        ViewGroup parent) {

        // Reuse existing view for better performance
        if (convertView == null) {

            convertView = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_album, parent, false);
        }

        // Get current album
        Album album = getItem(position);

        // Initialize album card components
        TextView albumName =
                convertView.findViewById(R.id.albumName);

        TextView albumSongCount =
                convertView.findViewById(R.id.albumSongCount);

        // Display album information
        if (album != null) {

            albumName.setText(album.getName());

            int songCount = album.getSongCount();

            if (songCount == 1) {

                albumSongCount.setText("1 song");

            } else {

                albumSongCount.setText(songCount + " songs");
            }
        }

        return convertView;
    }
}