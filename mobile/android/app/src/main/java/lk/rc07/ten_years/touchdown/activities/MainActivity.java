package lk.rc07.ten_years.touchdown.activities;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;

import androidx.activity.result.ActivityResultCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.RequiresApi;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.viewpager.widget.ViewPager;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import android.os.Bundle;

import androidx.appcompat.widget.Toolbar;

import android.util.Log;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.Window;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import com.google.firebase.messaging.FirebaseMessaging;
import com.ogaclejapan.smarttablayout.SmartTabLayout;

import java.util.ArrayList;
import java.util.List;

import lk.rc07.ten_years.touchdown.BuildConfig;
import lk.rc07.ten_years.touchdown.R;
import lk.rc07.ten_years.touchdown.utils.EdgeToEdgeHelper;
import lk.rc07.ten_years.touchdown.adapters.PageAdapter;
import lk.rc07.ten_years.touchdown.config.AppConfig;
import lk.rc07.ten_years.touchdown.config.Constant;
import lk.rc07.ten_years.touchdown.fragments.BradbyExpressFragment;
import lk.rc07.ten_years.touchdown.fragments.FixtureFragment;
import lk.rc07.ten_years.touchdown.fragments.LiveFragment;
import lk.rc07.ten_years.touchdown.fragments.PlayersFragment;
import lk.rc07.ten_years.touchdown.fragments.StandingFragment;
import lk.rc07.ten_years.touchdown.utils.AppHandler;
import lk.rc07.ten_years.touchdown.utils.PageBuilder;
import lk.rc07.ten_years.touchdown.utils.TriviaDialog;

public class MainActivity extends AppCompatActivity {

    //constants
    private final String[] TAB_TITLES = {"LIVE", "FIXTURE", "POINTS", "TEAM", "News"};
    public static final int REFRESH_TABS = 1001;
    public static final int LIVE_STREAMING = 1002;
    public static final int FORCE_SYNC = 1003;
    public static final int SHOW_TRIVIA = 1004;

    private AlertDialog triviaDialog;
    private boolean resumed;

    //instances
    private PageAdapter adapter;
    private static Handler mHandler;
    private SharedPreferences sharedPreferences;

    //views
    private TextView txt_tab_title = null;
    private ImageView img_live;
    public Spinner spnSelector;
    private ViewPager viewPager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP)
            getWindow().requestFeature(Window.FEATURE_CONTENT_TRANSITIONS);
        setContentView(R.layout.activity_main);
        EdgeToEdgeHelper.applySystemBarInsets(this);

        sharedPreferences = getSharedPreferences(Constant.MY_PREFERENCES, Context.MODE_PRIVATE);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null)
            getSupportActionBar().setTitle("");

        setTitle(TAB_TITLES[0]);

        spnSelector = findViewById(R.id.spn_selector_toolbar);
        viewPager = setTabView();

        mHandler = new Handler(Looper.getMainLooper(), new Handler.Callback() {
            @Override
            public boolean handleMessage(Message message) {
                if (message.what == REFRESH_TABS) {
                    adapter.notifyDataSetChanged();
                } else if (message.what == LIVE_STREAMING) {
                    boolean isLive = (boolean) message.obj;
                    setLiveLink(isLive);
                } else if (message.what == FORCE_SYNC) {
                    syncData();
                } else if (message.what == SHOW_TRIVIA && resumed) {
                    showUnseenTrivia();
                }
                return false;
            }
        });

        String link = sharedPreferences.getString(Constant.PREFERENCES_LIVE_LINK, "");
        img_live = findViewById(R.id.live_icon);
        img_live.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                String videoId = sharedPreferences.getString(Constant.PREFERENCES_LIVE_LINK, "");
                openYouTubeVideo(videoId);
            }
        });
        setLiveLink(!link.equals(""));

        if (BuildConfig.BUILD_TYPE.equals("debug")) {
            Toast.makeText(this, "Developer Build", Toast.LENGTH_LONG).show();
            FirebaseMessaging.getInstance().subscribeToTopic("test2");
        }
        FirebaseMessaging.getInstance().subscribeToTopic(BuildConfig.TOPIC);
        FirebaseMessaging.getInstance().subscribeToTopic("Other_matches");
        FirebaseMessaging.getInstance().subscribeToTopic("General");
        FirebaseMessaging.getInstance().subscribeToTopic("settings");

        syncData();
        readExtras(getIntent());
        // A fan_poll push is missed when the app is closed, so check for a poll waiting for a vote.
        if (savedInstanceState == null)
            FanPollActivity.openUnvotedPoll(this);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkNotificationsPermission();
        }

