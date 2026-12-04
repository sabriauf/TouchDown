package lk.rc07.ten_years.touchdown.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TriviaShareTextTest {

    private static final String LINK = "Get the TouchDown app: https://play.google.com/store/apps/details?id=lk.rc07.ten_years.touchdown";

    @Test
    public void includesTitleMessageAndLink() {
        assertEquals("Rugby trivia\nWho scored the first try in 1920?\n\n" + LINK,
                TriviaDialog.buildShareText(" Rugby trivia ", "Who scored the first try in 1920?", LINK));
    }

    @Test
    public void skipsEmptyTitle() {
        assertEquals("Only the message\n\n" + LINK, TriviaDialog.buildShareText("", "Only the message", LINK));
    }

    @Test
    public void linkOnlyWhenNoText() {
        assertEquals(LINK, TriviaDialog.buildShareText(null, "  ", LINK));
    }
}
