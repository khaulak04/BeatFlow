package com.beatflow.musicplayer;

import android.os.CountDownTimer;

public class SleepTimerManager {

    private CountDownTimer timer;

    private boolean running = false;

    private long remainingMillis = 0;

    // Timer listener
    public interface TimerListener {

        void onTick(long remainingMillis);

        void onFinish();
    }

    // Start sleep timer
    public void startTimer(int minutes, TimerListener listener) {

        cancelTimer();

        if (minutes <= 0) {
            return;
        }

        remainingMillis = minutes * 60_000L;

        running = true;

        timer = new CountDownTimer(remainingMillis, 1000) {

            @Override
            public void onTick(long millisUntilFinished) {

                remainingMillis = millisUntilFinished;

                if (listener != null) {
                    listener.onTick(remainingMillis);
                }
            }

            @Override
            public void onFinish() {

                running = false;

                remainingMillis = 0;

                timer = null;

                if (listener != null) {
                    listener.onFinish();
                }
            }

        };

        timer.start();
    }

    // Cancel active timer
    public void cancelTimer() {

        if (timer != null) {

            timer.cancel();

            timer = null;
        }

        running = false;

        remainingMillis = 0;
    }

    // Check whether timer is active
    public boolean isRunning() {

        return running;
    }

    // Get remaining time
    public long getRemainingMillis() {

        return remainingMillis;
    }

    // Format remaining time
    public String getFormattedTime() {

        long totalSeconds = (remainingMillis + 999) / 1000;

        long minutes = totalSeconds / 60;

        long seconds = totalSeconds % 60;

        return String.format(
                java.util.Locale.getDefault(),
                "%02d:%02d",
                minutes,
                seconds
        );
    }
}