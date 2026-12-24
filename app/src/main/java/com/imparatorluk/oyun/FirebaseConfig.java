package com.imparatorluk.oyun;

import android.content.Context;
import android.content.SharedPreferences;

public class FirebaseConfig {
    // Mevcut Firebase Realtime Database — 4. oyun kendi "/imparatorluk_rooms" yolunu kullanir!
    public static final String DEFAULT_FIREBASE_URL =
            "https://udemyegitim2-24b6d-default-rtdb.firebaseio.com";
    public static final String ROOT_NODE = "imparatorluk_rooms";

    private static final String PREFS_NAME = "imparatorluk_prefs";
    private static final String KEY_PLAYER_ID = "player_id";
    private static final String KEY_PLAYER_NAME = "player_name";
    private static final String KEY_HOUSE_INDEX = "house_index";

    public static String getBaseUrl() {
        return DEFAULT_FIREBASE_URL;
    }

    public static String getOrCreatePlayerId(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        String id = prefs.getString(KEY_PLAYER_ID, null);
        if (id == null || id.isEmpty()) {
            id = "e_" + Long.toHexString(System.currentTimeMillis()) + "_" + (int) (Math.random() * 9000 + 1000);
            prefs.edit().putString(KEY_PLAYER_ID, id).apply();
        }
        return id;
    }

    public static String getSavedName(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getString(KEY_PLAYER_NAME, "");
    }

    public static void saveName(Context context, String name) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putString(KEY_PLAYER_NAME, name).apply();
    }

    public static int getSavedHouseIndex(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).getInt(KEY_HOUSE_INDEX, 0);
    }

    public static void saveHouseIndex(Context context, int index) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit().putInt(KEY_HOUSE_INDEX, index).apply();
    }
}
