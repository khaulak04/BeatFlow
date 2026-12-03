package com.beatflow.musicplayer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.TextView;

import java.util.ArrayList;

public class ArtistAdapter extends ArrayAdapter<Artist> {

    public ArtistAdapter(Context context, ArrayList<Artist> artists) {

        super(context, 0, artists);
    }

    @Override
    public View getView(int position, View convertView,
                        ViewGroup parent) {

        // Reuse existing view
        if (convertView == null) {

            convertView = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_artist, parent, false);
        }

        // Get current artist
        Artist artist = getItem(position);

        // Initialize artist row components
        TextView artistTitle =
                convertView.findViewById(R.id.itemArtistTitle);

        TextView artistSongCount =
                convertView.findViewById(R.id.artistSongCount);

        // Display artist information
        if (artist != null) {

            artistTitle.setText(artist.getName());

            int songCount = artist.getSongCount();

            if (songCount == 1) {

                artistSongCount.setText("1 song");

            } else {

                artistSongCount.setText(songCount + " songs");
            }
        }

        return convertView;
    }
}