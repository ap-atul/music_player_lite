package com.atul.musicplayer.helper;

import android.content.ContentUris;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteException;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.media.MediaExtractor;
import android.media.MediaFormat;
import android.net.Uri;
import android.os.ParcelFileDescriptor;
import android.provider.MediaStore;
import android.util.Log;

import com.atul.musicplayer.MPConstants;
import com.atul.musicplayer.R;
import com.atul.musicplayer.model.Music;

import java.io.File;
import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MusicLibraryHelper {

    private static final int THUMBNAIL_SIZE = 512;

    public static List<Music> fetchMusicLibrary(Context context) {
        String collection;
        List<Music> musicList = new ArrayList<>();

        if (VersioningHelper.isVersionQ())
            collection = MediaStore.Audio.Media.BUCKET_DISPLAY_NAME;
        else
            collection = MediaStore.Audio.Media.DATA;

        String[] projection = new String[]{
                MediaStore.Audio.Media.ARTIST,
                MediaStore.Audio.Media.YEAR,
                MediaStore.Audio.Media.TRACK,
                MediaStore.Audio.Media.TITLE,
                MediaStore.Audio.Media.DISPLAY_NAME,
                MediaStore.Audio.Media.DURATION,  // error from android side, it works < 29
                MediaStore.Audio.Media.ALBUM_ID,
                MediaStore.Audio.Media.ALBUM,
                collection,
                MediaStore.Audio.Media._ID,
                MediaStore.Audio.Media.DATE_MODIFIED,
                MediaStore.Audio.Media.DATA
        };

        String selection = MediaStore.Audio.Media.IS_MUSIC + " = 1";
        String sortOrder = MediaStore.Audio.Media.DEFAULT_SORT_ORDER;

        // the cursor is null when the media provider isn't available, and some devices reject or
        // leave out columns
        try (Cursor musicCursor = context.getContentResolver().query(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, projection, selection, null, sortOrder)) {
            if (musicCursor != null)
                readMusic(context, musicCursor, collection, musicList);
        } catch (IllegalArgumentException | SecurityException | SQLiteException e) {
            Log.e("MusicLibraryHelper", "Could not read the music library", e);
        }

        return musicList;
    }

    private static void readMusic(Context context, Cursor musicCursor, String collection, List<Music> musicList) {
        int idInd = musicCursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID);
        int artistInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.ARTIST);
        int yearInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.YEAR);
        int trackInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.TRACK);
        int titleInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.TITLE);
        int displayNameInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME);
        int durationInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.DURATION);
        int albumIdInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID);
        int albumInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.ALBUM);
        int relativePathInd = musicCursor.getColumnIndex(collection);
        int dateModifiedInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.DATE_MODIFIED);
        int contentUriInd = musicCursor.getColumnIndex(MediaStore.Audio.Media.DATA);

        while (musicCursor.moveToNext()) {
            String artist = getString(musicCursor, artistInd);
            String title = getString(musicCursor, titleInd);
            String displayName = getString(musicCursor, displayNameInd);
            String album = getString(musicCursor, albumInd);
            String relativePath = getString(musicCursor, relativePathInd);
            String absolutePath = getString(musicCursor, contentUriInd);

            if (VersioningHelper.isVersionQ())
                relativePath += "/";
            else if (relativePath != null) {
                File check = new File(relativePath).getParentFile();
                if (check != null) {
                    relativePath = check.getName() + "/";
                }
            } else {
                relativePath = "/";
            }

            int year = (int) getLong(musicCursor, yearInd);
            int track = (int) getLong(musicCursor, trackInd);
            int startFrom = 0;
            int dateAdded = (int) getLong(musicCursor, dateModifiedInd);

            long id = getLong(musicCursor, idInd);
            long duration = getLong(musicCursor, durationInd);
            long albumId = getLong(musicCursor, albumIdInd);

            // skip songs smaller than 20 secs
            if (duration < MPConstants.TWENTY_SECONDS_IN_MS) {
                continue;
            }

            Uri albumArt = Uri.parse("");
            if (album == null || !relativePath.contains(album)) {
                albumArt = ContentUris.withAppendedId(Uri.parse(context.getResources().getString(R.string.album_art_dir)), albumId);
            }

            musicList.add(new Music(
                    artist, title, displayName, album, relativePath, absolutePath,
                    year, track, startFrom, dateAdded,
                    id, duration, albumId, albumArt
            ));
        }
    }

    private static String getString(Cursor cursor, int index) {
        return index < 0 ? null : cursor.getString(index);
    }

    private static long getLong(Cursor cursor, int index) {
        return index < 0 ? 0 : cursor.getLong(index);
    }

    public static Bitmap getThumbnail(Context context, String uri) {
        if (uri == null || uri.isEmpty())
            return null;

        try (ParcelFileDescriptor fileDescriptor = context.getContentResolver().openFileDescriptor(Uri.parse(uri), "r")) {
            if (fileDescriptor == null)
                return null;

            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inJustDecodeBounds = true;
            BitmapFactory.decodeFileDescriptor(fileDescriptor.getFileDescriptor(), null, options);

            options.inSampleSize = 1;
            while (Math.max(options.outWidth, options.outHeight) / (options.inSampleSize * 2) >= THUMBNAIL_SIZE)
                options.inSampleSize *= 2;

            options.inJustDecodeBounds = false;
            return BitmapFactory.decodeFileDescriptor(fileDescriptor.getFileDescriptor(), null, options);
        } catch (IOException | RuntimeException e) {
            // the media provider throws a SecurityException when the album art isn't accessible
            return null;
        }
    }

    public static int getDominantColorFromThumbnail(Bitmap bitmap) {
        if (bitmap == null) return Color.BLACK;
        Bitmap newBitmap = Bitmap.createScaledBitmap(bitmap, 1, 1, true);
        final int color = newBitmap.getPixel(0, 0);
        // createScaledBitmap returns the source itself when it already is 1x1
        if (newBitmap != bitmap) newBitmap.recycle();
        return color;
    }

    public static String formatDuration(long duration) {
        long seconds = TimeUnit.MILLISECONDS.toSeconds(duration);
        String second = String.valueOf(seconds);

        if (second.length() == 1)
            second = "0" + second;
        else
            second = second.substring(0, 2);

        return String.format(Locale.getDefault(), "%02dm %ss",
                TimeUnit.MILLISECONDS.toMinutes(duration),
                second
        );
    }

    public static String formatDurationTimeStyle(long duration) {
        long seconds = TimeUnit.MILLISECONDS.toSeconds(duration);
        String second = String.valueOf(seconds);

        if (second.length() == 1)
            second = "0" + second;
        else
            second = second.substring(0, 2);

        return String.format(Locale.getDefault(), "%02d:%s",
                TimeUnit.MILLISECONDS.toMinutes(duration),
                second
        );
    }

    public static String formatDate(long dateAdded) {
        SimpleDateFormat fromFormat = new SimpleDateFormat("s", Locale.getDefault());
        SimpleDateFormat toFormat = new SimpleDateFormat("d MMM yyyy", Locale.getDefault());

        try {
            Date date = fromFormat.parse(String.valueOf(dateAdded));
            assert date != null;
            return toFormat.format(date);
        } catch (ParseException e) {
            e.printStackTrace();
        }

        return null;
    }

    public static int[] getBitSampleRates(Music music) {
        MediaExtractor extractor = new MediaExtractor();
        try {
            extractor.setDataSource(music.absolutePath);

            MediaFormat format = extractor.getTrackFormat(0);
            int sample = format.getInteger(MediaFormat.KEY_SAMPLE_RATE);
            int bitrate = format.getInteger(MediaFormat.KEY_BIT_RATE);
            int rate = Math.abs(bitrate / 1000);

            return new int[]{
                    sample,
                    normalizeRate(rate)
            };

        } catch (Exception e) {
            return new int[]{0, 0};
        } finally {
            extractor.release();
        }
    }

    private static int normalizeRate(int rate) {
        return (rate > 320) ? 320 : 120;
    }
}