//        AppHandler.readData(this);
    }

    private final ActivityResultLauncher<String> requestPermissionLauncher =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), new ActivityResultCallback<Boolean>() {
                @Override
                public void onActivityResult(Boolean result) {
                    if (result)
                        Log.d(MainActivity.class.getSimpleName(), "Permission granted for notifications");
                }
            });

    @RequiresApi(api = Build.VERSION_CODES.TIRAMISU)
    private void checkNotificationsPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED) {
            Log.d(MainActivity.class.getSimpleName(), "Permission for notifications checked");
        } else if (shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
            Log.d(MainActivity.class.getSimpleName(), "Permission for notifications been denied");
        } else {
            requestPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }


    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readExtras(intent);
    }

    @Override
    protected void onResume() {
        super.onResume();
        resumed = true;
        showUnseenTrivia();
    }

    @Override
    protected void onPause() {
        resumed = false;
        super.onPause();
    }

    /** Shows the daily trivia received by push the first time the app is opened after it. */
    private void showUnseenTrivia() {
        if (triviaDialog != null && triviaDialog.isShowing())
            return;
        triviaDialog = TriviaDialog.showIfUnseen(this);
    }

    @Override
    protected void onDestroy() {
        if (triviaDialog != null && triviaDialog.isShowing())
            triviaDialog.dismiss();
        if (mHandler != null)
            mHandler.removeCallbacksAndMessages(null);
        mHandler = null;
        super.onDestroy();
    }

    /**
     * Sends a message to the running MainActivity. Safe to call from services and background
     * threads when the activity isn't running (the message is then dropped).
     */
    public static void sendToMainActivity(int what, Object obj) {
        Handler handler = mHandler;
        if (handler != null)
            handler.sendMessage(handler.obtainMessage(what, obj));
    }

    /**
     * Opens the live stream in the YouTube app, or the browser if YouTube isn't installed.
     * Replaces the discontinued YouTube Android Player API.
     */
    private void openYouTubeVideo(String videoId) {
        if (videoId == null || videoId.isEmpty())
            return;
        Intent intent = new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/watch?v=" + Uri.encode(videoId)));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException ex) {
            Toast.makeText(this, R.string.no_app_to_open_video, Toast.LENGTH_LONG).show();
        }
    }

    private void readExtras(Intent intent) {
        //on Push notification go to request tab
        if (intent.getExtras() != null && intent.getExtras().containsKey(Constant.EXTRA_FRAGMENT_ID)) {
            int fragmentId = intent.getExtras().getInt(Constant.EXTRA_FRAGMENT_ID);
            if (adapter.getCount() > fragmentId)
                viewPager.setCurrentItem(fragmentId, true);
        }
    }

    private void setLiveLink(boolean isLive) {
        if (isLive)
            img_live.setVisibility(View.VISIBLE);
        else
            img_live.setVisibility(View.GONE);
    }

    private void setTitle(String title) {
        if (txt_tab_title == null)
            txt_tab_title = findViewById(R.id.txt_tab_title);
        txt_tab_title.setText(title);
    }

    private ViewPager setTabView() {
        PageBuilder pageBuilder = new PageBuilder();
        for (String title : TAB_TITLES) {
            pageBuilder.addPage(title);
        }
        Fragment[] fragments = new Fragment[]{new LiveFragment(), new FixtureFragment(), new StandingFragment(),
                new PlayersFragment(), new BradbyExpressFragment()};
        pageBuilder.setFragments(fragments);
        adapter = new PageAdapter(
                getSupportFragmentManager(), pageBuilder);

        ViewPager viewPager = findViewById(R.id.viewpager);
        viewPager.setAdapter(adapter);

        SmartTabLayout viewPagerTab = findViewById(R.id.viewpager_tab);
        viewPagerTab.setViewPager(viewPager);

        viewPagerTab.setOnPageChangeListener(new ViewPager.OnPageChangeListener() {
            @Override
            public void onPageScrolled(int position, float positionOffset, int positionOffsetPixels) {

            }

            @Override
            public void onPageSelected(int position) {
                setTitle(TAB_TITLES[position]);
                img_live.setVisibility(View.GONE);
                spnSelector.setVisibility(View.GONE);
                switch (position) {
                    case 0:
                        setLiveLink(!sharedPreferences.getString(Constant.PREFERENCES_LIVE_LINK, "").equals(""));
                        spnSelector.setVisibility(View.GONE);
                        break;
                    case 1:
                        img_live.setVisibility(View.GONE);
                        spnSelector.setVisibility(View.VISIBLE);
                        break;
                }
            }

            @Override
            public void onPageScrollStateChanged(int state) {

            }
        });

        return viewPager;
    }

    private void setSpinner() {

        new Thread(new Runnable() {
            @Override
            public void run() {
                List<String> years = AppHandler.getMatchYears(MainActivity.this);
                List<String> yearArray = new ArrayList<>();
                String lastYear = "";
                for (String year : years) {
                    if (!lastYear.equals(year)) {
                        lastYear = year;
                        yearArray.add(year);
                    }
                }

                final ArrayAdapter<String> dataAdapter = new ArrayAdapter<>(MainActivity.this,
                        android.R.layout.simple_spinner_item, yearArray);
                dataAdapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);

                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        spnSelector.setAdapter(dataAdapter);
                    }
                });
            }
        }).start();

    }

    private void syncData() {

        boolean isFirstSync = sharedPreferences.getBoolean(Constant.SHEARED_PREFEREANCE_SERVER_CHANGE_ACCEPTED, false);

        long time;
        if (!isFirstSync) {
            sharedPreferences.edit().putBoolean(Constant.SHEARED_PREFEREANCE_SERVER_CHANGE_ACCEPTED, true).apply();
            time = AppConfig.DEFAULT_TIME_STAMP;
        } else
            time = sharedPreferences.getLong(Constant.PREFERENCES_LAST_SYNC, AppConfig.DEFAULT_TIME_STAMP);

        AppHandler.callSync(this, time);
        setSpinner();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        super.onCreateOptionsMenu(menu);
        getMenuInflater().inflate(R.menu.menu_main, menu);

        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {

        // Resource IDs are not compile-time constants from AGP 8, so a switch can't be used.
        int id = item.getItemId();
        if (id == R.id.menu_about) {
            startActivity(new Intent(getApplicationContext(), AboutUsActivity.class));
        } else if (id == R.id.menu_fan_polls) {
            startActivity(new Intent(getApplicationContext(), FanPollActivity.class));
        } else if (id == R.id.menu_sync) {
            syncData();
        } else {
            return super.onOptionsItemSelected(item);
        }
        return true;
    }
}
