package com.beatflow.musicplayer;

import android.content.Context;
import android.database.Cursor;
import android.media.MediaMetadataRetriever;
import android.provider.OpenableColumns;

import java.util.Locale;

public class SongInfoManager {

    private final Context context;

    // Constructor
    public SongInfoManager(Context context) {
        this.context = context.getApplicationContext();
    }

    // Retrieve complete song information
    public String getSongInfo(Song song) {

        if (song == null) {
            return "No song selected";
        }

        String title = normalize(song.getTitle());
        String artist = normalize(song.getArtist());
        String album = normalize(song.getAlbum());

        String duration = formatDuration(song.getDuration());

        String format = "Unknown";
        String bitrate = "Unknown";
        String sampleRate = "Unknown";
        String fileSize = getFileSize(song);

        MediaMetadataRetriever retriever =
                new MediaMetadataRetriever();

        try {

            retriever.setDataSource(context, song.getUri());

            // Retrieve file format
            String mimeType = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_MIMETYPE
            );

            format = getAudioFormat(mimeType);

            // Retrieve bitrate
            String bitrateValue = retriever.extractMetadata(
                    MediaMetadataRetriever.METADATA_KEY_BITRATE
            );

            if (bitrateValue != null) {

                long bits = Long.parseLong(bitrateValue);

                bitrate = (bits / 1000) + " kbps";
            }

            // Retrieve sample rate on supported Android versions
            if (android.os.Build.VERSION.SDK_INT >= 31) {

                String sampleRateValue = retriever.extractMetadata(
                        MediaMetadataRetriever.METADATA_KEY_SAMPLERATE
                );

                if (sampleRateValue != null) {

                    double rate =
                            Double.parseDouble(sampleRateValue) / 1000;

                    sampleRate = String.format(
                            Locale.getDefault(),
                            "%.1f kHz",
                            rate
                    );
                }
            }

        } catch (Exception e) {

            // Unavailable metadata remains Unknown

        } finally {

            try {
                retriever.release();
            } catch (Exception ignored) {
            }
        }

        return "Title: " + title
                + "\n\nArtist: " + artist
                + "\n\nAlbum: " + album
                + "\n\nDuration: " + duration
                + "\n\nFile Format: " + format
                + "\n\nFile Size: " + fileSize
                + "\n\nBitrate: " + bitrate
                + "\n\nSample Rate: " + sampleRate;
    }

    // Retrieve audio file size
    private String getFileSize(Song song) {

        try (Cursor cursor = context.getContentResolver().query(
                song.getUri(),
                new String[]{OpenableColumns.SIZE},
                null,
                null,
                null)) {

            if (cursor != null && cursor.moveToFirst()) {

                int sizeIndex =
                        cursor.getColumnIndex(OpenableColumns.SIZE);

                if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) {

                    long bytes = cursor.getLong(sizeIndex);

                    if (bytes >= 0) {

                        double megabytes =
                                bytes / (1024.0 * 1024.0);

                        return String.format(
                                Locale.getDefault(),
                                "%.2f MB",
                                megabytes
                        );
                    }
                }
            }

        } catch (Exception ignored) {
        }

        return "Unknown";
    }

    // Convert MIME type into readable audio format
    private String getAudioFormat(String mimeType) {

        if (mimeType == null) {
            return "Unknown";
        }

        switch (mimeType.toLowerCase(Locale.ROOT)) {

            case "audio/mpeg":
                return "MP3";

            case "audio/mp4":
                return "M4A / MP4 Audio";

            case "audio/wav":
            case "audio/x-wav":
                return "WAV";

            case "audio/flac":
                return "FLAC";

            case "audio/ogg":
                return "OGG";

            case "audio/aac":
                return "AAC";

            case "audio/opus":
                return "OPUS";

            default:
                return mimeType;
        }
    }

    // Handle missing metadata
    private String normalize(String value) {

        if (value == null
                || value.trim().isEmpty()
                || value.trim().equalsIgnoreCase("<unknown>")
                || value.trim().equalsIgnoreCase("unknown")) {

            return "Unknown";
        }

        return value.trim();
    }

    // Convert milliseconds into readable duration
    private String formatDuration(long duration) {

        long totalSeconds = duration / 1000;

        long minutes = totalSeconds / 60;

        long seconds = totalSeconds % 60;

        return String.format(
                Locale.getDefault(),
                "%02d:%02d",
                minutes,
                seconds
        );
    }
}