package com.beatflow.musicplayer;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

public class AudioFocusManager {

    private final AudioManager audioManager;

    private AudioFocusRequest audioFocusRequest;

    private final AudioManager.OnAudioFocusChangeListener
            focusChangeListener;

    private boolean hasAudioFocus = false;

    // Audio focus callbacks
    public interface AudioFocusListener {

        void onFocusGained();

        void onFocusLost();

        void onFocusLostTransient();

        void onDuck();
    }

    // Constructor
    public AudioFocusManager(
            Context context,
            AudioFocusListener listener) {

        audioManager = (AudioManager)
                context.getSystemService(Context.AUDIO_SERVICE);

        focusChangeListener = focusChange -> {

            switch (focusChange) {

                case AudioManager.AUDIOFOCUS_GAIN:

                    hasAudioFocus = true;

                    listener.onFocusGained();

                    break;

                case AudioManager.AUDIOFOCUS_LOSS:

                    hasAudioFocus = false;

                    listener.onFocusLost();

                    break;

                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT:

                    hasAudioFocus = false;

                    listener.onFocusLostTransient();

                    break;

                case AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK:

                    listener.onDuck();

                    break;
            }
        };

        // Configure audio focus for Android 8 and above
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            AudioAttributes audioAttributes =
                    new AudioAttributes.Builder()

                            .setUsage(AudioAttributes.USAGE_MEDIA)

                            .setContentType(
                                    AudioAttributes.CONTENT_TYPE_MUSIC
                            )

                            .build();

            audioFocusRequest =
                    new AudioFocusRequest.Builder(
                            AudioManager.AUDIOFOCUS_GAIN
                    )

                            .setAudioAttributes(audioAttributes)

                            .setAcceptsDelayedFocusGain(false)

                            .setWillPauseWhenDucked(true)

                            .setOnAudioFocusChangeListener(
                                    focusChangeListener,
                                    new Handler(Looper.getMainLooper())
                            )

                            .build();
        }
    }

    // Request audio focus before playing music
    public boolean requestAudioFocus() {

        if (hasAudioFocus) {
            return true;
        }

        int result;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            result = audioManager.requestAudioFocus(
                    audioFocusRequest
            );

        } else {

            result = audioManager.requestAudioFocus(
                    focusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
            );
        }

        hasAudioFocus =
                result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED;

        return hasAudioFocus;
    }

    // Release audio focus
    public void abandonAudioFocus() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {

            audioManager.abandonAudioFocusRequest(
                    audioFocusRequest
            );

        } else {

            audioManager.abandonAudioFocus(
                    focusChangeListener
            );
        }

        hasAudioFocus = false;
    }

    // Check current audio focus status
    public boolean hasAudioFocus() {

        return hasAudioFocus;
    }
}