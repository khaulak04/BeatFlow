package com.beatflow.musicplayer;

import android.app.Service;
import android.content.Intent;
import android.content.IntentFilter;
import android.media.AudioManager;
import androidx.core.content.ContextCompat;
import android.os.Binder;
import android.os.Handler;
import android.os.Looper;
import android.os.IBinder;
import android.media.session.MediaSession;
import android.util.Log;

import java.util.ArrayList;
import java.util.Random;

public class MusicService extends Service {

    private static final String TAG = "BeatFlowMusicService";

    private MusicPlayerManager musicPlayerManager;

    private MediaSessionManager mediaSessionManager;

    private MusicNotificationManager musicNotificationManager;

    private AudioFocusManager audioFocusManager;
    private AudioNoisyReceiver audioNoisyReceiver;
    private boolean noisyReceiverRegistered = false;
    private boolean resumeOnFocusGain = false;
    private boolean destroying = false;

    private boolean foregroundStarted = false;
    private static final long IDLE_TIMEOUT_MS = 5 * 60_000L;
    private final Handler idleHandler = new Handler(Looper.getMainLooper());
    private final Runnable idleCleanup = () -> {
        if (destroying || !foregroundStarted || resumeOnFocusGain
                || musicPlayerManager.isPlaying()) return;
        audioFocusManager.abandonAudioFocus();
        stopMusicForeground();
    };

    private void cancelIdleCleanup() {
        idleHandler.removeCallbacks(idleCleanup);
    }

    private void scheduleIdleCleanup() {
        cancelIdleCleanup();
        if (!destroying && foregroundStarted && !resumeOnFocusGain
                && !musicPlayerManager.isPlaying()) {
            idleHandler.postDelayed(idleCleanup, IDLE_TIMEOUT_MS);
        }
    }

    private final IBinder binder = new MusicBinder();

    private final ArrayList<Song> songList = new ArrayList<>();

    private final Random random = new Random();

    private final SleepTimerManager sleepTimerManager =
            new SleepTimerManager();

    private int currentSongIndex = -1;

    private boolean shuffleEnabled = false;

    public enum RepeatMode {
        OFF,
        ALL,
        ONE
    }

    private RepeatMode repeatMode = RepeatMode.OFF;

    // Connect MainActivity with MusicService
    public class MusicBinder extends Binder {

        public MusicService getService() {
            return MusicService.this;
        }
    }

    @Override
    public void onCreate() {

        super.onCreate();

        musicPlayerManager = new MusicPlayerManager(this);

        mediaSessionManager = new MediaSessionManager(
                this,
                this
        );

        musicNotificationManager =
                new MusicNotificationManager(
                        this,
                        this
                );

        audioFocusManager = new AudioFocusManager(this,
                new AudioFocusManager.AudioFocusListener() {
                    @Override public void onFocusGained() {
                        if (destroying || !resumeOnFocusGain) return;
                        resumeOnFocusGain = false;
                        if (getCurrentSong() != null && foregroundStarted) {
                            cancelIdleCleanup();
                            musicPlayerManager.resume();
                            updateMediaSession();
                            scheduleIdleCleanup();
                        }
                    }

                    @Override public void onFocusLost() {
                        if (!destroying) pause();
                    }

                    @Override public void onFocusLostTransient() {
                        pauseForInterruption();
                    }

                    @Override public void onDuck() {
                        pauseForInterruption();
                    }
                });

        registerAudioNoisyReceiver();
        updateMediaSession();
    }

    // Listen for audio output switching to the device speaker.
    private void registerAudioNoisyReceiver() {
        if (noisyReceiverRegistered) return;
        audioNoisyReceiver = new AudioNoisyReceiver(this);
        IntentFilter filter = new IntentFilter(
                AudioManager.ACTION_AUDIO_BECOMING_NOISY);
        ContextCompat.registerReceiver(this, audioNoisyReceiver, filter,
                ContextCompat.RECEIVER_NOT_EXPORTED);
        noisyReceiverRegistered = true;
    }

    private void unregisterAudioNoisyReceiver() {
        if (noisyReceiverRegistered) {
            unregisterReceiver(audioNoisyReceiver);
            noisyReceiverRegistered = false;
        }
        audioNoisyReceiver = null;
    }

    private void pauseForInterruption() {
        if (destroying) return;
        cancelIdleCleanup();
        resumeOnFocusGain = resumeOnFocusGain || musicPlayerManager.isPlaying();
        musicPlayerManager.pause();
        updateMediaSession();
        scheduleIdleCleanup();
    }

