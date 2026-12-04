package lk.rc07.ten_years.touchdown.utils;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.Window;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.FileProvider;

import com.bumptech.glide.Glide;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import lk.rc07.ten_years.touchdown.R;
import lk.rc07.ten_years.touchdown.config.AppConfig;

/**
 * Shows the daily trivia received by push, with its picture, and lets the user share it.
 * The shared post has the picture, the notification text and a clickable Play Store link.
 */
public final class TriviaDialog {

    private static final String TAG = "TriviaDialog";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();

    private TriviaDialog() {
    }

    /** Shows the unseen trivia, if there is one. Returns the dialog so the caller can track it. */
    public static AlertDialog showIfUnseen(final Activity activity) {
        final TriviaStore.Trivia trivia = TriviaStore.getUnseen(activity);
        if (trivia == null || activity.isFinishing() || activity.isDestroyed())
            return null;

        View view = activity.getLayoutInflater().inflate(R.layout.dialog_trivia, null);
        ImageView image = view.findViewById(R.id.img_trivia);
//        TextView message = view.findViewById(R.id.txt_trivia_message);
        Button close = view.findViewById(R.id.btn_trivia_close);
        Button share = view.findViewById(R.id.btn_trivia_share);

//        setTextOrHide(message, trivia.message);
        if (trivia.imageUrl != null) {
            image.setVisibility(View.VISIBLE);
            Glide.with(activity).load(trivia.imageUrl).into(image);
        }

        final AlertDialog dialog = new AlertDialog.Builder(activity).setView(view).create();
        close.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                dialog.dismiss();
            }
        });
        share.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                share(activity, trivia);
            }
        });
        dialog.show();
        // No box behind the popup: the picture, text and buttons float over the dimmed app.
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setDimAmount(0.85f); // darker backdrop so the white text stays readable
        }
        // Shown once: mark it seen as soon as it's on screen.
        TriviaStore.markShown(activity, trivia.key);
        return dialog;
    }

    private static void setTextOrHide(TextView view, String text) {
        if (text == null || text.trim().isEmpty())
            view.setVisibility(View.GONE);
        else
            view.setText(text);
    }

    /** Text of the shared post: the notification title and message, then the app link. */
    static String shareText(Activity activity, TriviaStore.Trivia trivia) {
        return buildShareText(trivia.title, trivia.message,
                activity.getString(R.string.trivia_share_app_link, AppConfig.APP_DOWNLOAD_LINK));
    }

    static String buildShareText(String title, String message, String appLinkLine) {
        StringBuilder text = new StringBuilder();
        if (title != null && !title.trim().isEmpty())
            text.append(title.trim()).append('\n');
        if (message != null && !message.trim().isEmpty())
            text.append(message.trim()).append('\n');
        if (text.length() > 0)
            text.append('\n');
        text.append(appLinkLine);
        return text.toString();
    }

    private static void share(final Activity activity, final TriviaStore.Trivia trivia) {
        final String text = shareText(activity, trivia);
        if (trivia.imageUrl == null) {
            startShare(activity, text, null);
            return;
        }
        // Copy the (already downloaded) picture to a shareable file off the main thread.
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                Uri uri = null;
                try {
                    File source = Glide.with(activity.getApplicationContext()).downloadOnly()
                            .load(trivia.imageUrl).submit().get(20, TimeUnit.SECONDS);
                    File dir = new File(activity.getCacheDir(), "shared");
                    if (!dir.exists() && !dir.mkdirs())
                        throw new IllegalStateException("Can't create " + dir);
                    File target = new File(dir, "touchdown_trivia.jpg");
                    copy(source, target);
                    uri = FileProvider.getUriForFile(activity,
                            activity.getPackageName() + ".fileprovider", target);
                } catch (Exception ex) {
                    Log.w(TAG, "Sharing without picture", ex);
                }
                final Uri imageUri = uri;
                new Handler(Looper.getMainLooper()).post(new Runnable() {
                    @Override
                    public void run() {
                        if (!activity.isFinishing() && !activity.isDestroyed())
                            startShare(activity, text, imageUri);
                    }
                });
            }
        });
    }

    private static void startShare(Activity activity, String text, Uri imageUri) {
        Intent send = new Intent(Intent.ACTION_SEND);
        send.putExtra(Intent.EXTRA_TEXT, text);
        if (imageUri != null) {
            send.setType("image/*");
            send.putExtra(Intent.EXTRA_STREAM, imageUri);
            send.setClipData(ClipData.newRawUri(null, imageUri));
            send.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } else {
            send.setType("text/plain");
        }
        try {
            activity.startActivity(Intent.createChooser(send, activity.getString(R.string.trivia_share)));
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(activity, R.string.no_app_to_open_link, Toast.LENGTH_LONG).show();
        }
    }

    private static void copy(File source, File target) throws java.io.IOException {
        try (InputStream in = new FileInputStream(source); OutputStream out = new FileOutputStream(target)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1)
                out.write(buffer, 0, read);
        }
    }
}
