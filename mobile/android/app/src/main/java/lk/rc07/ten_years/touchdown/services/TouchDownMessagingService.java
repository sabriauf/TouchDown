package lk.rc07.ten_years.touchdown.services;

import android.annotation.TargetApi;
import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Message;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import android.util.Log;

import com.bumptech.glide.Glide;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import org.json.JSONObject;

import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.util.concurrent.TimeUnit;

import lk.rc07.ten_years.touchdown.R;
import lk.rc07.ten_years.touchdown.activities.FanPollActivity;
import lk.rc07.ten_years.touchdown.activities.MainActivity;
import lk.rc07.ten_years.touchdown.config.AppConfig;
import lk.rc07.ten_years.touchdown.config.Constant;
import lk.rc07.ten_years.touchdown.data.DBHelper;
import lk.rc07.ten_years.touchdown.data.DBManager;
import lk.rc07.ten_years.touchdown.data.GroupDAO;
import lk.rc07.ten_years.touchdown.data.MatchDAO;
import lk.rc07.ten_years.touchdown.data.PlayerDAO;
import lk.rc07.ten_years.touchdown.data.PlayerPositionDAO;
import lk.rc07.ten_years.touchdown.data.PlayerTeamDAO;
import lk.rc07.ten_years.touchdown.data.PointsDAO;
import lk.rc07.ten_years.touchdown.data.PositionDAO;
import lk.rc07.ten_years.touchdown.data.ScoreDAO;
import lk.rc07.ten_years.touchdown.data.TeamDAO;
import lk.rc07.ten_years.touchdown.models.Match;
import lk.rc07.ten_years.touchdown.models.Score;
import lk.rc07.ten_years.touchdown.utils.AppHandler;
import lk.rc07.ten_years.touchdown.utils.ScoreObserver;
import lk.rc07.ten_years.touchdown.utils.TriviaStore;

/**
 * Created by Sabri on 12/13/2016. handling fcm
 */

public class TouchDownMessagingService extends FirebaseMessagingService {

    //constants
    private static final String TAG = TouchDownMessagingService.class.getSimpleName();
    private static final String PARAM_PUSH_TITLE = "title";
    private static final String PARAM_PUSH_MESSAGE = "message";
    private static final String PARAM_PUSH_FRAGMENT = "fragment";
    private static final String PARAM_PUSH_OBJECT = "object";
    private static final String PARAM_PUSH_SUMMARY = "summary";
    private static final String PARAM_PUSH_DESCRIPTION = "description";
    private static final String PARAM_PUSH_COVER = "cover";
    private static final String PARAM_PUSH_THUMB = "thumb";
    private static final String PARAM_PUSH_ID = "id";
    private static final String PARAM_PUSH_ACTIVITY = "activity";
    private static final String PARAM_PUSH_URL = "url";
    private static final String PARAM_OBJECT_SCORE = "score";
    private static final String PARAM_OBJECT_LIVE = "live";
    private static final String PARAM_LIVE_LINK = "link";
    private static final String PARAM_PUSH_SHOW = "show";
    private static final String PARAM_SYNC_VALUE = "sync";
    private static final String PARAM_PUSH_TYPE = "type";
    private static final String PARAM_PUSH_IMAGE = "image";
    private static final String PARAM_TYPE_TRIVIA = "trivia";
    private static final String PARAM_OBJECT_POLL = "poll";
    private static final String CHANNEL_FAN_POLLS = "fan_polls";
    /** Keeps fan poll notification ids apart from other pushes; the result push replaces the vote push. */
    private static final int NOTIFICATION_ID_POLL_BASE = 700000;

    //instances
    private Gson gson = null;

    private void saveTrivia(NotificationData data, String imageUrl) {
        // Only https images load: cleartext traffic is blocked app-wide.
        if (imageUrl != null && !imageUrl.trim().toLowerCase().startsWith("https://"))
            imageUrl = null;
        else if (imageUrl != null)
            imageUrl = imageUrl.trim();

        TriviaStore.save(this, data.title, data.message, imageUrl);

        // Download the picture now so it shows straight away, even offline, when the app opens.
        if (imageUrl != null) {
            try {
                Glide.with(getApplicationContext()).downloadOnly().load(imageUrl).submit()
                        .get(15, TimeUnit.SECONDS);
            } catch (Exception ex) {
                Log.w(TAG, "Couldn't pre-download trivia image", ex);
            }
        }
        MainActivity.sendToMainActivity(MainActivity.SHOW_TRIVIA, null);
    }

