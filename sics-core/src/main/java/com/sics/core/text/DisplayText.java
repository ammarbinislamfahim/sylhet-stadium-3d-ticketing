package com.sics.core.text;

import com.sics.core.model.MatchEvent;
import com.sics.core.model.MatchFormat;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.SeatIntelligenceEngine;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** The words both apps show for matches, stands and seats, so desktop and Android always say the same thing. */
public final class DisplayText {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
    private static final DateTimeFormatter WEEKDAY = DateTimeFormatter.ofPattern("EEEE", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final Pattern BD_MOBILE = Pattern.compile("(?:\\+?88)?01[3-9]\\d{8}");
    private static final int FLOODLIGHT_HOUR = 17;

    private DisplayText() {
    }

    /** "Sylhet Strikers v Rangpur Riders", without the competition in front. */
    public static String teams(MatchEvent match) {
        String title = match.getTitle();
        int cut = title.indexOf('•');
        String teams = cut >= 0 ? title.substring(cut + 1) : title;
        return teams.trim().replace(" vs. ", " v ").replace(" vs ", " v ");
    }

    public static String day(MatchEvent match) {
        LocalDateTime at = startOf(match);
        return at == null ? "" : DAY.format(at);
    }

    public static String month(MatchEvent match) {
        LocalDateTime at = startOf(match);
        return at == null ? "" : MONTH.format(at);
    }

    /** "BPL T20, Friday 6:30 pm". */
    public static String formatAndTime(MatchEvent match) {
        LocalDateTime at = startOf(match);
        String format = match.getFormat().getLabel();
        return at == null ? format
                : format + ", " + WEEKDAY.format(at) + " " + TIME.format(at).toLowerCase(Locale.ENGLISH);
    }

    /** "18 Dec, 6:30 pm". */
    public static String dateAndTime(MatchEvent match) {
        LocalDateTime at = startOf(match);
        return at == null ? match.getMatchDateIso()
                : DAY.format(at) + " " + MONTH.format(at) + ", " + TIME.format(at).toLowerCase(Locale.ENGLISH);
    }

    /** Tests are played with a red ball before a white sightscreen, limited-overs matches the other way round. */
    public static boolean isRedBall(MatchFormat format) {
        return format == MatchFormat.INTL_TEST;
    }

    /** True when the match starts late enough to be played under floodlights. */
    public static boolean startsUnderLights(MatchEvent match) {
        LocalDateTime at = startOf(match);
        return at != null && at.getHour() >= FLOODLIGHT_HOUR;
    }

    /** Name short enough to hang on the stand itself. */
    public static String shortStandName(String standCode, String displayName) {
        switch (standCode) {
            case "GRAND_STAND_UPPER_EAST": return "Upper east";
            case "GRAND_STAND_UPPER_WEST": return "Upper west";
            case "GRAND_STAND_LOWER_EAST": return "Lower east";
            case "GRAND_STAND_LOWER_WEST": return "Lower west";
            case "CLUB_HOUSE_ZERO_WASTE": return "Zero Waste Zone";
            case "CLUB_HOUSE_UPPER": return "Club House upper";
            case "SHAHEED_ABU_SAYED": return "Shaheed Abu Sayed";
            case "SHAHEED_TURAB": return "Shaheed Turab";
            case "GREEN_GALLERY": return "Green Gallery";
            default: return displayName;
        }
    }

    /** "Grand Stand, upper east" instead of "Grand Stand (Upper East)". */
    public static String standName(String displayName) {
        int open = displayName.indexOf(" (");
        if (open < 0 || !displayName.endsWith(")")) return displayName;
        String part = displayName.substring(open + 2, displayName.length() - 1);
        String base = displayName.substring(0, open);
        if (part.startsWith("Upper") || part.startsWith("Lower")) {
            part = part.toLowerCase(Locale.ENGLISH);
        }
        return base + ", " + part;
    }

    /** Where the seat looks from, in the words a cricket follower uses. */
    public static String angle(SeatIntelligenceEngine.SeatReport report) {
        switch (report.getAxisLabel()) {
            case "Straight Bowler End": return "Behind the bowler's arm";
            case "Angled Mid-Wicket": return "At an angle to the pitch";
            case "Square Boundary": return "Side-on to the pitch";
            default: return report.getAxisLabel();
        }
    }

    public static String cover(SeatIntelligenceEngine.SeatReport report) {
        switch (report.getShadeLabel()) {
            case "Full Roof Shade":
            case "Floodlit · Roof Cover": return "Under the roof";
            case "Tensile Sail Shade": return "Under the sails";
            case "Upper Sail Shade": return "Partly under the sails";
            case "Hillside Open Sun": return "Open hillside, no shade";
            case "Open Terrace Sun": return "Open to the sun";
            case "Floodlit Open Air": return "Open air";
            default: return report.getShadeLabel();
        }
    }

    public static String taka(int amount) {
        return "৳" + String.format(Locale.ENGLISH, "%,d", amount);
    }

    /** The different ticket prices of a match, cheapest first. */
    public static int[] priceSteps(List<StandSection> stands) {
        return stands.stream().mapToInt(StandSection::getPriceBdt).distinct().sorted().toArray();
    }

    public static boolean isBangladeshMobile(String raw) {
        return raw != null && BD_MOBILE.matcher(raw.replaceAll("[\\s-]", "")).matches();
    }

    private static LocalDateTime startOf(MatchEvent match) {
        try {
            return LocalDateTime.parse(match.getMatchDateIso().replace(' ', 'T'));
        } catch (DateTimeParseException ex) {
            return null;
        }
    }
}
