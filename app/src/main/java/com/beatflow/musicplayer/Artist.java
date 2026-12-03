package com.beatflow.musicplayer;

import java.util.ArrayList;

public class Artist {

    private final String name;
    private final ArrayList<Song> songs;

    public Artist(String name) {

        this.name = name;
        this.songs = new ArrayList<>();
    }

    public String getName() {

        return name;
    }

    public ArrayList<Song> getSongs() {

        return new ArrayList<>(songs);
    }

    public void addSong(Song song) {

        if (song != null) {

            songs.add(song);
        }
    }

    public int getSongCount() {

        return songs.size();
    }
}