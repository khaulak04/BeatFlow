package com.beatflow.musicplayer;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.Locale;

public class SongAdapter extends ArrayAdapter<Song> {

    private final FavoritesManager favoritesManager;

    private OnFavoriteChangedListener favoriteChangedListener;

    // Listener for favorite status changes
    public interface OnFavoriteChangedListener {
        void onFavoriteChanged(Song song, boolean isFavorite);
    }

    // Constructor
    public SongAdapter(Context context, ArrayList<Song> songs) {

        super(context, 0, songs);

        favoritesManager = new FavoritesManager(context);
    }

    // Register favorite change listener
    public void setOnFavoriteChangedListener(
            OnFavoriteChangedListener listener) {

        this.favoriteChangedListener = listener;
    }

    @NonNull
    @Override
    public View getView(
            int position,
            View convertView,
            @NonNull ViewGroup parent) {

        if (convertView == null) {

            convertView = LayoutInflater.from(getContext())
                    .inflate(R.layout.item_song, parent, false);
        }

        Song song = getItem(position);

        TextView songTitle =
                convertView.findViewById(R.id.itemSongTitle);

        TextView artistName =
                convertView.findViewById(R.id.itemArtistName);

        TextView songDuration =
                convertView.findViewById(R.id.itemSongDuration);

        ImageButton btnFavorite =
                convertView.findViewById(R.id.btnFavorite);

        if (song != null) {

            // Display song title
            songTitle.setText(song.getTitle());

            // Handle missing artist information
            String artist = song.getArtist();

            if (artist == null
                    || artist.trim().isEmpty()
                    || artist.trim().equalsIgnoreCase("<unknown>")
                    || artist.trim().equalsIgnoreCase("unknown")) {

                artist = "Unknown Artist";
            }

            artistName.setText(artist);

            // Display formatted duration
            songDuration.setText(
                    formatDuration(song.getDuration())
            );

            // Display saved favorite status
            updateFavoriteIcon(
                    btnFavorite,
                    favoritesManager.isFavorite(song.getId())
            );

            // Handle favorite button click
            btnFavorite.setOnClickListener(v -> {

                boolean isFavorite =
                        favoritesManager.toggleFavorite(song.getId());

                updateFavoriteIcon(btnFavorite, isFavorite);

                // Notify MainActivity
                if (favoriteChangedListener != null) {

                    favoriteChangedListener.onFavoriteChanged(
                            song,
                            isFavorite
                    );
                }
            });

        } else {

            btnFavorite.setOnClickListener(null);
            updateFavoriteIcon(btnFavorite, false);
        }

        return convertView;
    }

    // Update heart icon
    private void updateFavoriteIcon(
            ImageButton button,
            boolean isFavorite) {

        if (isFavorite) {

            button.setImageResource(
                    R.drawable.ic_favorite_filled
            );

            button.setContentDescription(
                    "Remove from favorites"
            );

        } else {

            button.setImageResource(
                    R.drawable.ic_favorite_border
            );

            button.setContentDescription(
                    "Add to favorites"
            );
        }
    }

    // Convert milliseconds into minutes and seconds
    private String formatDuration(long duration) {

        long totalSeconds = duration / 1000;

        long minutes = totalSeconds / 60;

        long seconds = totalSeconds % 60;

        return String.format(
                Locale.getDefault(),
                "%02d:%02d",
                minutes,
                seconds
        );
    }
}