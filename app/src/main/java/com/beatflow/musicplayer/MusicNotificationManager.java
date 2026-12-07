package com.beatflow.musicplayer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class MusicNotificationManager {

    public static final String CHANNEL_ID =
            "beatflow_music_channel";

    public static final int NOTIFICATION_ID = 1001;

    public static final String ACTION_PREVIOUS =
            "com.beatflow.musicplayer.PREVIOUS";

    public static final String ACTION_PLAY_PAUSE =
            "com.beatflow.musicplayer.PLAY_PAUSE";

    public static final String ACTION_NEXT =
            "com.beatflow.musicplayer.NEXT";

    private final Context context;

    private final MusicService musicService;

    private final NotificationManager notificationManager;

    public MusicNotificationManager(
            Context context,
            MusicService musicService) {

        this.context = context;

        this.musicService = musicService;

        notificationManager =
                (NotificationManager) context.getSystemService(
                        Context.NOTIFICATION_SERVICE
                );

        createNotificationChannel();
    }

    // Create notification channel
    private void createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            NotificationChannel channel =
                    new NotificationChannel(
                            CHANNEL_ID,
                            "BeatFlow Music Playback",
                            NotificationManager.IMPORTANCE_LOW
                    );

            channel.setDescription(
                    "Music playback and player controls"
            );

            channel.setShowBadge(false);

            notificationManager.createNotificationChannel(channel);
        }
    }

    // Create music playback notification
    public Notification buildNotification() {

        Song song = musicService.getCurrentSong();

        boolean isPlaying = musicService.isPlaying();

        String title = song != null
                ? song.getTitle()
                : "BeatFlow";

        String artist = song != null
                ? song.getArtist()
                : "Select a song";

        if (artist == null
                || artist.trim().isEmpty()
                || artist.equalsIgnoreCase("<unknown>")) {

            artist = "Unknown Artist";
        }

        // Open BeatFlow when notification is tapped
        Intent openAppIntent =
                new Intent(context, MainActivity.class);

        openAppIntent.setFlags(
                Intent.FLAG_ACTIVITY_SINGLE_TOP
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );

        PendingIntent openAppPendingIntent =
                PendingIntent.getActivity(
                        context,
                        0,
                        openAppIntent,
                        PendingIntent.FLAG_UPDATE_CURRENT
                                | PendingIntent.FLAG_IMMUTABLE
                );

        // Previous song action
        Notification.Action previousAction =
                new Notification.Action.Builder(
                        android.R.drawable.ic_media_previous,
                        "Previous",
                        createActionIntent(ACTION_PREVIOUS, 1)
                ).build();

        // Play or pause action
        Notification.Action playPauseAction =
                new Notification.Action.Builder(
                        isPlaying
                                ? android.R.drawable.ic_media_pause
                                : android.R.drawable.ic_media_play,
                        isPlaying ? "Pause" : "Play",
                        createActionIntent(ACTION_PLAY_PAUSE, 2)
                ).build();

        // Next song action
        Notification.Action nextAction =
                new Notification.Action.Builder(
                        android.R.drawable.ic_media_next,
                        "Next",
                        createActionIntent(ACTION_NEXT, 3)
                ).build();

        Notification.Builder builder;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            builder = new Notification.Builder(
                    context,
                    CHANNEL_ID
            );

        } else {

            builder = new Notification.Builder(context);
        }

        // Configure MediaStyle
        Notification.MediaStyle mediaStyle =
                new Notification.MediaStyle()
                        .setShowActionsInCompactView(0, 1, 2);

        if (musicService.getMediaSessionToken() != null) {

            mediaStyle.setMediaSession(
                    musicService.getMediaSessionToken()
            );
        }

        return builder

                .setSmallIcon(android.R.drawable.ic_media_play)

                .setContentTitle(title)

                .setContentText(artist)

                .setContentIntent(openAppPendingIntent)

                .setVisibility(Notification.VISIBILITY_PUBLIC)

                .setCategory(Notification.CATEGORY_TRANSPORT)

                .setOnlyAlertOnce(true)

                .setShowWhen(false)

                .setOngoing(isPlaying)

                .addAction(previousAction)

                .addAction(playPauseAction)

                .addAction(nextAction)

                .setStyle(mediaStyle)

                .build();
    }

    // Create intent for notification buttons
    private PendingIntent createActionIntent(
            String action,
            int requestCode) {

        Intent intent =
                new Intent(context, MusicService.class);

        intent.setAction(action);

        return PendingIntent.getService(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );
    }

    // Refresh notification
    public void updateNotification() {

        notificationManager.notify(
                NOTIFICATION_ID,
                buildNotification()
        );
    }

    // Remove notification
    public void cancelNotification() {

        notificationManager.cancel(NOTIFICATION_ID);
    }
}