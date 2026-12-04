package lk.rc07.ten_years.touchdown.fragments;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import androidx.fragment.app.Fragment;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.WebSettings;
import android.webkit.WebResourceRequest;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.content.Intent;

import lk.rc07.ten_years.touchdown.R;
import lk.rc07.ten_years.touchdown.config.AppConfig;
import lk.rc07.ten_years.touchdown.config.Constant;

/**
 * Created by Sabri on 2/5/2017. Bradby Express promotional page
 */

public class BradbyExpressFragment extends Fragment {

    @Override
    public View onCreateView(LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_bradby_express, container, false);

        SharedPreferences preferences = getContext().getSharedPreferences(Constant.MY_PREFERENCES, Context.MODE_PRIVATE);
        String img_link = preferences.getString(Constant.PREFERENCES_EXPRESS_IMAGE, AppConfig.EXPRESS_DEFAULT_LINK);
//        final String redirect_link = preferences.getString(Constant.PREFERENCES_EXPRESS_LINK, AppConfig.BRADBY_EXPRESS_URL);

        WebView webview = view.findViewById(R.id.web_view);

        // Configure WebView settings
        WebSettings webSettings = webview.getSettings();
        webSettings.setJavaScriptEnabled(true); // Enable JavaScript for interactive content
        webSettings.setDomStorageEnabled(true); // Enable DOM storage (local storage)
        webSettings.setLoadWithOverviewMode(true); // Zoom out if the content is too big
        webSettings.setUseWideViewPort(true); // Enable viewport meta tag

        // Optional: If you want to enable zooming
        webSettings.setSupportZoom(true);
        webSettings.setBuiltInZoomControls(true);
        webSettings.setDisplayZoomControls(false);

        webview.setBackgroundColor(0xFF000080); // same navy as the page, no white flash
        webview.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request.isRedirect())
                    return false; // let server redirects load here
                // Links the user taps open in the browser, as they did before this client was set.
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl()));
                } catch (Exception ignored) {
                }
                return true;
            }

            @Override
            public void onPageCommitVisible(WebView view, String url) {
                fillWidth(view);
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                fillWidth(view);
            }
        });

        // Prefer the live scores page (pref_express_link, e.g. https://touchdownroyal.com/scores.php)
        // over the saved picture of it, which goes out of date and has empty sides baked in.
        String page_link = preferences.getString(Constant.PREFERENCES_EXPRESS_LINK, null);
        boolean usePage = page_link != null && page_link.trim().toLowerCase().startsWith("https://");
        webview.loadUrl(usePage ? page_link.trim() : img_link);

        return view;
    }

    /**
     * The scores page caps its list at 500px wide (it only goes full width below 600px), which
     * leaves empty space at the sides on wider phones and tablets. Lift that cap inside the app.
     */
    private static void fillWidth(WebView view) {
        view.evaluateJavascript("(function(){if(document.getElementById('td-fill'))return;"
                + "var s=document.createElement('style');s.id='td-fill';"
                + "s.textContent='.scoreboard{max-width:none!important;}';"
                + "(document.head||document.documentElement).appendChild(s);})();", null);
    }
}
