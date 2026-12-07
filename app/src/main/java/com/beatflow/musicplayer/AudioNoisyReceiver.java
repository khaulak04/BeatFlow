package com.beatflow.musicplayer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.media.AudioManager;

public class AudioNoisyReceiver extends BroadcastReceiver {

    private final MusicService musicService;

    // Constructor
    public AudioNoisyReceiver(MusicService musicService) {

        this.musicService = musicService;
    }

    @Override
    public void onReceive(Context context, Intent intent) {

        if (intent == null) {
            return;
        }

        String action = intent.getAction();

        // Detect headphone or Bluetooth audio disconnection
        if (AudioManager.ACTION_AUDIO_BECOMING_NOISY.equals(action)) {

            if (musicService != null) {

                musicService.pause();
            }
        }
    }
}