package com.atul.musicplayer;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public class MPPreferences {
    private static SharedPreferences.Editor getEditor(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(
                MPConstants.PACKAGE_NAME, Context.MODE_PRIVATE
        );
        return sharedPreferences.edit();
    }

    private static SharedPreferences getSharedPref(Context context) {
        return context.getSharedPreferences(
                MPConstants.PACKAGE_NAME, Context.MODE_PRIVATE
        );
    }

    public static void storeTheme(Context context, int theme) {
        getEditor(context).putInt(MPConstants.SETTINGS_ACCENT, MPConstants.ACCENT_LIST.indexOf(theme)).apply();
    }

    public static int getTheme(Context context) {
        SharedPreferences preferences = getSharedPref(context);
        int position = preferences.contains(MPConstants.SETTINGS_ACCENT)
                ? preferences.getInt(MPConstants.SETTINGS_ACCENT, -1)
                : MPConstants.ACCENT_IDS_0_17.indexOf(preferences.getInt(MPConstants.SETTINGS_THEME_0_17, 0));

        if (position < 0 || position >= MPConstants.ACCENT_LIST.size()) return R.color.blue;
        return MPConstants.ACCENT_LIST.get(position);
    }

    public static void storeAlbumRequest(Context context, boolean val) {
        getEditor(context).putBoolean(MPConstants.SETTINGS_ALBUM_REQUEST, val).apply();
    }

    public static void storeAutoPlay(Context context, boolean val) {
        getEditor(context).putBoolean(MPConstants.SETTINGS_AUTO_PLAY, val).apply();
    }

    public static boolean getAlbumRequest(Context context) {
        return getSharedPref(context).getBoolean(MPConstants.SETTINGS_ALBUM_REQUEST, false);
    }

    public static boolean getAutoPlay(Context context) {
        return getSharedPref(context).getBoolean(MPConstants.SETTINGS_AUTO_PLAY, true);
    }

    public static void storeSortOrder(Context context, String key, int order) {
        getEditor(context).putInt(key, order).apply();
    }

    public static int getSortOrder(Context context, String key) {
        return getSharedPref(context).getInt(key, MPConstants.SORT_A_Z);
    }

    public static void storeThemeMode(Context context, int theme) {
        getEditor(context).putInt(MPConstants.SETTINGS_THEME_MODE, theme).apply();
    }

    public static int getThemeMode(Context context) {
        return getSharedPref(context).getInt(MPConstants.SETTINGS_THEME_MODE, AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
    }

    public static void storeExcludedFolders(Context context, List<String> folders) {
        folders.removeAll(Arrays.asList("", null));
        getEditor(context).putString(MPConstants.SETTINGS_EXCLUDED_FOLDER, String.join(MPConstants.EXCLUDED_FOLDER_SEPARATOR, folders)).apply();
    }

    public static List<String> getExcludedFolders(Context context) {
        try {
            String[] folders = getSharedPref(context).getString(MPConstants.SETTINGS_EXCLUDED_FOLDER, "").split(MPConstants.EXCLUDED_FOLDER_SEPARATOR);
            return new ArrayList<>(Arrays.asList(folders));
        } catch (Exception e) {
            return new ArrayList<>();
        }
    }
}
