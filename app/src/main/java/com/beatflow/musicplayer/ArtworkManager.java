package com.beatflow.musicplayer;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.util.LruCache;

public class ArtworkManager {

    private final Context context;

    // Cache for previously loaded artwork
    private final LruCache<String, Bitmap> artworkCache;

    // Constructor
    public ArtworkManager(Context context) {

        this.context = context.getApplicationContext();

        // Allocate 8 MB for artwork caching
        artworkCache = new LruCache<String, Bitmap>(
                8 * 1024 * 1024) {

            @Override
            protected int sizeOf(String key, Bitmap bitmap) {

                return bitmap.getByteCount();
            }
        };
    }

    // Retrieve artwork from an audio file
    public Bitmap getArtwork(Song song) {

        if (song == null) {
            return null;
        }

        String key = song.getUri().toString();

        // Check whether artwork is already cached
        Bitmap cachedArtwork = artworkCache.get(key);

        if (cachedArtwork != null) {

            return cachedArtwork;
        }

        MediaMetadataRetriever retriever =
                new MediaMetadataRetriever();

        try {

            retriever.setDataSource(context, song.getUri());

            // Extract embedded album artwork
            byte[] artworkData = retriever.getEmbeddedPicture();

            if (artworkData != null) {

                BitmapFactory.Options options =
                        new BitmapFactory.Options();

                options.inJustDecodeBounds = true;

                BitmapFactory.decodeByteArray(
                        artworkData,
                        0,
                        artworkData.length,
                        options
                );

                // Reduce oversized artwork
                int sampleSize = 1;

                while (options.outWidth / sampleSize > 1024
                        || options.outHeight / sampleSize > 1024) {

                    sampleSize *= 2;
                }

                options.inJustDecodeBounds = false;

                options.inSampleSize = sampleSize;

                Bitmap artwork = BitmapFactory.decodeByteArray(
                        artworkData,
                        0,
                        artworkData.length,
                        options
                );

                if (artwork != null) {

                    artworkCache.put(key, artwork);

                    return artwork;
                }
            }

        } catch (Exception ignored) {

            // Default artwork will be displayed

        } finally {

            try {

                retriever.release();

            } catch (Exception ignored) {
            }
        }

        return null;
    }

    // Clear cached artwork
    public void clearCache() {

        artworkCache.evictAll();
    }
}