package lk.rc07.ten_years.touchdown.utils;

import android.annotation.SuppressLint;
import android.content.Context;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.reflect.TypeToken;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import lk.rc07.ten_years.touchdown.BuildConfig;
import lk.rc07.ten_years.touchdown.models.FanPoll;

/**
 * Client for the fan poll endpoints of the TouchDown JSON API (BuildConfig.API_URL).
 * Requests run on a background thread; callbacks run on the main thread.
 */
public final class FanPollApi {

    private static final String TAG = "FanPollApi";
    private static final int TIMEOUT_MS = 15000;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final Gson GSON = new Gson();

    /** HTTP status the API uses for a poll that is a draft, unknown, or past its results window. */
    public static final int HTTP_NOT_FOUND = 404;

    public interface Callback<T> {
        void onSuccess(T result);

        /**
         * @param httpCode the HTTP status, or 0 when the server couldn't be reached.
         * @param message  the server's message when it sent one, otherwise null.
         */
        void onError(int httpCode, String message);
    }

    private FanPollApi() {
    }

    /** The id the server counts one vote per poll against. Same id the sync API already gets. */
    @SuppressLint("HardwareIds")
    public static String deviceId(Context context) {
        String id = Settings.Secure.getString(context.getContentResolver(), Settings.Secure.ANDROID_ID);
        return id == null ? "" : id;
    }

    /** Live polls plus completed polls still inside their results window, newest first. */
    public static void listPolls(Context context, final Callback<List<FanPoll>> callback) {
        final String url = Uri.parse(BuildConfig.API_URL + "/api/fan-polls").buildUpon()
                .appendQueryParameter("device_id", deviceId(context)).build().toString();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                Response response = request("GET", url, null);
                List<FanPoll> polls = null;
                if (response.isSuccess()) {
                    try {
                        polls = GSON.fromJson(response.data,
                                new TypeToken<List<FanPoll>>() {
                                }.getType());
                    } catch (RuntimeException ex) {
                        Log.w(TAG, "Bad poll list", ex);
                    }
                    if (polls == null)
                        polls = new ArrayList<>();
                }
                deliver(callback, response, polls);
            }
        });
    }

    /** One live poll, or a completed poll still inside its results window. */
    public static void getPoll(Context context, int pollId, final Callback<FanPoll> callback) {
        final String url = Uri.parse(BuildConfig.API_URL + "/api/fan-polls/" + pollId).buildUpon()
                .appendQueryParameter("device_id", deviceId(context)).build().toString();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                Response response = request("GET", url, null);
                deliver(callback, response, response.isSuccess() ? parsePoll(response.data) : null);
            }
        });
    }

    /** Votes for one option. On success the result is the poll after the vote, with percentages. */
    public static void vote(Context context, int pollId, int optionId, final Callback<FanPoll> callback) {
        final String url = BuildConfig.API_URL + "/api/fan-polls/" + pollId + "/votes";
        JsonObject body = new JsonObject();
        body.addProperty("device_id", deviceId(context));
        body.addProperty("option_id", optionId);
        final String json = body.toString();
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                Response response = request("POST", url, json);
                deliver(callback, response, response.isSuccess() ? parsePoll(response.data) : null);
            }
        });
    }

    private static FanPoll parsePoll(JsonElement data) {
        try {
            return GSON.fromJson(data, FanPoll.class);
        } catch (RuntimeException ex) {
            Log.w(TAG, "Bad poll", ex);
            return null;
        }
    }

    private static <T> void deliver(final Callback<T> callback, final Response response, final T result) {
        MAIN.post(new Runnable() {
            @Override
            public void run() {
                if (response.isSuccess() && result != null)
                    callback.onSuccess(result);
                else
                    callback.onError(response.code, response.message);
            }
        });
    }

    private static final class Response {
        int code;
        JsonElement data;
        String message;

        boolean isSuccess() {
            return code >= 200 && code < 300 && data != null && !data.isJsonNull();
        }
    }

    private static Response request(String method, String url, String jsonBody) {
        Response response = new Response();
        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(url).openConnection();
            connection.setRequestMethod(method);
            connection.setConnectTimeout(TIMEOUT_MS);
            connection.setReadTimeout(TIMEOUT_MS);
            connection.setRequestProperty("Accept", "application/json");
            if (jsonBody != null) {
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                OutputStream out = connection.getOutputStream();
                try {
                    out.write(jsonBody.getBytes(StandardCharsets.UTF_8));
                } finally {
                    out.close();
                }
            }

            response.code = connection.getResponseCode();
            InputStream in = response.code < 400 ? connection.getInputStream() : connection.getErrorStream();
            String text = in == null ? "" : readAll(in);

            try {
                JsonElement root = JsonParser.parseString(text);
                if (root != null && root.isJsonObject()) {
                    JsonObject object = root.getAsJsonObject();
                    if (object.has("data"))
                        response.data = object.get("data");
                    if (object.has("message") && object.get("message").isJsonPrimitive())
                        response.message = object.get("message").getAsString();
                }
            } catch (RuntimeException ex) {
                Log.w(TAG, method + " " + url + " returned non-JSON (HTTP " + response.code + ")");
            }
        } catch (Exception ex) {
            Log.w(TAG, method + " " + url + " failed", ex);
            response.code = 0;
        } finally {
            if (connection != null)
                connection.disconnect();
        }
        return response;
    }

    private static String readAll(InputStream in) throws java.io.IOException {
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1)
                out.write(buffer, 0, read);
            return out.toString("UTF-8");
        } finally {
            in.close();
        }
    }
}