    /**
     * Called when message is received.
     *
     * @param remoteMessage Object representing the message received from Firebase Cloud Messaging.
     */
    @Override
    public void onMessageReceived(RemoteMessage remoteMessage) {
        Log.d(TAG, "From: " + remoteMessage.getFrom());

        if (remoteMessage.getData().size() > 0) {
            Log.d(TAG, "Message data payload: " + remoteMessage.getData());

            if (remoteMessage.getData().containsKey(PARAM_PUSH_TITLE)) {
                String title = remoteMessage.getData().get(PARAM_PUSH_TITLE);
                if (title != null && title.equals(PARAM_SYNC_VALUE)) { //Clear all data
                    DBManager dbManager = DBManager.initializeInstance(DBHelper.getInstance(this));
                    dbManager.openDatabase();
                    clearData();
                    dbManager.closeDatabase();

                    getSharedPreferences(Constant.MY_PREFERENCES, Context.MODE_PRIVATE).edit().
                            putLong(Constant.PREFERENCES_LAST_SYNC, AppConfig.DEFAULT_TIME_STAMP).apply();

                    MainActivity.sendToMainActivity(MainActivity.FORCE_SYNC, null);
                    return;
                }
            }

            NotificationData data = new NotificationData(remoteMessage);

            // Fan poll push: the data has a "poll" field, {"id": "4", "status": "live"} or just the id.
            if (remoteMessage.getData().containsKey(PARAM_OBJECT_POLL)) {
                int pollId = readPollId(remoteMessage.getData().get(PARAM_OBJECT_POLL));
                if (pollId > 0 && data.showNotification)
                    sendPollNotification(data, pollId);
                return;
            }

            // Daily trivia: the notification shows only the text; the picture is shown in the app
            // the next time it's opened (see MainActivity.showUnseenTrivia).
            if (PARAM_TYPE_TRIVIA.equals(remoteMessage.getData().get(PARAM_PUSH_TYPE)))
                saveTrivia(data, remoteMessage.getData().get(PARAM_PUSH_IMAGE));

            String value = data.object;
            if (value != null && !value.equals("")) {
                try {
                    JSONObject respond = new JSONObject(value);
                    if (respond.has(PARAM_OBJECT_SCORE)) {
                        try {
                            if (gson == null)
                                gson = new GsonBuilder().create();
                            Score score = gson.fromJson(respond.getJSONObject(PARAM_OBJECT_SCORE).toString(), Score.class);

                            DBManager dbManager = DBManager.initializeInstance(DBHelper.getInstance(this));
                            dbManager.openDatabase();

                            Message msg = new Message();
                            msg.obj = score;
                            if (score.getAction() != null) {
                                boolean inserted = ScoreDAO.addScore(score);

                                if (inserted) {
                                    msg.what = ScoreObserver.WHAT_NEW_SCORE;
                                    if (data.showNotification)
                                        sendNotification(data, remoteMessage.getFrom(), getString(R.string.notification_score));
                                } else
                                    msg.what = ScoreObserver.WHAT_UPDATE_SCORE;
                            } else {
                                if (score.getIdscore() == 0) {
                                    ScoreDAO.deleteAllScores(score.getMatchid());
                                    MatchDAO.updateMatchStatus(score.getMatchid(), Match.Status.PENDING);
                                    msg.what = ScoreObserver.WHAT_REMOVE_MATCH;
                                } else {
                                    ScoreDAO.deleteScore(score.getIdscore());
                                    msg.what = ScoreObserver.WHAT_REMOVE_SCORE;
                                }

                            }

                            dbManager.closeDatabase();
                            ScoreObserver.handler.sendMessage(msg);
                        } catch (Exception ex) {
                            ex.printStackTrace();
                        }
                    } else if (respond.has(PARAM_OBJECT_POLL)) {
                        // fan_poll (live) and fan_poll_result (completed):
                        // {"poll": {"id": "4", "status": "live"}}, with the question as the message.
                        int pollId = readPollId(respond.opt(PARAM_OBJECT_POLL));
                        if (pollId > 0 && data.showNotification)
                            sendPollNotification(data, pollId);
                    } else if (respond.has(PARAM_TYPE_TRIVIA)) {
                        // Trivia sent from the push form's Object field:
                        // {"trivia": {"image": "https://..."}}, with the text in Title and Message.
                        JSONObject trivia = respond.optJSONObject(PARAM_TYPE_TRIVIA);
                        String image = trivia != null && trivia.has(PARAM_PUSH_IMAGE)
                                ? trivia.optString(PARAM_PUSH_IMAGE) : null;
                        saveTrivia(data, image);
                        if (data.showNotification)
                            sendNotification(data, remoteMessage.getFrom(), getString(R.string.notification_messages));
                    } else if (respond.has(PARAM_OBJECT_LIVE)) {
                        SharedPreferences.Editor editor = getSharedPreferences(Constant.MY_PREFERENCES, Context.MODE_PRIVATE).edit();

                        JSONObject object = respond.getJSONObject(PARAM_OBJECT_LIVE);
                        String link = object.getString(PARAM_LIVE_LINK);
                        boolean isLive;
                        if (!link.equals("") && link.contains("=")) {
                            link = link.split("=")[1];
                            isLive = true;
                        } else
                            isLive = false;
                        editor.putString(Constant.PREFERENCES_LIVE_LINK, link);
//                        if (data.showNotification)
//                            sendNotification(data, remoteMessage.getFrom(), getString(R.string.notification_live));

                        editor.apply();
                        MainActivity.sendToMainActivity(MainActivity.LIVE_STREAMING, isLive);
                    }
                } catch (Exception ex) {
                    ex.printStackTrace();
                }
            } else if (data.showNotification) {
                sendNotification(data, remoteMessage.getFrom(), getString(R.string.notification_messages));
            }
        }
        if (remoteMessage.getNotification() != null) {
            try {
                Log.d(TAG, "Notification Message Body: " + remoteMessage.getNotification().getBody());
                NotificationData data = new NotificationData(remoteMessage.getNotification().getTitle(), remoteMessage.getNotification().getBody(), 0);
                sendNotification(data, remoteMessage.getFrom(), getString(R.string.notification_messages));
            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }

    @Override
    public void onNewToken(@NonNull String refreshedToken) {
        super.onNewToken(refreshedToken);
        Log.d(TAG, "Refreshed token: " + refreshedToken);

        FirebaseMessaging.getInstance().subscribeToTopic("score");
        FirebaseMessaging.getInstance().subscribeToTopic("other_matches");
        FirebaseMessaging.getInstance().subscribeToTopic("general");
        FirebaseMessaging.getInstance().subscribeToTopic("settings");
    }

    /**
     * Create and show a simple notification containing the received FCM message.
     *
     * @param data FCM message body received.
     */
    private void sendNotification(NotificationData data, String topic, String name) {
        Intent intent = createIntent(this, data.activity, data.url);

        intent.putExtra(Constant.EXTRA_FRAGMENT_ID, data.fragment);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP);

        // A distinct request code per notification plus FLAG_UPDATE_CURRENT, so each notification
        // keeps its own extras (e.g. which tab to open) instead of reusing the first one's.
        PendingIntent pendingIntent = PendingIntent.getActivity(this, data.id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        sendNotification(data, topic, name, pendingIntent);
    }

    /**
     * Reads the poll id from a push's poll value: a JSON object {"id": "4", ...} (or its text), or the
     * id alone (4 or "4"). Returns -1 when there's no usable id.
     */
    static int readPollId(Object value) {
        try {
            if (value instanceof JSONObject)
                return ((JSONObject) value).optInt(PARAM_PUSH_ID, -1);
            if (value instanceof Number)
                return ((Number) value).intValue();
            if (value instanceof String) {
                String text = ((String) value).trim();
                if (text.startsWith("{"))
                    return new JSONObject(text).optInt(PARAM_PUSH_ID, -1);
                return Integer.parseInt(text);
            }
        } catch (Exception ex) {
            Log.w(TAG, "Bad poll id in push: " + value);
        }
        return -1;
    }

    /** A fan poll push opens the poll, on top of the main screen so Back returns to the app. */
    private void sendPollNotification(NotificationData data, int pollId) {
        Intent main = new Intent(this, MainActivity.class);
        Intent poll = FanPollActivity.intentFor(this, pollId);
        int id = NOTIFICATION_ID_POLL_BASE + pollId;
        PendingIntent pendingIntent = PendingIntent.getActivities(this, id, new Intent[]{main, poll},
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (data.title == null || data.title.trim().isEmpty())
            data.title = getString(R.string.fan_poll_heading);
        if (data.message == null || data.message.trim().isEmpty())
            data.message = getString(R.string.fan_poll_notification_text);
        data.id = id;
        sendNotification(data, CHANNEL_FAN_POLLS, getString(R.string.fan_poll_channel), pendingIntent);
    }

    private void sendNotification(NotificationData data, String topic, String name, PendingIntent pendingIntent) {

        Uri defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);

        NotificationCompat.Builder notificationBuilder;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            createChannel(this, topic, name);
            notificationBuilder = new NotificationCompat.Builder(this, topic);
        } else
            //noinspection deprecation
            notificationBuilder = new NotificationCompat.Builder(this);

        notificationBuilder.setSmallIcon(R.mipmap.ic_launcher).setSound(defaultSoundUri);

        if (data.thumb != null && !data.thumb.equals(""))
            notificationBuilder.setLargeIcon(AppHandler.getImageBitmap(this, data.thumb));

        setDefaultSmallView(notificationBuilder, data.title, data.message);
        if ((data.desc != null && !data.desc.equals("")) || (data.cover != null && !data.cover.equals("")))
            setDefaultBigView(this, notificationBuilder, data);


        notificationBuilder.setContentIntent(pendingIntent);
        notificationBuilder.setAutoCancel(true);

        NotificationManagerCompat notificationManager = NotificationManagerCompat.from(this);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            notificationBuilder.setColor(getColor(R.color.colorAccent));
        }
        // On Android 13+ the user may have denied POST_NOTIFICATIONS; posting would be dropped
        // or throw a SecurityException.
        if (!notificationManager.areNotificationsEnabled())
            return;
        try {
            notificationManager.notify(data.id, notificationBuilder.build());
        } catch (SecurityException ex) {
            Log.w(TAG, "Notification permission not granted", ex);
        }
    }

