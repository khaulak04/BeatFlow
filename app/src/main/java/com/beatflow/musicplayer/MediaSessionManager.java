package com.beatflow.musicplayer;

import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.media.MediaMetadata;
import android.media.session.MediaSession;
import android.media.session.PlaybackState;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

public class MediaSessionManager {

    private final MediaSession mediaSession;
    private final MusicService musicService;

    public MediaSessionManager(
            Context context,
            MusicService musicService) {

        this.musicService = musicService;

        mediaSession = new MediaSession(
                context,
                "BeatFlowMediaSession"
        );

        // Open BeatFlow when media controls are selected
        Intent intent = new Intent(
                context,
                MainActivity.class
        );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );

        PendingIntent pendingIntent =
                PendingIntent.getActivity(
                        context,
                        0,
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        mediaSession.setSessionActivity(pendingIntent);

        // Configure Android media controls
        mediaSession.setCallback(
                new MediaSession.Callback() {

                    @Override
                    public void onPlay() {

                        musicService.resume();
                    }

                    @Override
                    public void onPause() {

                        musicService.pause();
                    }

                    @Override
                    public void onSkipToNext() {

                        musicService.playNextSong();
                    }

                    @Override
                    public void onSkipToPrevious() {

                        musicService.playPreviousSong();
                    }

                    @Override
                    public void onSeekTo(long position) {

                        long safePosition = Math.max(
                                0,
                                Math.min(
                                        position,
                                        musicService.getDuration()
                                )
                        );

                        musicService.seekTo((int) safePosition);
                    }

                    @Override
                    public void onStop() {

                        musicService.pause();
                        musicService.seekTo(0);
                    }
                },
                new Handler(Looper.getMainLooper())
        );

        mediaSession.setActive(true);

        updatePlaybackState();
    }

    // Update current song information
    public void updateMetadata(Song song) {

        if (song == null) {

            mediaSession.setMetadata(null);

            return;
        }

        MediaMetadata metadata =
                new MediaMetadata.Builder()

                        .putString(
                                MediaMetadata.METADATA_KEY_TITLE,
                                song.getTitle()
                        )

                        .putString(
                                MediaMetadata.METADATA_KEY_ARTIST,
                                song.getArtist()
                        )

                        .putString(
                                MediaMetadata.METADATA_KEY_ALBUM,
                                song.getAlbum()
                        )

                        .putLong(
                                MediaMetadata.METADATA_KEY_DURATION,
                                song.getDuration()
                        )

                        .build();

        mediaSession.setMetadata(metadata);
    }

    // Synchronize Android playback controls
    public void updatePlaybackState() {

        boolean hasSong =
                musicService.getCurrentSong() != null;

        boolean isPlaying =
                musicService.isPlaying();

        int state;

        if (!hasSong) {

            state = PlaybackState.STATE_NONE;

        } else if (isPlaying) {

            state = PlaybackState.STATE_PLAYING;

        } else {

            state = PlaybackState.STATE_PAUSED;
        }

        long actions =
                PlaybackState.ACTION_PLAY
                        | PlaybackState.ACTION_PAUSE
                        | PlaybackState.ACTION_PLAY_PAUSE
                        | PlaybackState.ACTION_SKIP_TO_NEXT
                        | PlaybackState.ACTION_SKIP_TO_PREVIOUS
                        | PlaybackState.ACTION_SEEK_TO
                        | PlaybackState.ACTION_STOP;

        PlaybackState playbackState =
                new PlaybackState.Builder()

                        .setActions(actions)

                        .setState(
                                state,
                                musicService.getCurrentPosition(),
                                isPlaying ? 1.0f : 0.0f,
                                SystemClock.elapsedRealtime()
                        )

                        .build();

        mediaSession.setPlaybackState(playbackState);
    }

    // Provide session token for media notifications
    public MediaSession.Token getSessionToken() {

        return mediaSession.getSessionToken();
    }

    // Release MediaSession resources
    public void release() {

        mediaSession.setActive(false);

        mediaSession.setCallback(null);

        mediaSession.release();
    }
}