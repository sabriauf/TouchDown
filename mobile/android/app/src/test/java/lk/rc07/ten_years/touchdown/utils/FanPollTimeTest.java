package lk.rc07.ten_years.touchdown.utils;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class FanPollTimeTest {

    // 2026-12-15T15:05:00Z
    private static final long EXPECTED = 1797347100000L;

    @Test
    public void parsesApiFormats() {
        assertEquals(EXPECTED, FanPollTime.parse("2026-12-15T15:05:00+00:00"));
        assertEquals(EXPECTED, FanPollTime.parse("2026-12-15T15:05:00Z"));
        assertEquals(EXPECTED, FanPollTime.parse("2026-12-15T15:05:00.123456Z"));
        assertEquals(EXPECTED, FanPollTime.parse("2026-12-15T15:05:00"));
        assertEquals(EXPECTED, FanPollTime.parse("2026-12-15T20:35:00+05:30"));
    }

    @Test
    public void missingOrBadTimeMeansNoTime() {
        assertEquals(FanPollTime.NO_TIME, FanPollTime.parse(null));
        assertEquals(FanPollTime.NO_TIME, FanPollTime.parse(""));
        assertEquals(FanPollTime.NO_TIME, FanPollTime.parse("  "));
        assertEquals(FanPollTime.NO_TIME, FanPollTime.parse("tomorrow"));
    }

    @Test
    public void formatsRemainingTime() {
        assertEquals("2d 4h", FanPollTime.formatRemaining((2 * 86400 + 4 * 3600 + 59) * 1000L));
        assertEquals("3h 05m", FanPollTime.formatRemaining((3 * 3600 + 5 * 60) * 1000L));
        assertEquals("4m 09s", FanPollTime.formatRemaining((4 * 60 + 9) * 1000L));
        assertEquals("9s", FanPollTime.formatRemaining(9000L));
        assertEquals("0s", FanPollTime.formatRemaining(-5000L));
    }

    @Test
    public void formatsPercent() {
        assertEquals("62.5%", FanPollTime.formatPercent(62.5));
        assertEquals("40%", FanPollTime.formatPercent(40.0));
        assertEquals("0%", FanPollTime.formatPercent(null));
    }
}
