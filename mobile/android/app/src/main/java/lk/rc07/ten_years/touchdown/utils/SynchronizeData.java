package lk.rc07.ten_years.touchdown.utils;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;

import com.google.gson.Gson;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import lk.rc07.ten_years.touchdown.models.DownloadMeta;

/**
 * Created by Sabri on 1/13/2017. api sync data
 */

public class SynchronizeData {

    // Replaces the deprecated AsyncTask: network calls run on this pool, results are
    // delivered on the main thread exactly as onPostExecute did before.
    private static final ExecutorService EXECUTOR = Executors.newCachedThreadPool();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    //constants
    private static final String JSON_STATUS_OBJECT = "JsonStatus";

    //instances
    private DownloadMeta meta;
    private Context context;
    private HashMap<String, DownloadListener> listeners;

    public SynchronizeData(Context context) {
        // Application context, so a running request doesn't keep an Activity alive.
        this.context = context.getApplicationContext();
        listeners = new HashMap<>();
    }

    public void setOnDownloadListener(String name, DownloadListener listener) {
        this.listeners.put(name, listener);
    }

    public void execute(final DownloadMeta downloadMeta) {
        EXECUTOR.execute(new Runnable() {
            @Override
            public void run() {
                final String response = download(downloadMeta);
                MAIN_HANDLER.post(new Runnable() {
                    @Override
                    public void run() {
                        onPostExecute(response);
                    }
                });
            }
        });
    }

    private String download(DownloadMeta downloadMeta) {
        meta = downloadMeta;
        String url = meta.getUrl();
        return new DownloadManager.DownloadBuilder()
                .init(context, url, meta.getRequestMethod())
                .setUrlParams(meta.getUrlParams())
                .setHeaders(meta.getHeaders())
                .setParams(meta.getParams())
                .startDownload();
    }

    private Void parseJsonString(String jsonString) {

        try {
            JSONObject respond = new JSONObject(jsonString);

            if (!respond.has(JSON_STATUS_OBJECT)) {
                notifyFailure(jsonString, 0);
            } else {

                JsonStatus status = new Gson().fromJson(respond.getJSONObject(JSON_STATUS_OBJECT).toString(), JsonStatus.class);

                if (status.isSuccess())
                    notifySuccess(respond.toString(), status.getCode());
                else
                    notifyFailure(status.getDescription(), status.getCode());

            }

        } catch (JSONException e) {
            e.printStackTrace();
        }
        return null;
    }

    private void onPostExecute(String response) {

        if (response != null)
            parseJsonString(cleanResponse(response));
        else
            notifyFailure("", 0);
    }

    private String cleanResponse(String rawString) {
        rawString = rawString.trim();
        rawString = rawString.replaceAll("\n", "");
        return rawString;
    }

    private void notifyFailure(String message, int code) {
        for (String key : listeners.keySet()) {
            listeners.get(key).onDownloadFailed(message, meta, code);
        }
    }

    private void notifySuccess(String message, int code) {
        for (String key : listeners.keySet()) {
            listeners.get(key).onDownloadSuccess(message, meta, code);
        }
    }

    public interface DownloadListener {

        void onDownloadSuccess(String response, DownloadMeta meta, int code);

        void onDownloadFailed(String errorMessage, DownloadMeta meta, int code);
    }

    private class JsonStatus {
        private boolean success;
        private int code;
        private String description;

        String getDescription() {
            return description;
        }

        public void setDescription(String description) {
            this.description = description;
        }

        int getCode() {
            return code;
        }

        public void setCode(int code) {
            this.code = code;
        }

        boolean isSuccess() {
            return success;
        }

        public void setSuccess(boolean success) {
            this.success = success;
        }
    }
}
