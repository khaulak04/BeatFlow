package com.beatflow.musicplayer;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.PowerManager;
import android.util.Log;

public class MusicPlayerManager {

    private static final String TAG = "MusicPlayerManager";

    private MediaPlayer mediaPlayer;
    private final Context context;
    private Song currentSong;

    private MediaPlayer.OnCompletionListener completionListener;

    public MusicPlayerManager(Context context) {
        this.context = context.getApplicationContext();
    }

    // Play selected song
    public boolean playSong(Song song) {

        if (song == null) {
            return false;
        }

        release();

        try {

            mediaPlayer = new MediaPlayer();

            // Configure audio for music playback
            mediaPlayer.setAudioAttributes(
                    new AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(
                                    AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
            );

            // Keep CPU awake during playback
            mediaPlayer.setWakeMode(
                    context,
                    PowerManager.PARTIAL_WAKE_LOCK
            );

            mediaPlayer.setDataSource(context, song.getUri());

            mediaPlayer.setOnCompletionListener(completionListener);

            mediaPlayer.setOnErrorListener((mp, what, extra) -> {

                Log.e(TAG, "Playback error: " + what + ", " + extra);

                release();

                return true;
            });

            mediaPlayer.prepare();

            currentSong = song;

            mediaPlayer.start();

            return true;

        } catch (Exception e) {

            Log.e(TAG, "Unable to play song", e);

            release();

            return false;
        }
    }

    // Pause current song
    public void pause() {

        try {

            if (mediaPlayer != null && mediaPlayer.isPlaying()) {

                mediaPlayer.pause();
            }

        } catch (IllegalStateException e) {

            Log.e(TAG, "Unable to pause playback", e);
        }
    }

    // Resume current song
    public void resume() {

        try {

            if (mediaPlayer != null && !mediaPlayer.isPlaying()) {

                mediaPlayer.start();
            }

        } catch (IllegalStateException e) {

            Log.e(TAG, "Unable to resume playback", e);
        }
    }

    // Check playback status
    public boolean isPlaying() {

        try {

            return mediaPlayer != null && mediaPlayer.isPlaying();

        } catch (IllegalStateException e) {

            return false;
        }
    }

    // Get currently selected song
    public Song getCurrentSong() {

        return currentSong;
    }

    // Get current playback position
    public int getCurrentPosition() {

        try {

            if (mediaPlayer != null) {

                return mediaPlayer.getCurrentPosition();
            }

        } catch (IllegalStateException e) {

            Log.e(TAG, "Unable to get playback position", e);
        }

        return 0;
    }

    // Get total song duration
    public int getDuration() {

        try {

            if (mediaPlayer != null) {

                return mediaPlayer.getDuration();
            }

        } catch (IllegalStateException e) {

            Log.e(TAG, "Unable to get song duration", e);
        }

        return 0;
    }

    // Change playback position
    public void seekTo(int position) {

        try {

            if (mediaPlayer != null) {

                int safePosition = Math.max(
                        0,
                        Math.min(position, getDuration())
                );

                mediaPlayer.seekTo(safePosition);
            }

        } catch (IllegalStateException e) {

            Log.e(TAG, "Unable to seek", e);
        }
    }

    // Detect when a song finishes
    public void setOnCompletionListener(
            MediaPlayer.OnCompletionListener listener) {

        completionListener = listener;

        if (mediaPlayer != null) {

            mediaPlayer.setOnCompletionListener(listener);
        }
    }

    // Release MediaPlayer resources
    public void release() {

        if (mediaPlayer != null) {

            mediaPlayer.setOnCompletionListener(null);
            mediaPlayer.setOnErrorListener(null);

            mediaPlayer.release();

            mediaPlayer = null;
        }

        currentSong = null;
    }
}