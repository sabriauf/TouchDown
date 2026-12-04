package lk.rc07.ten_years.touchdown.utils;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

/**
 * Keeps the latest trivia received by push until the user has seen it in the app.
 * Only the newest trivia is kept: if several arrive before the app is opened, the last one wins.
 */
public final class TriviaStore {

    private static final String PREFS = "trivia";
    private static final String KEY_ID = "key";
    private static final String KEY_TITLE = "title";
    private static final String KEY_MESSAGE = "message";
    private static final String KEY_IMAGE = "image";
    private static final String KEY_SHOWN = "shown";

    public static final class Trivia {
        /** Local key (time received), used to tell trivia apart even if pushes reuse an id. */
        public final long key;
        public final String title;
        public final String message;
        @Nullable public final String imageUrl;

        Trivia(long key, String title, String message, @Nullable String imageUrl) {
            this.key = key;
            this.title = title;
            this.message = message;
            this.imageUrl = imageUrl;
        }
    }

    private TriviaStore() {
    }

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    /** Saves a newly received trivia as not yet shown. */
    public static void save(Context context, String title, String message, @Nullable String imageUrl) {
        prefs(context).edit()
                .putLong(KEY_ID, System.currentTimeMillis())
                .putString(KEY_TITLE, title != null ? title : "")
                .putString(KEY_MESSAGE, message != null ? message : "")
                .putString(KEY_IMAGE, imageUrl)
                .putBoolean(KEY_SHOWN, false)
                .apply();
    }

    /** Returns the trivia the user hasn't seen yet, or null. */
    @Nullable
    public static Trivia getUnseen(Context context) {
        SharedPreferences p = prefs(context);
        if (!p.contains(KEY_ID) || p.getBoolean(KEY_SHOWN, true))
            return null;
        return new Trivia(p.getLong(KEY_ID, 0), p.getString(KEY_TITLE, ""),
                p.getString(KEY_MESSAGE, ""), p.getString(KEY_IMAGE, null));
    }

    /** Marks the trivia as seen, unless a newer one has arrived in the meantime. */
    public static void markShown(Context context, long key) {
        SharedPreferences p = prefs(context);
        if (p.getLong(KEY_ID, 0) == key)
            p.edit().putBoolean(KEY_SHOWN, true).apply();
    }
}
