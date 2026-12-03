package com.beatflow.musicplayer;

import android.content.Context;
import android.media.MediaPlayer;

public class MusicPlayerManager {

    private MediaPlayer mediaPlayer;
    private final Context context;
    private Song currentSong;

    public MusicPlayerManager(Context context) {
        this.context = context.getApplicationContext();
    }

    // Play selected song
    public boolean playSong(Song song) {

        release();

        mediaPlayer = MediaPlayer.create(context, song.getUri());

        if (mediaPlayer != null) {
            currentSong = song;
            mediaPlayer.start();
            return true;
        }

        return false;
    }

    // Pause current song
    public void pause() {

        if (mediaPlayer != null && mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
        }
    }

    // Resume current song
    public void resume() {

        if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
            mediaPlayer.start();
        }
    }

    // Check playback status
    public boolean isPlaying() {

        return mediaPlayer != null && mediaPlayer.isPlaying();
    }

    // Get currently selected song
    public Song getCurrentSong() {

        return currentSong;
    }

    // Get current playback position
    public int getCurrentPosition() {

        if (mediaPlayer != null) {
            return mediaPlayer.getCurrentPosition();
        }

        return 0;
    }

    // Get total song duration
    public int getDuration() {

        if (mediaPlayer != null) {
            return mediaPlayer.getDuration();
        }

        return 0;
    }

    // Change playback position
    public void seekTo(int position) {

        if (mediaPlayer != null) {
            mediaPlayer.seekTo(position);
        }
    }

    // Detect when a song finishes
    public void setOnCompletionListener(
            MediaPlayer.OnCompletionListener listener) {

        if (mediaPlayer != null) {
            mediaPlayer.setOnCompletionListener(listener);
        }
    }

    // Release MediaPlayer resources
    public void release() {

        if (mediaPlayer != null) {
            mediaPlayer.release();
            mediaPlayer = null;
        }

        currentSong = null;
    }
}