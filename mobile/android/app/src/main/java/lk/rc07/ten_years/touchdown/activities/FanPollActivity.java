package lk.rc07.ten_years.touchdown.activities;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.format.DateUtils;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import lk.rc07.ten_years.touchdown.R;
import lk.rc07.ten_years.touchdown.config.Constant;
import lk.rc07.ten_years.touchdown.models.FanPoll;
import lk.rc07.ten_years.touchdown.utils.FanPollApi;
import lk.rc07.ten_years.touchdown.utils.FanPollTime;

/**
 * Shows fan polls: one poll (opened from a fan_poll or fan_poll_result push, or on launch), or every
 * poll the server currently shows (from the menu). Fans vote on a live poll once; after voting, and
 * once voting has closed, they see the results.
 */
public class FanPollActivity extends AppCompatActivity {

    public static final String EXTRA_POLL_ID = "fan_poll_id";
    private static final int NO_POLL = -1;
    private static final String PREF_PROMPTED = "fan_polls_prompted";
    private static final long TICK_MS = 1000;
    /** Wait a moment after the closing time before reloading, so the server has closed the poll. */
    private static final long CLOSE_RELOAD_DELAY_MS = 3000;

    private int pollId = NO_POLL;
    private final List<FanPoll> polls = new ArrayList<>();
    private final List<TextView> statusViews = new ArrayList<>();
    /** Polls already reloaded after their closing time, so a slow server can't cause a reload loop. */
    private final Set<Integer> reloadedAfterClose = new HashSet<>();
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean loading;

    private ProgressBar progress;
    private TextView message;
    private View scroll;
    private LinearLayout list;
    private Button retry;

    /** Opens one poll. */
    public static Intent intentFor(Context context, int pollId) {
        Intent intent = new Intent(context, FanPollActivity.class);
        intent.putExtra(EXTRA_POLL_ID, pollId);
        return intent;
    }

    /**
     * Called on launch. Opens the newest live poll this device hasn't voted on, once per poll, because
     * a fan_poll push is missed when the app is closed or notifications are off.
     */
    public static void openUnvotedPoll(final Activity activity) {
        FanPollApi.listPolls(activity, new FanPollApi.Callback<List<FanPoll>>() {
            @Override
            public void onSuccess(List<FanPoll> result) {
                if (activity.isFinishing() || activity.isDestroyed())
                    return;
                for (FanPoll poll : result) {
                    if (poll.canVote() && !wasPrompted(activity, poll.getId())) {
                        activity.startActivity(intentFor(activity, poll.getId()));
                        return;
                    }
                }
            }

            @Override
            public void onError(int httpCode, String message) {
                // Not important enough to bother the user on launch.
            }
        });
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(Constant.MY_PREFERENCES, Context.MODE_PRIVATE);
    }

    private static boolean wasPrompted(Context context, int id) {
        return prefs(context).getStringSet(PREF_PROMPTED, new HashSet<String>()).contains(String.valueOf(id));
    }

