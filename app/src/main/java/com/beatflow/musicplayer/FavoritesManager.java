package com.beatflow.musicplayer;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.HashSet;
import java.util.Set;

public class FavoritesManager {

    private static final String PREF_NAME = "BeatFlowFavorites";
    private static final String KEY_FAVORITES = "favorite_songs";

    private final SharedPreferences preferences;

    public FavoritesManager(Context context) {

        preferences = context.getSharedPreferences(
                PREF_NAME,
                Context.MODE_PRIVATE
        );
    }

    // Retrieve all favorite song IDs
    public Set<String> getFavorites() {

        return new HashSet<>(
                preferences.getStringSet(
                        KEY_FAVORITES,
                        new HashSet<>()
                )
        );
    }

    // Check whether a song is a favorite
    public boolean isFavorite(long songId) {

        return getFavorites().contains(
                String.valueOf(songId)
        );
    }

    // Add a song to favorites
    public void addFavorite(long songId) {

        Set<String> favorites = getFavorites();

        favorites.add(String.valueOf(songId));

        saveFavorites(favorites);
    }

    // Remove a song from favorites
    public void removeFavorite(long songId) {

        Set<String> favorites = getFavorites();

        favorites.remove(String.valueOf(songId));

        saveFavorites(favorites);
    }

    // Toggle favorite status
    public boolean toggleFavorite(long songId) {

        if (isFavorite(songId)) {

            removeFavorite(songId);

            return false;

        } else {

            addFavorite(songId);

            return true;
        }
    }

    // Save favorites in local storage
    private void saveFavorites(Set<String> favorites) {

        preferences.edit()
                .putStringSet(KEY_FAVORITES, favorites)
                .apply();
    }
}