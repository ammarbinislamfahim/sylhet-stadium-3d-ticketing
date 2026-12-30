package com.sics.core.text;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.MatchFormat;
import com.sics.core.stadium.SylhetStadiumBlueprint;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DisplayTextTest {

    private final MatchEvent evening = SylhetStadiumBlueprint.defaultMatches().get(0);
    private final MatchEvent test = SylhetStadiumBlueprint.defaultMatches().get(1);

    @Test
    void readsMatchTitleDateAndTime() {
        assertEquals("Sylhet Strikers v Rangpur Riders", DisplayText.teams(evening));
        assertEquals("18", DisplayText.day(evening));
        assertEquals("Dec", DisplayText.month(evening));
        assertEquals("BPL T20, Friday 6:30 pm", DisplayText.formatAndTime(evening));
        assertEquals("10 Jan, 9:30 am", DisplayText.dateAndTime(test));
    }

    @Test
    void ballAndLightFollowTheMatch() {
        assertFalse(DisplayText.isRedBall(evening.getFormat()));
        assertTrue(DisplayText.isRedBall(test.getFormat()));
        assertTrue(DisplayText.startsUnderLights(evening));
        assertFalse(DisplayText.startsUnderLights(test));
    }

    @Test
    void survivesTitlesAndDatesItDoesNotKnow() {
        MatchEvent odd = new MatchEvent(9L, "Charity Match", MatchFormat.INTL_ODI, "to be announced", "Sylhet");
        assertEquals("Charity Match", DisplayText.teams(odd));
        assertEquals("", DisplayText.day(odd));
        assertEquals("International ODI", DisplayText.formatAndTime(odd));
    }

    @Test
    void namesStandsAndPrices() {
        assertEquals("Grand Stand, upper east", DisplayText.standName("Grand Stand (Upper East)"));
        assertEquals("Club House, Zero Waste Zone", DisplayText.standName("Club House (Zero Waste Zone)"));
        assertEquals("Western Gallery", DisplayText.standName("Western Gallery"));
        assertArrayEquals(new int[]{200, 250, 500, 600, 2000}, DisplayText.priceSteps(
                SylhetStadiumBlueprint.defaultStandsForMatch(1L, MatchFormat.BPL_T20)));
        assertEquals("৳2,000", DisplayText.taka(2000));
    }

    @Test
    void acceptsTheWaysPeopleTypeTheirMobileNumber() {
        assertTrue(DisplayText.isBangladeshMobile("01712345678"));
        assertTrue(DisplayText.isBangladeshMobile("+880 1712-345678"));
        assertFalse(DisplayText.isBangladeshMobile("0171234567"));
        assertFalse(DisplayText.isBangladeshMobile(""));
    }
}
