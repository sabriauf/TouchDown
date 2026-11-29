package lk.rc07.ten_years.touchdown.utils;

import android.app.Activity;
import android.view.View;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import lk.rc07.ten_years.touchdown.R;

/**
 * Apps targeting API 35+ are drawn edge-to-edge on Android 15+, and from API 36 the
 * opt-out attribute is ignored. The layouts in this app were designed to sit below the
 * status bar and above the navigation bar, so this helper pads the activity content by
 * the system bar / display cutout insets and paints the area behind the bars with the
 * same colour the old status bar used (colorPrimaryDark).
 */
public final class EdgeToEdgeHelper {

    private EdgeToEdgeHelper() {
    }

    /**
     * Call right after {@code setContentView} in full-screen (non-dialog) activities.
     */
    public static void applySystemBarInsets(Activity activity) {
        WindowCompat.setDecorFitsSystemWindows(activity.getWindow(), false);

        View content = activity.findViewById(android.R.id.content);
        if (content == null)
            return;

        content.setBackgroundColor(ContextCompat.getColor(activity, R.color.colorPrimaryDark));
        // Dark bar background, so use light status/navigation bar icons.
        WindowCompat.getInsetsController(activity.getWindow(), content).setAppearanceLightStatusBars(false);
        WindowCompat.getInsetsController(activity.getWindow(), content).setAppearanceLightNavigationBars(false);

        ViewCompat.setOnApplyWindowInsetsListener(content, (v, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(content);
    }
}