    private static void markPrompted(Context context, int id) {
        Set<String> ids = new HashSet<>(prefs(context).getStringSet(PREF_PROMPTED, new HashSet<String>()));
        if (ids.add(String.valueOf(id)))
            prefs(context).edit().putStringSet(PREF_PROMPTED, ids).apply();
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_fan_poll);
        getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);

        progress = findViewById(R.id.progress_fan_poll);
        message = findViewById(R.id.txt_fan_poll_message);
        scroll = findViewById(R.id.scroll_fan_poll);
        list = findViewById(R.id.layout_fan_poll_list);
        retry = findViewById(R.id.btn_fan_poll_retry);

        findViewById(R.id.btn_fan_poll_close).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });
        retry.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                load();
            }
        });

        readIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        readIntent(intent);
    }

    private void readIntent(Intent intent) {
        pollId = intent.getIntExtra(EXTRA_POLL_ID, NO_POLL);
        // Opening a poll counts as being asked, so the launch check doesn't open it a second time.
        if (pollId != NO_POLL)
            markPrompted(this, pollId);
        ((TextView) findViewById(R.id.txt_fan_poll_heading))
                .setText(pollId == NO_POLL ? R.string.fan_polls_heading : R.string.fan_poll_heading);
        reloadedAfterClose.clear();
        load();
    }

    @Override
    protected void onResume() {
        super.onResume();
        handler.removeCallbacks(ticker);
        handler.post(ticker);
    }

    @Override
    protected void onPause() {
        handler.removeCallbacksAndMessages(null);
        super.onPause();
    }

    private void load() {
        loading = true;
        progress.setVisibility(View.VISIBLE);
        message.setVisibility(View.GONE);
        retry.setVisibility(View.GONE);
        if (polls.isEmpty())
            scroll.setVisibility(View.GONE);

        if (pollId == NO_POLL) {
            FanPollApi.listPolls(this, new FanPollApi.Callback<List<FanPoll>>() {
                @Override
                public void onSuccess(List<FanPoll> result) {
                    showPolls(result);
                }

                @Override
                public void onError(int httpCode, String serverMessage) {
                    showError(httpCode, serverMessage);
                }
            });
        } else {
            FanPollApi.getPoll(this, pollId, new FanPollApi.Callback<FanPoll>() {
                @Override
                public void onSuccess(FanPoll result) {
                    List<FanPoll> one = new ArrayList<>();
                    one.add(result);
                    showPolls(one);
                }

                @Override
                public void onError(int httpCode, String serverMessage) {
                    showError(httpCode, serverMessage);
                }
            });
        }
    }

    private boolean isGone() {
        return isFinishing() || isDestroyed();
    }

    private void showPolls(List<FanPoll> result) {
        if (isGone())
            return;
        loading = false;
        progress.setVisibility(View.GONE);
        polls.clear();
        polls.addAll(result);
        if (polls.isEmpty()) {
            scroll.setVisibility(View.GONE);
            showMessage(getString(R.string.fan_poll_none), false);
            return;
        }
        message.setVisibility(View.GONE);
        scroll.setVisibility(View.VISIBLE);
        render();
    }

    private void showError(int httpCode, String serverMessage) {
        if (isGone())
            return;
        loading = false;
        progress.setVisibility(View.GONE);
        if (httpCode == FanPollApi.HTTP_NOT_FOUND) {
            polls.clear();
            scroll.setVisibility(View.GONE);
            showMessage(getString(R.string.fan_poll_gone), false);
        } else if (!polls.isEmpty()) {
            // Keep showing what we have; a failed refresh only needs a short note.
            Toast.makeText(this, errorText(httpCode, serverMessage), Toast.LENGTH_LONG).show();
        } else {
            scroll.setVisibility(View.GONE);
            showMessage(errorText(httpCode, serverMessage), true);
        }
    }

    private String errorText(int httpCode, String serverMessage) {
        if (httpCode == 0)
            return getString(R.string.fan_poll_offline);
        if (serverMessage != null && !serverMessage.trim().isEmpty())
            return serverMessage;
        return getString(R.string.fan_poll_error);
    }

    private void showMessage(String text, boolean canRetry) {
        message.setText(text);
        message.setVisibility(View.VISIBLE);
        retry.setVisibility(canRetry ? View.VISIBLE : View.GONE);
    }

    private void render() {
        list.removeAllViews();
        statusViews.clear();
        for (FanPoll poll : polls) {
            View card = getLayoutInflater().inflate(R.layout.component_fan_poll_card, list, false);
            bindCard(card, poll);
            list.addView(card);
        }
        updateStatuses();
    }

    private void bindCard(View card, final FanPoll poll) {
        ((TextView) card.findViewById(R.id.txt_poll_question)).setText(poll.getQuestion());
        TextView status = card.findViewById(R.id.txt_poll_status);
        status.setTag(poll);
        statusViews.add(status);

        final LinearLayout options = card.findViewById(R.id.layout_poll_options);
        TextView footer = card.findViewById(R.id.txt_poll_footer);
        List<FanPoll.Option> items = poll.getOptions() == null
                ? new ArrayList<FanPoll.Option>() : poll.getOptions();

        if (poll.canVote()) {
            for (final FanPoll.Option option : items) {
                Button button = (Button) getLayoutInflater()
                        .inflate(R.layout.component_fan_poll_option, options, false);
                button.setText(option.getLabel());
                button.setOnClickListener(new View.OnClickListener() {
                    @Override
                    public void onClick(View v) {
                        vote(poll, option, options);
                    }
                });
                options.addView(button);
            }
            footer.setText(R.string.fan_poll_vote_to_see);
        } else {
            for (FanPoll.Option option : items)
                options.addView(resultRow(options, poll, option));

            if (poll.isLive()) {
                footer.setText(R.string.fan_poll_you_voted);
            } else {
                long until = FanPollTime.parse(poll.getResultsVisibleUntil());
                if (until == FanPollTime.NO_TIME) {
                    footer.setVisibility(View.GONE);
                } else {
                    footer.setText(getString(R.string.fan_poll_results_until,
                            DateUtils.formatDateTime(this, until, DateUtils.FORMAT_SHOW_DATE
                                    | DateUtils.FORMAT_SHOW_TIME | DateUtils.FORMAT_ABBREV_MONTH)));
                }
            }
        }
    }

    private View resultRow(ViewGroup parent, FanPoll poll, FanPoll.Option option) {
        View row = getLayoutInflater().inflate(R.layout.component_fan_poll_result_row, parent, false);
        boolean selected = poll.getSelectedOptionId() != null && poll.getSelectedOptionId() == option.getId();
        boolean winner = !poll.isLive() && poll.isWinner(option.getId());

        String label = option.getLabel();
        if (winner)
            label = getString(R.string.fan_poll_winner, label);
        if (selected)
            label = getString(R.string.fan_poll_your_vote, label);
        ((TextView) row.findViewById(R.id.txt_result_label)).setText(label);
        ((TextView) row.findViewById(R.id.txt_result_percent))
                .setText(FanPollTime.formatPercent(option.getPercent()));

        ProgressBar bar = row.findViewById(R.id.progress_result);
        double percent = option.getPercent() == null ? 0 : option.getPercent();
        bar.setProgress((int) Math.round(percent * 10));
        int color = ContextCompat.getColor(this, winner || selected ? R.color.tab_background : R.color.background_blue);
        bar.setProgressTintList(ColorStateList.valueOf(color));

        TextView votes = row.findViewById(R.id.txt_result_votes);
        if (option.getVotes() == null) {
            votes.setVisibility(View.GONE);
        } else {
            int count = option.getVotes();
            votes.setText(getResources().getQuantityString(R.plurals.fan_poll_votes, count, count));
        }
        return row;
    }

    private void vote(final FanPoll poll, FanPoll.Option option, final LinearLayout options) {
        setButtonsEnabled(options, false);
        FanPollApi.vote(this, poll.getId(), option.getId(), new FanPollApi.Callback<FanPoll>() {
            @Override
            public void onSuccess(FanPoll result) {
                if (isGone())
                    return;
                int index = indexOf(poll.getId());
                if (index >= 0)
                    polls.set(index, result);
                render();
            }

            @Override
            public void onError(int httpCode, String serverMessage) {
                if (isGone())
                    return;
                Toast.makeText(FanPollActivity.this, errorText(httpCode, serverMessage), Toast.LENGTH_LONG).show();
                if (httpCode == 0) {
                    setButtonsEnabled(options, true);
                } else {
                    // Already voted, or voting closed: reload to show the poll as it is now.
                    load();
                }
            }
        });
    }

    private int indexOf(int id) {
        for (int i = 0; i < polls.size(); i++)
            if (polls.get(i).getId() == id)
                return i;
        return -1;
    }

    private static void setButtonsEnabled(ViewGroup group, boolean enabled) {
        for (int i = 0; i < group.getChildCount(); i++)
            group.getChildAt(i).setEnabled(enabled);
    }

    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            updateStatuses();
            handler.postDelayed(this, TICK_MS);
        }
    };

    /** Updates each poll's countdown, and reloads once a live poll's closing time has passed. */
    private void updateStatuses() {
        long now = System.currentTimeMillis();
        boolean reload = false;
        for (TextView status : statusViews) {
            FanPoll poll = (FanPoll) status.getTag();
            if (!poll.isLive()) {
                status.setText(R.string.fan_poll_final_results);
                continue;
            }
            long closes = FanPollTime.parse(poll.getVotingClosesAt());
            if (closes == FanPollTime.NO_TIME) {
                status.setText(R.string.fan_poll_open);
            } else if (closes > now) {
                status.setText(getString(R.string.fan_poll_closes_in, FanPollTime.formatRemaining(closes - now)));
            } else {
                status.setText(R.string.fan_poll_closed);
                // Stop voting on this device straight away; the server refuses late votes anyway.
                View card = (View) status.getParent();
                setButtonsEnabled((ViewGroup) card.findViewById(R.id.layout_poll_options), false);
                if (!loading && now - closes >= CLOSE_RELOAD_DELAY_MS && reloadedAfterClose.add(poll.getId()))
                    reload = true;
            }
        }
        if (reload)
            load();
    }
}
