package lk.rc07.ten_years.touchdown.utils;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Time helpers for fan polls. Plain Java, so it runs in unit tests.
 * minSdk is 23, so java.time and the "XXX" offset pattern can't be used.
 */
public final class FanPollTime {

    public static final long NO_TIME = -1;

    private FanPollTime() {
    }

    /**
     * Parses an API time such as "2026-12-15T15:05:00+00:00", "2026-12-15T15:05:00.123Z" or
     * "2026-12-15T15:05:00" (read as UTC). Returns epoch milliseconds, or NO_TIME when the value is
     * null, empty or unreadable.
     */
    public static long parse(String value) {
        if (value == null)
            return NO_TIME;
        String s = value.trim();
        if (s.isEmpty())
            return NO_TIME;

        // Drop fractional seconds.
        int dot = s.indexOf('.', 19);
        if (dot == 19) {
            int end = dot + 1;
            while (end < s.length() && Character.isDigit(s.charAt(end)))
                end++;
            s = s.substring(0, dot) + s.substring(end);
        }

        // Normalise the zone to +hhmm for the "Z" pattern.
        if (s.endsWith("Z") || s.endsWith("z"))
            s = s.substring(0, s.length() - 1) + "+0000";
        else if (s.length() == 19)
            s = s + "+0000";
        else if (s.length() == 25 && s.charAt(22) == ':')
            s = s.substring(0, 22) + s.substring(23);

        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssZ", Locale.US);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        format.setLenient(false);
        try {
            return format.parse(s).getTime();
        } catch (ParseException | NullPointerException ex) {
            return NO_TIME;
        }
    }

    /**
     * Time left as "2d 4h", "3h 05m", "4m 09s" or "9s". Returns "0s" when the time has passed.
     */
    public static String formatRemaining(long millis) {
        long total = Math.max(0, millis) / 1000;
        long days = total / 86400;
        long hours = (total % 86400) / 3600;
        long minutes = (total % 3600) / 60;
        long seconds = total % 60;
        if (days > 0)
            return String.format(Locale.US, "%dd %dh", days, hours);
        if (hours > 0)
            return String.format(Locale.US, "%dh %02dm", hours, minutes);
        if (minutes > 0)
            return String.format(Locale.US, "%dm %02ds", minutes, seconds);
        return String.format(Locale.US, "%ds", seconds);
    }

    /** Percent with at most one decimal, as the API sends it: "62.5%", "40%". */
    public static String formatPercent(Double percent) {
        double p = percent == null ? 0 : percent;
        if (p == Math.rint(p))
            return String.format(Locale.US, "%d%%", (long) p);
        return String.format(Locale.US, "%.1f%%", p);
    }
}