    // Android 15+ may require foreground status before requesting focus.
    private boolean preparePlayback() {
        cancelIdleCleanup();
        resumeOnFocusGain = false;
        boolean wasForeground = foregroundStarted;
        if (!startMusicForeground()) return false;
        if (audioFocusManager.requestAudioFocus()) return true;
        musicPlayerManager.pause();
        updateMediaSession();
        if (!wasForeground) stopMusicForeground();
        else scheduleIdleCleanup();
        return false;
    }

    @Override
    public IBinder onBind(Intent intent) {

        return binder;
    }

    // Handle notification button commands
    @Override
    public int onStartCommand(
            Intent intent, int flags, int startId) {

        if (intent != null) {

            String action = intent.getAction();

            if (action != null) {

                switch (action) {

                    case MusicNotificationManager.ACTION_PREVIOUS:

                        playPreviousSong();

                        break;

                    case MusicNotificationManager.ACTION_PLAY_PAUSE:

                        togglePlayback();

                        break;

                    case MusicNotificationManager.ACTION_NEXT:

                        playNextSong();

                        break;
                }
            }
        }

        if (!foregroundStarted && getCurrentSong() == null) {
            stopSelf(startId);
        }

        return START_NOT_STICKY;
    }

    // Start foreground music service
    private boolean startMusicForeground() {

        if (foregroundStarted) {
            return true;
        }

        try {

            Intent serviceIntent =
                    new Intent(this, MusicService.class);

            startService(serviceIntent);

            startForeground(
                    MusicNotificationManager.NOTIFICATION_ID,
                    musicNotificationManager.buildNotification()
            );

            foregroundStarted = true;

            return true;

        } catch (RuntimeException e) {

            Log.e(TAG, "Unable to start foreground service", e);

            stopSelf();

            return false;
        }
    }

    // Stop foreground mode
    private void stopMusicForeground() {
        cancelIdleCleanup();

        if (foregroundStarted) {

            stopForeground(STOP_FOREGROUND_REMOVE);

            foregroundStarted = false;
        }

        if (musicNotificationManager != null) {

            musicNotificationManager.cancelNotification();
        }

        stopSelf();
    }

    // Set complete music library
    public void setSongList(ArrayList<Song> songs) {

        Song currentSong = musicPlayerManager.getCurrentSong();

        songList.clear();

        if (songs != null) {
            songList.addAll(songs);
        }

        currentSongIndex = -1;

        if (currentSong != null) {

            for (int i = 0; i < songList.size(); i++) {

                if (songList.get(i).getId() == currentSong.getId()) {

                    currentSongIndex = i;

                    break;
                }
            }
        }

        updateMediaSession();
    }

    // Play selected song
    public boolean playSongAt(int position) {

        if (position < 0 || position >= songList.size()) {
            return false;
        }

        if (!preparePlayback()) {
            return false;
        }

        Song song = songList.get(position);

        if (musicPlayerManager.playSong(song)) {

            currentSongIndex = position;

            musicPlayerManager.setOnCompletionListener(
                    mp -> onSongCompleted()
            );

            updateMediaSession();

            return true;
        }

        currentSongIndex = -1;
        resumeOnFocusGain = false;
        audioFocusManager.abandonAudioFocus();

        updateMediaSession();

        stopMusicForeground();

        return false;
    }

    // Pause playback
    public void pause() {

        resumeOnFocusGain = false;
        musicPlayerManager.pause();
        audioFocusManager.abandonAudioFocus();

        updateMediaSession();
        scheduleIdleCleanup();
    }

    // Resume playback
    public void resume() {

        if (musicPlayerManager.getCurrentSong() == null) {

            if (!songList.isEmpty()) {
                playSongAt(0);
            }

            return;
        }

        if (!preparePlayback()) {
            return;
        }

        musicPlayerManager.resume();

        updateMediaSession();
        scheduleIdleCleanup();
    }

    // Toggle playback
    public void togglePlayback() {

        if (musicPlayerManager.isPlaying() || resumeOnFocusGain) {

            pause();

        } else {

            resume();
        }
    }

    // Play next song
    public void playNextSong() {

        if (songList.isEmpty()) {
            return;
        }

        int nextIndex;

        if (shuffleEnabled) {

            nextIndex = randomSongIndex();

        } else {

            nextIndex =
                    (currentSongIndex + 1) % songList.size();
        }

        playSongAt(nextIndex);
    }

    // Play previous song
    public void playPreviousSong() {

        if (songList.isEmpty()) {
            return;
        }

        int previousIndex;

        if (currentSongIndex == -1) {

            previousIndex = songList.size() - 1;

        } else {

            previousIndex =
                    (currentSongIndex - 1 + songList.size())
                            % songList.size();
        }

        playSongAt(previousIndex);
    }

