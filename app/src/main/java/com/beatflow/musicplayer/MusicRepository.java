package com.beatflow.musicplayer;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.MediaStore;

import java.util.ArrayList;

public class MusicRepository {

    private final Context context;

    public MusicRepository(Context context) {
        this.context = context;
    }

    public ArrayList<Song> getAllSongs() {

        ArrayList<Song> songs = new ArrayList<>();

        Uri collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI;

        String[] projection = {
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.ALBUM,
                MediaStore.Audio.Media.DURATION
        };

        String selection = MediaStore.Audio.Media.IS_MUSIC + " != 0";

        String sortOrder = MediaStore.Audio.Media.TITLE + " ASC";

        try (Cursor cursor = context.getContentResolver().query(
                collection,
                projection,
                selection,
                null,
                sortOrder
        )) {

            if (cursor != null) {

                int idColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Audio.Media._ID);

                int titleColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Audio.Media.TITLE);

                int artistColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Audio.Media.ARTIST);

                int albumColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Audio.Media.ALBUM);

                int durationColumn = cursor.getColumnIndexOrThrow(
                        MediaStore.Audio.Media.DURATION);

                while (cursor.moveToNext()) {

                    long id = cursor.getLong(idColumn);
                    String title = cursor.getString(titleColumn);
                    String artist = cursor.getString(artistColumn);
                    String album = cursor.getString(albumColumn);
                    long duration = cursor.getLong(durationColumn);

                    Uri songUri = ContentUris.withAppendedId(
                            collection, id);

                    Song song = new Song(
                            id,
                            title,
                            artist,
                            album,
                            duration,
                            songUri
                    );

                    songs.add(song);
                }
            }
        }

        return songs;
    }
}