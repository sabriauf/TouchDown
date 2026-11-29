package lk.rc07.ten_years.touchdown.config;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.multidex.MultiDex;
import androidx.multidex.MultiDexApplication;

import lk.rc07.ten_years.touchdown.utils.ScoreObserver;

/**
 * Created by Sabri on 4/11/2017. Application class for Touchdown
 */

public class TouchDownApplication extends MultiDexApplication {

    @Override
    public void onCreate() {
        super.onCreate();
        ScoreObserver.handler.sendEmptyMessage(0);
        removeFacebookLoginData();
    }

    /**
     * Facebook login was removed in 1.2.18. Delete the Facebook user ID and name earlier
     * versions saved, and the old Facebook SDK's stored access token, from upgraded installs.
     */
    private void removeFacebookLoginData() {
        SharedPreferences prefs = getSharedPreferences(Constant.MY_PREFERENCES, Context.MODE_PRIVATE);
        if (prefs.contains(Constant.SHEARED_PREFEREANCE_KEY_USER_ID)
                || prefs.contains(Constant.SHEARED_PREFEREANCE_KEY_USER_NAME)) {
            prefs.edit()
                    .remove(Constant.SHEARED_PREFEREANCE_KEY_USER_ID)
                    .remove(Constant.SHEARED_PREFEREANCE_KEY_USER_NAME)
                    .apply();
        }
        String[] facebookPrefs = {
                "com.facebook.AccessTokenManager.SharedPreferences",
                "com.facebook.loginManager",
                "com.facebook.sdk.appEventPreferences",
                "com.facebook.sdk.attributionTracking",
                "com.facebook.internal.preferences.APP_SETTINGS",
                "com.facebook.sdk.USER_SETTINGS",
                "com.facebook.sdk.DataProcessingOptions"};
        for (String name : facebookPrefs) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N)
                deleteSharedPreferences(name);
            else
                getSharedPreferences(name, Context.MODE_PRIVATE).edit().clear().apply();
        }
    }

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(base);
        MultiDex.install(this);
    }
}