    @TargetApi(Build.VERSION_CODES.O)
    private void createChannel(Context context, String channelId, String name) {
        NotificationManager notificationManager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        if (notificationManager != null) {
            if (notificationManager.getNotificationChannel(channelId) == null) {
                NotificationChannel channel = new NotificationChannel(channelId, name, NotificationManager.IMPORTANCE_DEFAULT);
                channel.setDescription("");

                notificationManager.createNotificationChannel(channel);
            }
        }
    }

    private void setDefaultSmallView(NotificationCompat.Builder notificationBuilder, String title, String message) {
        notificationBuilder.setContentTitle(title);
        notificationBuilder.setContentText(message);
    }

    private void setDefaultBigView(Context context, NotificationCompat.Builder notificationBuilder, NotificationData data) {

        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.JELLY_BEAN &&
                data.cover != null && !data.cover.equals("")) {
            NotificationCompat.BigPictureStyle bigStyle = new NotificationCompat.BigPictureStyle();
            bigStyle.bigPicture(AppHandler.getImageBitmap(context, data.cover));

            if (data.title != null)
                bigStyle.setBigContentTitle(data.title);

            if (data.summary != null)
                bigStyle.setSummaryText(data.summary);

            if (data.thumb != null)
                bigStyle.bigLargeIcon(AppHandler.getImageBitmap(context, data.thumb));

            notificationBuilder.setStyle(bigStyle);
        } else {
            NotificationCompat.BigTextStyle bigStyle = new NotificationCompat.BigTextStyle();
            bigStyle.bigText(data.desc);

            if (data.title != null)
                bigStyle.setBigContentTitle(data.title);

            if (data.thumb != null)
                notificationBuilder.setLargeIcon(AppHandler.getImageBitmap(context, data.thumb));

            notificationBuilder.setStyle(bigStyle);
        }
    }

    private class NotificationData {
        int id = 0;
        String title = "";
        String message = "";
        String summary;
        String activity = "";
        String desc;
        String thumb;
        String cover;
        String object = "";
        String url = "";
        boolean showNotification = true;
        int fragment = 0;

        NotificationData(String title, String message, int id) {
            this.title = title;
            this.message = message;
            this.id = id;
        }

        NotificationData(RemoteMessage remoteMessage) {
            try {
//                remoteMessage.getData();
                if (remoteMessage.getData().containsKey(PARAM_PUSH_SHOW) && remoteMessage.getData().get(PARAM_PUSH_SHOW).equals("false")) {
                    showNotification = false;
                }

                object = remoteMessage.getData().get(PARAM_PUSH_OBJECT);

                if (remoteMessage.getData().containsKey(PARAM_PUSH_TITLE))
                    title = remoteMessage.getData().get(PARAM_PUSH_TITLE);

                if (remoteMessage.getData().containsKey(PARAM_PUSH_FRAGMENT))
                    fragment = Integer.parseInt(remoteMessage.getData().get(PARAM_PUSH_FRAGMENT));

                if (remoteMessage.getData().containsKey(PARAM_PUSH_MESSAGE))
                    message = remoteMessage.getData().get(PARAM_PUSH_MESSAGE);

                if (remoteMessage.getData().containsKey(PARAM_PUSH_SUMMARY))
                    summary = remoteMessage.getData().get(PARAM_PUSH_SUMMARY);

                if (remoteMessage.getData().containsKey(PARAM_PUSH_DESCRIPTION))
                    desc = remoteMessage.getData().get(PARAM_PUSH_DESCRIPTION);

                if (remoteMessage.getData().containsKey(PARAM_PUSH_COVER))
                    cover = remoteMessage.getData().get(PARAM_PUSH_COVER);

                if (remoteMessage.getData().containsKey(PARAM_PUSH_THUMB))
                    thumb = remoteMessage.getData().get(PARAM_PUSH_THUMB);

                if (remoteMessage.getData().containsKey(PARAM_PUSH_ID))
                    id = Integer.parseInt(remoteMessage.getData().get(PARAM_PUSH_ID));

                if (remoteMessage.getData().containsKey(PARAM_PUSH_ACTIVITY))
                    activity = remoteMessage.getData().get(PARAM_PUSH_ACTIVITY);

                if (remoteMessage.getData().containsKey(PARAM_PUSH_URL))
                    url = remoteMessage.getData().get(PARAM_PUSH_URL);

            } catch (Exception ex) {
                ex.printStackTrace();
            }
        }
    }

    private Intent createIntent(Context context, String activity, String url) {
        Class<?> targetClass;
        Intent intent;

        intent = new Intent(this, MainActivity.class);
        if (url != null && !url.equals("")) {
            try {
                Uri uri = Uri.parse(URLDecoder.decode(url, "UTF-8"));
                // Only open web links from push payloads.
                if ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))
                    intent = new Intent(Intent.ACTION_VIEW, uri);
            } catch (UnsupportedEncodingException | IllegalArgumentException e) {
                e.printStackTrace();
            }
        } else if (activity != null && !activity.equals("")) {
            try {
                // Only allow this app's own activities to be opened from a push payload.
                targetClass = Class.forName(activity);
                if (Activity.class.isAssignableFrom(targetClass)
                        && activity.startsWith("lk.rc07.ten_years.touchdown.activities.")) {
                    intent = new Intent(context, targetClass);
                    intent.setAction(Intent.ACTION_SEND);
                }
            } catch (ClassNotFoundException e) {
                e.printStackTrace();
            }
        }

        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return intent;
    }

    private void clearData() {
        PointsDAO.deleteAll();
        PlayerPositionDAO.deleteAll();
        PositionDAO.deleteAll();
        PlayerDAO.deleteAll();
        ScoreDAO.deleteAll();
        TeamDAO.deleteAll();
        MatchDAO.deleteAll();
        GroupDAO.deleteAll();
        PlayerTeamDAO.deleteAll();
    }
}
