package lk.rc07.ten_years.touchdown.models;

import java.util.List;

/**
 * A fan poll from GET /api/fan-polls. Field names match the API's JSON, which Gson maps by name.
 * Votes and percentages are only present once this device has voted, or the poll is completed.
 */
public class FanPoll {

    public static final String STATUS_LIVE = "live";
    public static final String STATUS_COMPLETED = "completed";

    private int id;
    private String question;
    private String status;
    private boolean voted;
    private Integer selected_option_id;
    /** ISO-8601 time voting closes. Null or empty means no closing time. */
    private String voting_closes_at;
    /** ISO-8601 time a completed poll's results stop being shown. */
    private String results_visible_until;
    private List<Integer> winner_option_ids;
    private List<Option> options;

    public static class Option {
        private int id;
        private String label;
        private Integer votes;
        private Double percent;

        public int getId() {
            return id;
        }

        public String getLabel() {
            return label == null ? "" : label;
        }

        public Integer getVotes() {
            return votes;
        }

        public Double getPercent() {
            return percent;
        }
    }

    public int getId() {
        return id;
    }

    public String getQuestion() {
        return question == null ? "" : question;
    }

    public String getStatus() {
        return status;
    }

    public boolean isLive() {
        return STATUS_LIVE.equals(status);
    }

    public boolean isVoted() {
        return voted;
    }

    public Integer getSelectedOptionId() {
        return selected_option_id;
    }

    public String getVotingClosesAt() {
        return voting_closes_at;
    }

    public String getResultsVisibleUntil() {
        return results_visible_until;
    }

    public boolean isWinner(int optionId) {
        return winner_option_ids != null && winner_option_ids.contains(optionId);
    }

    public List<Option> getOptions() {
        return options;
    }

    /** True when this device can still vote: the poll is live and it hasn't voted. */
    public boolean canVote() {
        return isLive() && !voted;
    }
}