    // Select random song without immediately repeating
    private int randomSongIndex() {

        int size = songList.size();

        if (size <= 1) {
            return 0;
        }

        if (currentSongIndex < 0) {
            return random.nextInt(size);
        }

        int index = random.nextInt(size - 1);

        return index >= currentSongIndex
                ? index + 1
                : index;
    }

    // Enable or disable shuffle
    public boolean toggleShuffle() {

        shuffleEnabled = !shuffleEnabled;

        return shuffleEnabled;
    }

    public boolean isShuffleEnabled() {

        return shuffleEnabled;
    }

    // Change repeat mode
    public RepeatMode toggleRepeat() {

        switch (repeatMode) {

            case OFF:

                repeatMode = RepeatMode.ALL;

                break;

            case ALL:

                repeatMode = RepeatMode.ONE;

                break;

            default:

                repeatMode = RepeatMode.OFF;

                break;
        }

        return repeatMode;
    }

    public RepeatMode getRepeatMode() {

        return repeatMode;
    }

    // Handle song completion
    private void onSongCompleted() {

        if (songList.isEmpty() || currentSongIndex < 0) {

            pause();

            return;
        }

        if (repeatMode == RepeatMode.ONE) {

            playSongAt(currentSongIndex);

        } else if (shuffleEnabled) {

            playNextSong();

        } else if (currentSongIndex < songList.size() - 1
                || repeatMode == RepeatMode.ALL) {

            playNextSong();

        } else {

            musicPlayerManager.seekTo(0);

            pause();
        }
    }

    // Start sleep timer
    public void startSleepTimer(int minutes) {

        sleepTimerManager.startTimer(
                minutes,
                new SleepTimerManager.TimerListener() {

                    @Override
                    public void onTick(long remainingMillis) {

                        // Timer is managed by SleepTimerManager
                    }

                    @Override
                    public void onFinish() {

                        pause();
                    }
                }
        );
    }

    // Cancel sleep timer
    public void cancelSleepTimer() {

        sleepTimerManager.cancelTimer();
    }

    // Check sleep timer status
    public boolean isSleepTimerRunning() {

        return sleepTimerManager.isRunning();
    }

    // Get remaining timer duration
    public long getSleepTimerRemainingMillis() {

        return sleepTimerManager.getRemainingMillis();
    }

    // Get formatted timer duration
    public String getSleepTimerFormattedTime() {

        return sleepTimerManager.getFormattedTime();
    }

    // Check playback status
    public boolean isPlaying() {

        return musicPlayerManager.isPlaying();
    }

    // Get currently selected song
    public Song getCurrentSong() {

        return musicPlayerManager.getCurrentSong();
    }

    // Get current song index
    public int getCurrentSongIndex() {

        return currentSongIndex;
    }

    // Get current playback position
    public int getCurrentPosition() {

        return musicPlayerManager.getCurrentPosition();
    }

    // Get total song duration
    public int getDuration() {

        return musicPlayerManager.getDuration();
    }

    // Seek to selected position
    public void seekTo(int position) {

        musicPlayerManager.seekTo(position);

        updateMediaSession();
    }

    // Synchronize MediaSession and notification
    private void updateMediaSession() {

        if (mediaSessionManager != null) {

            mediaSessionManager.updateMetadata(
                    musicPlayerManager.getCurrentSong()
            );

            mediaSessionManager.updatePlaybackState();
        }

        if (foregroundStarted
                && musicNotificationManager != null) {

            musicNotificationManager.updateNotification();
        }
    }

    // Provide MediaSession token for notifications
    public MediaSession.Token getMediaSessionToken() {

        if (mediaSessionManager != null) {

            return mediaSessionManager.getSessionToken();
        }

        return null;
    }

    // Release service resources
    @Override
    public void onDestroy() {

        destroying = true;
        cancelIdleCleanup();
        unregisterAudioNoisyReceiver();
        resumeOnFocusGain = false;
        if (audioFocusManager != null) {
            audioFocusManager.abandonAudioFocus();
        }
        sleepTimerManager.cancelTimer();

        if (mediaSessionManager != null) {

            mediaSessionManager.release();

            mediaSessionManager = null;
        }

        if (musicPlayerManager != null) {

            musicPlayerManager.setOnCompletionListener(null);

            musicPlayerManager.release();
        }

        if (foregroundStarted) {

            stopForeground(STOP_FOREGROUND_REMOVE);

            foregroundStarted = false;
        }

        if (musicNotificationManager != null) {

            musicNotificationManager.cancelNotification();

            musicNotificationManager = null;
        }

        super.onDestroy();
    }
}
