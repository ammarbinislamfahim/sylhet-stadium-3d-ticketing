package com.sics.android.view;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.res.Configuration;
import android.graphics.Outline;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.sics.android.controller.MobileBookingController;
import com.sics.android.model.AndroidSessionModel;
import com.sics.core.model.Booking;
import com.sics.core.model.MatchEvent;
import com.sics.core.model.Seat;
import com.sics.core.model.SeatAlreadyBookedException;
import com.sics.core.model.SeatStatus;
import com.sics.core.model.StandSection;
import com.sics.core.stadium.CameraMode;
import com.sics.core.stadium.SeatIntelligenceEngine;
import com.sics.core.stadium.StadiumShot;
import com.sics.core.stadium.StadiumShots;
import com.sics.core.stadium.ViewScale;
import com.sics.core.text.DisplayText;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The whole app on one screen: the ground from edge to edge, and lying on it what is needed at each step. */
public final class MainActivity extends AppCompatActivity {

    private enum Panel { LOADING, STANDS, SEATS, BOOKING, TICKET, SERVER }

    private final MobileBookingController controller = new MobileBookingController();
    private final AndroidSessionModel model = controller.getModel();
    private GroundView ground;
    private Thumbnails thumbnails;
    private Skin skin;
    private FrameLayout root;
    private LinearLayout header;
    private LinearLayout under;
    private int shelfAt;
    private ScrollView scroll;
    private LinearLayout content;
    private LinearLayout actions;
    private Insets bars = Insets.NONE;
    private int keyboard;

    private Panel panel = Panel.LOADING;
    private StandSection stand;
    private String block;
    private int budget;
    private String notice;
    private String name = "";
    private String phone = "";
    private Booking ticket;
    private Seat ticketSeat;
    private boolean fresh;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        thumbnails = new Thumbnails();
        ground = new GroundView(this);
        ground.setView(s -> controller.analyzeSeat(s).getSightlineScore());
        ground.setOnStand(this::openStand);
        ground.setOnSeat(this::chooseSeat);
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (!goBack()) finish();
            }
        });
        buildFrame();
        controller.connect(model.getServerUrl(), this::dataArrived);
    }

    @Override
    protected void onDestroy() {
        ground.close();
        thumbnails.close();
        controller.close();
        super.onDestroy();
    }

    @Override
    public void onConfigurationChanged(Configuration now) {
        super.onConfigurationChanged(now);
        buildFrame();
    }

    // ------------------------------------------------------------------ frame

    private boolean isWide() {
        return getResources().getConfiguration().orientation == Configuration.ORIENTATION_LANDSCAPE;
    }

    /** Something to fill in or a ticket: it covers the ground. */
    private boolean isSheet() {
        return panel == Panel.BOOKING || panel == Panel.TICKET || panel == Panel.SERVER;
    }

    private void buildFrame() {
        skin = new Skin(this, !model.isNightFloodlights());
        if (ground.getParent() != null) ((ViewGroup) ground.getParent()).removeView(ground);
        root = new FrameLayout(this);
        root.setBackgroundColor(skin.floor);
        root.addView(ground, new FrameLayout.LayoutParams(-1, -1));
        header = column(9);
        root.addView(header, new FrameLayout.LayoutParams(-1, -2, Gravity.TOP));

        under = column(0);
        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setVerticalFadingEdgeEnabled(true);
        scroll.setFadingEdgeLength(skin.dp(30));
        content = column(12);
        content.setClipToPadding(false);
        content.setClipChildren(false);
        scroll.addView(content, new ViewGroup.LayoutParams(-1, -2));
        under.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        actions = column(10);
        under.addView(actions, new LinearLayout.LayoutParams(-1, -2));
        root.addView(under, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        View.OnLayoutChangeListener sized = (v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) makeRoom();
        };
        root.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            if (r - l != or - ol || b - t != ob - ot) root.post(this::fitInsets);
        });
        under.addOnLayoutChangeListener(sized);
        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            keyboard = insets.getInsets(WindowInsetsCompat.Type.ime()).bottom;
            fitInsets();
            return insets;
        });
        setContentView(root);
        ViewCompat.requestApplyInsets(root);
        ground.setUnderLights(model.isNightFloodlights());
        rebuild();
    }

    /** Whether what lies on the ground is only as high as its content. */
    private boolean isLow() {
        return panel == Panel.SEATS && isSeated() || !isWide() && (panel == Panel.STANDS || panel == Panel.LOADING);
    }

    private void fitInsets() {
        boolean wide = isWide();
        boolean sheet = isSheet();
        int side = skin.dp(16);
        int column = skin.dp(384);
        int free = wide && !sheet ? column + bars.right : 0;
        header.setPadding(side + bars.left, bars.top + skin.dp(8), side + (wide ? free : bars.right), 0);
        ground.setTopCovered(bars.top + skin.dp(panel == Panel.STANDS || panel == Panel.LOADING ? 136 : 60));

        FrameLayout.LayoutParams p = (FrameLayout.LayoutParams) under.getLayoutParams();
        p.width = free == 0 ? -1 : free;
        p.height = isLow() ? -2 : wide || sheet ? -1 : Math.round(root.getHeight() * 0.62f);
        p.gravity = Gravity.BOTTOM | Gravity.END;
        under.setLayoutParams(p);
        under.setGravity(wide ? Gravity.CENTER_VERTICAL : Gravity.TOP);
        LinearLayout.LayoutParams fill = (LinearLayout.LayoutParams) scroll.getLayoutParams();
        boolean hug = isLow() || wide && panel == Panel.STANDS;
        fill.height = hug ? -2 : 0;
        fill.weight = hug ? 0f : 1f;
        scroll.setLayoutParams(fill);
        scroll.setVisibility(content.getChildCount() == 0 ? View.GONE : View.VISIBLE);

        // A sheet keeps to a comfortable width on a wide screen
        int in = sheet && root.getWidth() > skin.dp(560) ? (root.getWidth() - skin.dp(460)) / 2 : side;
        int low = Math.max(bars.bottom, keyboard) + skin.dp(14);
        boolean pressing = actions.getChildCount() > 0;
        content.setPadding(in, sheet || wide && panel == Panel.SEATS ? skin.dp(10) : 0, in,
                pressing ? skin.dp(12) : low);
        actions.setPadding(in, 0, in, low);
        // Scrolled content ends below the clock
        under.setPadding(0, sheet || wide ? bars.top : 0, wide && !sheet ? bars.right : 0, 0);
        if (keyboard > bars.bottom) scroll.post(this::showFocusedField);
        makeRoom();
    }

    private void showFocusedField() {
        View field = scroll.findFocus();
        if (!(field instanceof EditText)) return;
        android.graphics.Rect all = new android.graphics.Rect(0, 0, field.getWidth(), field.getHeight());
        scroll.offsetDescendantRectToMyCoords(field, all);
        scroll.smoothScrollTo(0, Math.max(0, all.bottom + skin.dp(44) - scroll.getHeight()));
    }

    /** The sharp picture gets what the controls leave free; a little of it shows through their glass. */
    private void makeRoom() {
        if (under == null || root.getHeight() == 0) return;
        boolean wide = isWide();
        boolean seated = panel == Panel.SEATS && isSeated();
        int right = wide && !isSheet() && !seated ? under.getWidth() - skin.dp(4) : 0;
        int bottom = wide || isSheet() ? 0 : seated ? Math.max(0, under.getHeight() - skin.dp(24))
                : panel == Panel.SEATS ? Math.round(root.getHeight() * 0.62f) - skin.dp(6)
                : Math.max(0, under.getHeight() - skin.dp(70));
        ground.setRoom(right, bottom, isSheet());
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightStatusBars(isSheet() && skin.day);
        WindowCompat.getInsetsController(getWindow(), root).setAppearanceLightNavigationBars(skin.day && !(wide && seated));
    }

    private void dataArrived() {
        if (isDestroyed()) return;
        MatchEvent match = model.getActiveMatch();
        if (match != null) {
            model.setNightFloodlights(DisplayText.startsUnderLights(match));
            ground.setRedBall(DisplayText.isRedBall(match.getFormat()));
        }
        stand = null;
        notice = null;
        panel = Panel.STANDS;
        shelfAt = 0;
        ground.getCamera().flyToOverview();
        ground.setData(model.getStands(), model.getSeats());
        ground.setChosen(null);
        buildFrame();
    }

    private void setLights(boolean on) {
        if (model.isNightFloodlights() == on) return;
        model.setNightFloodlights(on);
        buildFrame();
    }

    private void rebuild() {
        buildHeader();
        content.removeAllViews();
        actions.removeAllViews();
        switch (panel) {
            case STANDS: buildStands(); break;
            case SEATS: buildSeats(); break;
            case BOOKING: buildBooking(); break;
            case TICKET: buildTicket(); break;
            case SERVER: buildServer(null); break;
            default: content.addView(Glass.under(padded(skin.strong("Loading the seats")), ground, skin, 27)); break;
        }
        actions.setVisibility(actions.getChildCount() == 0 ? View.GONE : View.VISIBLE);
        fitInsets();
    }

    private View padded(View v) {
        v.setPadding(skin.dp(20), skin.dp(16), skin.dp(20), skin.dp(16));
        return v;
    }

    private void open(Panel next) {
        panel = next;
        rebuild();
        scroll.scrollTo(0, 0);
        // What is new comes up from below, one after the other
        List<View> parts = new ArrayList<>();
        for (int i = 0; i < content.getChildCount(); i++) parts.add(content.getChildAt(i));
        for (int i = 0; i < actions.getChildCount(); i++) parts.add(actions.getChildAt(i));
        int i = 0;
        for (View v : parts) {
            v.setTranslationY(skin.dp(56));
            v.setAlpha(0f);
            v.animate().translationY(0).alpha(1f).setStartDelay(60L * i++).setDuration(460)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator(2.4f));
        }
    }

    // ------------------------------------------------------------------ along the top

    private void buildHeader() {
        header.removeAllViews();
        header.setVisibility(isSheet() ? View.GONE : View.VISIBLE);
        MatchEvent match = model.getActiveMatch();
        if (isSheet() || match == null) return;
        boolean lights = model.isNightFloodlights();
        Icon light = Glass.under(new Icon(skin, lights ? Icon.Shape.SUN : Icon.Shape.LAMPS, skin.ink, false,
                lights ? "Show by day" : "Show under floodlights", () -> setLights(!lights)), ground, skin, 24);
        LinearLayout first = row(8);
        first.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams round = new LinearLayout.LayoutParams(skin.dp(48), skin.dp(48));

        if (panel == Panel.SEATS) {
            Icon back = new Icon(skin, Icon.Shape.BACK, Skin.NIGHT_INK, false,
                    isSeated() ? "Stand up" : "All stands", this::goBack);
            back.setBackground(Skin.rounded(0xF2FFFFFF, skin.dp(24)));
            back.setForeground(skin.touch(24, Skin.NIGHT_INK));
            first.addView(back, round);
            first.addView(new android.widget.Space(this), new LinearLayout.LayoutParams(0, 1, 1f));
            boolean flying = ground.isSixFlying();
            TextView six = skin.label(flying ? "Stop the six" : "Watch a six", 15, skin.bold, flying ? Skin.ON_CTA : skin.ink);
            six.setGravity(Gravity.CENTER);
            six.setPadding(skin.dp(18), 0, skin.dp(18), skin.dp(1));
            six.setOnClickListener(v -> toggleSix());
            Skin.asButton(six);
            Skin.press(six);
            if (flying) {
                android.graphics.drawable.GradientDrawable on = new android.graphics.drawable.GradientDrawable(
                        android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Skin.CORAL, Skin.AMBER});
                on.setCornerRadius(skin.dp(24));
                six.setBackground(on);
            } else {
                Glass.under(six, ground, skin, 24);
            }
            first.addView(six, new LinearLayout.LayoutParams(-2, skin.dp(48)));
            first.addView(light, round);
            header.addView(first);
            // In front of a block the title lies below, so that it hides no seats
            if (!isSeated()) return;
            LinearLayout words = column(1);
            words.addView(onPicture(DisplayText.standName(stand.getDisplayName()), 30, skin.board));
            words.addView(onPicture(underTitle(), 14, skin.text));
            header.addView(words);
            return;
        }
        Segments dates = Glass.under(new Segments(skin, "dates"), ground, skin, 28);
        List<MatchEvent> matches = new ArrayList<>(model.getMatches());
        matches.sort(Comparator.comparing(MatchEvent::getMatchDateIso));
        for (MatchEvent m : matches) {
            dates.add(date(m), m.getId() == match.getId(), false, () -> controller.selectMatch(m, this::dataArrived));
        }
        HorizontalScrollView strip = sideways(dates);
        strip.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> {
            View on = dates.getChosen();
            if (on != null && or == 0) strip.scrollTo(Math.max(0, on.getLeft() - skin.dp(60)), 0);
        });
        round(strip, 28);
        first.addView(strip, new LinearLayout.LayoutParams(0, -2, 1f));
        first.addView(light, round);
        first.addView(Glass.under(new Icon(skin, Icon.Shape.LIVE, skin.ink, model.isOnline(),
                (model.isOnline() ? "Live seats from your server" : "Demo seats, no server found") + ". Change where seats come from",
                () -> open(Panel.SERVER)), ground, skin, 24), round);
        header.addView(first);
        LinearLayout words = column(1);
        words.addView(onPicture(DisplayText.dateAndTime(match) + (model.isOnline() ? ", live seats" : ", demo seats"), 14, skin.text));
        TextView teams = onPicture(DisplayText.teams(match), 36, skin.board);
        teams.setMaxLines(1);
        teams.setAutoSizeTextTypeUniformWithConfiguration(20, 36, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
        words.addView(teams, new LinearLayout.LayoutParams(-1, skin.dp(44)));
        header.addView(words);
    }

    private TextView onPicture(String words, double sp, android.graphics.Typeface face) {
        TextView t = skin.label(words, sp, face, 0xFFFFFFFF);
        t.setShadowLayer(skin.dp(8), 0, skin.dp(1), 0x990A0918);
        return t;
    }

    private View date(MatchEvent m) {
        LinearLayout box = row(9);
        box.setGravity(Gravity.CENTER_VERTICAL);
        box.setPadding(skin.dp(12), 0, skin.dp(16), 0);
        box.setMinimumHeight(skin.dp(48));
        LinearLayout when = column(0);
        when.setGravity(Gravity.CENTER_HORIZONTAL);
        when.addView(skin.label(DisplayText.day(m), 22, skin.board, skin.ink), new LinearLayout.LayoutParams(-2, -2));
        when.addView(skin.label(DisplayText.month(m), 12, skin.text, skin.quiet), new LinearLayout.LayoutParams(-2, -2));
        box.addView(when);
        box.addView(skin.label(DisplayText.teams(m).replace(" v ", "\nv "), 13, skin.text, skin.ink));
        box.setContentDescription(DisplayText.teams(m) + ", " + DisplayText.dateAndTime(m));
        return box;
    }

    /** From a chair it says from which one, since one picture serves the whole block. */
    private String underTitle() {
        if (isSeated()) {
            StadiumShot shot = StadiumShots.fromBlock(block);
            String seat = shot.getSeatLabel();
            int cut = seat.startsWith("T") ? 2 : 1;
            return "Computer-made view from row " + seat.substring(0, cut) + ", seat " + seat.substring(cut)
                    + ", block " + shot.getBlockLabel();
        }
        for (StandSection s : model.getStands()) {
            if (s.getCode().equals(stand.getCode())) {
                return s.getCompassSide() + " side, " + s.getAvailableSeats() + " of " + s.getTotalSeats() + " seats left";
            }
        }
        return "";
    }

    private void toggleSix() {
        boolean flying = ground.isSixFlying();
        ground.setSixFlying(!flying);
        // In front of a block the ball would come from behind the camera; from a seat it can be watched
        if (!flying && !isSeated()) {
            Seat seat = model.getSelectedSeat();
            if (seat == null) {
                List<Seat> here = new ArrayList<>();
                for (Seat s : model.seatsInStand(stand.getCode())) if (s.getBlockLabel().equals(block)) here.add(s);
                seat = MobileBookingController.middleOf(here);
            }
            sit(seat);
            return;
        }
        rebuild();
    }

    private void sit(Seat seat) {
        ground.getCamera().flyToSeat(seat);
        ground.wake();
        open(Panel.SEATS);
    }

    private void standUp() {
        ground.setSixFlying(false);
        ground.getCamera().backToBlockSelect();
        ground.wake();
        open(Panel.SEATS);
    }

    private boolean goBack() {
        switch (panel) {
            case BOOKING:
                open(Panel.SEATS);
                return true;
            case SEATS:
                if (isSeated()) standUp();
                else leaveStand();
                return true;
            case TICKET:
                leaveStand();
                return true;
            case SERVER:
                open(Panel.STANDS);
                return true;
            default:
                return false;
        }
    }

    private boolean isSeated() {
        CameraMode mode = ground.getCamera().getMode();
        return mode == CameraMode.SEAT_FIRST_PERSON || mode == CameraMode.FLY_TO_SEAT;
    }

    private void leaveStand() {
        model.setSelectedSeat(null);
        notice = null;
        stand = null;
        ground.setSixFlying(false);
        ground.setChosen(null);
        ground.getCamera().flyToOverview();
        ground.wake();
        open(Panel.STANDS);
    }

    // ------------------------------------------------------------------ choosing a stand

    private void buildStands() {
        int[] steps = DisplayText.priceSteps(model.getStands());
        TextView words = skin.label("", 15, skin.bold, skin.ink);
        LinearLayout ask = row(12);
        ask.setGravity(Gravity.CENTER_VERTICAL);
        ask.setPadding(skin.dp(20), skin.dp(7), skin.dp(10), skin.dp(7));
        LinearLayout question = column(1);
        question.addView(skin.label("Where will you sit?", 17, skin.bold, skin.ink));
        question.addView(words);
        ask.addView(question);
        content.addView(Glass.under(ask, ground, skin, 32));

        LinearLayout shelf = row(10);
        shelf.setPadding(skin.dp(16), 0, skin.dp(16), 0);
        List<StandSection> stands = new ArrayList<>(model.getStands());
        Map<String, Integer> views = new java.util.HashMap<>();
        for (StandSection s : stands) views.put(s.getCode(), viewOf(model.seatsInStand(s.getCode())));
        stands.sort(Comparator.comparingInt((StandSection s) -> -views.get(s.getCode())));
        List<View> cards = new ArrayList<>();
        for (StandSection s : stands) {
            View card = standCard(s, views.get(s.getCode()));
            cards.add(card);
            shelf.addView(card);
        }
        HorizontalScrollView strip = sideways(shelf);
        strip.setOnScrollChangeListener((v, x, y, ox, oy) -> shelfAt = x);
        int at = shelfAt;
        strip.post(() -> strip.scrollTo(at, 0));
        // The shelf runs off both edges of the screen
        LinearLayout.LayoutParams edges = new LinearLayout.LayoutParams(-1, -2);
        edges.setMargins(-skin.dp(16), 0, -skin.dp(16), 0);
        content.addView(strip, edges);

        TextView best = skin.cta("", () -> {
            SeatIntelligenceEngine.SeatReport found = controller.pickBestValueSeat(budget);
            if (found == null) {
                words.setText("No free seat at that price");
                return;
            }
            for (StandSection s : model.getStands()) {
                if (s.getCode().equals(found.getSeat().getStandCode())) stand = s;
            }
            chooseSeat(found.getSeat());
        });
        actions.addView(best);

        Runnable priced = () -> {
            words.setText("Up to\u2002" + DisplayText.taka(budget == 0 ? steps[steps.length - 1] : budget));
            best.setText(budget == 0 ? "Find my best seat" : "Best seat for\u2002" + DisplayText.taka(budget));
            for (int i = 0; i < cards.size(); i++) {
                cards.get(i).animate().alpha(budget > 0 && stands.get(i).getPriceBdt() > budget ? 0.3f : 1f).setDuration(200);
            }
            ground.setBudget(budget);
        };
        if (steps.length > 0) priced.run();
        if (steps.length < 2) return;
        SeekBar limit = slider(steps.length - 1);
        int now = steps.length - 1;
        for (int i = 0; i < steps.length; i++) if (steps[i] == budget) now = i;
        limit.setProgress(now);
        limit.setContentDescription("Most you want to pay");
        limit.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int value, boolean byHand) {
                budget = value == steps.length - 1 ? 0 : steps[value];
                priced.run();
                // The first stand within the limit comes into sight
                for (int i = 0; i < cards.size(); i++) {
                    if (budget > 0 && stands.get(i).getPriceBdt() > budget) continue;
                    strip.smoothScrollTo(cards.get(i).getLeft() - skin.dp(16), 0);
                    break;
                }
                if (byHand) bar.performHapticFeedback(android.view.HapticFeedbackConstants.CLOCK_TICK);
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) { }

            @Override
            public void onStopTrackingTouch(SeekBar bar) { }
        });
        ask.addView(limit, new LinearLayout.LayoutParams(0, skin.dp(48), 1f));
    }

    private int viewOf(List<Seat> seats) {
        return (int) Math.round(seats.stream().mapToInt(s -> controller.analyzeSeat(s).getSightlineScore()).average().orElse(0));
    }

    private SeekBar slider(int most) {
        SeekBar bar = new SeekBar(this);
        bar.setMax(most);
        android.graphics.drawable.GradientDrawable lit = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, new int[]{Skin.CORAL, Skin.AMBER});
        lit.setCornerRadius(skin.dp(4));
        android.graphics.drawable.LayerDrawable track = new android.graphics.drawable.LayerDrawable(
                new android.graphics.drawable.Drawable[]{Skin.rounded(skin.rail, skin.dp(4)),
                        new android.graphics.drawable.ClipDrawable(lit, Gravity.START, android.graphics.drawable.ClipDrawable.HORIZONTAL)});
        track.setId(0, android.R.id.background);
        track.setId(1, android.R.id.progress);
        for (int i = 0; i < 2; i++) {
            track.setLayerHeight(i, skin.dp(8));
            track.setLayerGravity(i, Gravity.CENTER_VERTICAL | Gravity.FILL_HORIZONTAL);
        }
        bar.setProgressDrawable(track);
        android.graphics.drawable.GradientDrawable thumb = Skin.rounded(0xFFFFFFFF, skin.dp(14));
        thumb.setSize(skin.dp(26), skin.dp(26));
        thumb.setStroke(skin.dp(6), Skin.CORAL);
        bar.setThumb(thumb);
        bar.setSplitTrack(false);
        bar.setBackground(null);
        bar.setPadding(skin.dp(16), 0, skin.dp(16), 0);
        return bar;
    }

    /** A stand as what you would see from it. */
    private View standCard(StandSection s, int score) {
        List<Seat> seats = model.seatsInStand(s.getCode());
        FrameLayout face = new FrameLayout(this);
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        if (!seats.isEmpty()) {
            thumbnails.into(view, StadiumShots.fromBlock(MobileBookingController.middleOf(seats).getBlockLabel()),
                    model.isNightFloodlights(), 2);
        }
        face.addView(view, new FrameLayout.LayoutParams(-1, -1));
        View dusk = new View(this);
        dusk.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x1F0C0A1C, 0x260C0A1C, 0xE60C0A1C}));
        face.addView(dusk, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout words = column(3);
        words.setPadding(skin.dp(13), 0, skin.dp(13), skin.dp(12));
        words.addView(skin.label(DisplayText.standName(s.getDisplayName()), 15, skin.bold, 0xFFFFFFFF));
        LinearLayout foot = row(0);
        foot.setGravity(Gravity.CENTER_VERTICAL);
        foot.addView(skin.label(DisplayText.taka(s.getPriceBdt()), 25, skin.board, 0xFFFFFFFF), new LinearLayout.LayoutParams(0, -2, 1f));
        foot.addView(skin.label(s.getAvailableSeats() == 0 ? "Sold out" : s.getAvailableSeats() + " left", 13, skin.text, 0xFFE4E2EF));
        words.addView(foot);
        face.addView(words, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
        FrameLayout.LayoutParams corner = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.END);
        corner.setMargins(0, skin.dp(9), skin.dp(9), 0);
        face.addView(new ScoreRing(skin, 44, score, true), corner);
        round(face, 22);
        face.setContentDescription(DisplayText.standName(s.getDisplayName()) + ", " + DisplayText.taka(s.getPriceBdt()) + ", "
                + (s.getAvailableSeats() == 0 ? "sold out" : s.getAvailableSeats() + " seats left") + ", view " + score + " out of 100");
        face.setOnClickListener(v -> openStand(s));
        face.setForeground(skin.touch(22, 0xFFFFFFFF));
        Skin.asButton(face);
        Skin.press(face);
        double letters = Math.max(1.0, getResources().getConfiguration().fontScale);
        face.setLayoutParams(new LinearLayout.LayoutParams(skin.dp(160 * letters), skin.dp(176 * letters)));
        return face;
    }

    // ------------------------------------------------------------------ choosing a seat

    private void openStand(StandSection s) {
        List<Seat> seats = model.seatsInStand(s.getCode());
        if (seats.isEmpty()) return;
        stand = s;
        model.setSelectedSeat(null);
        Seat middle = MobileBookingController.middleOf(seats);
        block = middle.getBlockLabel();
        ground.setChosen(null);
        ground.getCamera().flyToBlock(middle);
        ground.wake();
        open(Panel.SEATS);
    }

    private void chooseSeat(Seat seat) {
        notice = null;
        model.setSelectedSeat(seat);
        boolean fresh = panel != Panel.SEATS;
        boolean otherBlock = !seat.getBlockLabel().equals(block);
        block = seat.getBlockLabel();
        ground.setChosen(seat);
        // From a chair the person moves to the new one; in the block the picture stays
        if (isSeated() && otherBlock) ground.getCamera().flyToSeat(seat);
        else if (!isSeated()) ground.getCamera().flyToBlock(seat);
        ground.wake();
        if (fresh) open(Panel.SEATS);
        else rebuild();
    }

    private void buildSeats() {
        Seat chosen = model.getSelectedSeat();
        boolean seated = isSeated();
        actions.addView(dock(chosen, seated));
        if (seated) return;

        LinearLayout title = column(1);
        title.addView(skin.label(DisplayText.standName(stand.getDisplayName()), 30, skin.board, skin.ink));
        title.addView(skin.small(underTitle()));
        content.addView(title);
        List<Seat> inStand = model.seatsInStand(stand.getCode());
        if (notice != null) {
            TextView taken = skin.label(notice, 15, skin.text, skin.ink);
            taken.setBackground(skin.tile(22));
            taken.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            content.addView(padded(taken));
        }
        Map<String, List<Seat>> blocks = new LinkedHashMap<>();
        for (Seat s : inStand) blocks.computeIfAbsent(s.getBlockLabel(), k -> new ArrayList<>()).add(s);
        Segments tabs = new Segments(skin, "blocks-" + stand.getCode());
        tabs.setBackground(Skin.rounded(skin.well, skin.dp(25)));
        blocks.forEach((label, seats) -> {
            TextView tab = skin.label(label, 15, skin.bold, skin.ink);
            tab.setGravity(Gravity.CENTER);
            tab.setMinHeight(skin.dp(42));
            tab.setContentDescription("Block " + label);
            tabs.add(tab, label.equals(block), true, () -> {
                block = label;
                model.setSelectedSeat(null);
                ground.setChosen(null);
                ground.getCamera().flyToBlock(MobileBookingController.middleOf(seats));
                ground.wake();
                rebuild();
            });
        });
        LinearLayout map = column(12);
        map.setBackground(skin.tile(24));
        map.setPadding(skin.dp(14), skin.dp(14), skin.dp(14), skin.dp(13));
        map.addView(tabs);
        map.addView(new SeatPlanView(this, skin, blocks.getOrDefault(block, inStand), chosen, this::chooseSeat,
                s -> controller.analyzeSeat(s).getSightlineScore()));
        LinearLayout front = column(4);
        View line = new View(this);
        line.setBackgroundColor(skin.edge);
        front.addView(line, new LinearLayout.LayoutParams(-1, Math.max(2, skin.dp(1.5))));
        TextView pitch = skin.label("Pitch side", 13, skin.text, skin.quiet);
        pitch.setGravity(Gravity.CENTER);
        front.addView(pitch);
        map.addView(front);
        LinearLayout legend = row(10);
        legend.setGravity(Gravity.CENTER_VERTICAL);
        legend.addView(skin.label("Fair view", 13, skin.text, skin.quiet));
        int[] stops = ViewScale.stops();
        for (int i = 0; i < stops.length; i++) stops[i] |= 0xFF000000;
        android.graphics.drawable.GradientDrawable scale = new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT, stops);
        scale.setCornerRadius(skin.dp(4));
        View colours = new View(this);
        colours.setBackground(scale);
        legend.addView(colours, new LinearLayout.LayoutParams(0, skin.dp(8), 1f));
        legend.addView(skin.label("Best view", 13, skin.text, skin.quiet));
        map.addView(legend);
        content.addView(map);
        if (chosen == null) return;

        SeatIntelligenceEngine.SeatReport report = controller.analyzeSeat(chosen);
        int score = report.getSightlineScore();
        LinearLayout pair = row(10);
        LinearLayout view = tile();
        view.addView(new ScoreRing(skin, 96, score, false), new LinearLayout.LayoutParams(-2, -2));
        view.addView(facts(ViewScale.inWords(score) + " view", DisplayText.angle(report)));
        LinearLayout lie = tile();
        lie.addView(new GroundPlan(skin, chosen, score), new LinearLayout.LayoutParams(-1, skin.dp(96)));
        lie.addView(facts(Math.round(report.getDistanceMeters()) + " m away", DisplayText.cover(report)));
        pair.addView(view, new LinearLayout.LayoutParams(0, -1, 1f));
        pair.addView(lie, new LinearLayout.LayoutParams(0, -1, 1f));
        content.addView(pair);
        content.addView(viewCard(chosen));
    }

    private LinearLayout tile() {
        LinearLayout box = column(10);
        box.setBackground(skin.tile(24));
        box.setPadding(skin.dp(15), skin.dp(15), skin.dp(15), skin.dp(15));
        return box;
    }

    private View facts(String strong, String quiet) {
        LinearLayout box = column(1);
        box.addView(skin.strong(strong));
        box.addView(skin.small(quiet));
        return box;
    }

    /** The seat, its price, and the two things to do with it. */
    private View dock(Seat chosen, boolean seated) {
        LinearLayout box = column(12);
        box.setPadding(skin.dp(18), skin.dp(13), skin.dp(13), skin.dp(13));
        if (seated) Glass.under(box, ground, skin, 30);
        else box.setBackground(skin.tile(30));
        // On its side the phone has little height, so everything goes on one line
        boolean flat = isWide() && !seated;
        if (chosen == null) {
            TextView what = skin.label(seated ? "The view from the middle of this block" : "Touch a seat here or in the stand", 15, skin.text, skin.ink);
            if (!flat) box.addView(what);
            box.addView(seated ? skin.ghost("Stand up", this::standUp) : skin.cta("Pick the best seat here", () -> {
                SeatIntelligenceEngine.SeatReport best = controller.bestInStand(stand.getCode());
                if (best == null) {
                    what.setText("Every seat here is taken");
                    if (what.getParent() == null) box.addView(what);
                }
                else chooseSeat(best.getSeat());
            }));
            return box;
        }
        LinearLayout first = row(20);
        first.setGravity(Gravity.CENTER_VERTICAL);
        first.addView(number(chosen.getRowLabel(), "Row"));
        first.addView(number(String.valueOf(chosen.getSeatNumber()), "Seat"));
        LinearLayout price = column(0);
        price.addView(skin.label(DisplayText.taka(chosen.getPriceBdt()), 29, skin.board, skin.ink));
        int score = controller.analyzeSeat(chosen).getSightlineScore();
        LinearLayout grade = row(6);
        grade.setGravity(Gravity.CENTER_VERTICAL);
        View dot = new View(this);
        dot.setBackground(Skin.rounded(0xFF000000 | ViewScale.colour(score), skin.dp(6)));
        grade.addView(dot, new LinearLayout.LayoutParams(skin.dp(11), skin.dp(11)));
        grade.addView(skin.small(ViewScale.inWords(score) + " view"));
        price.addView(grade);
        first.addView(price, new LinearLayout.LayoutParams(0, -2, 1f));
        boolean free = chosen.getStatus() == SeatStatus.AVAILABLE;
        TextView reserve = skin.cta(free ? flat ? "Reserve" : "Reserve this seat" : "This seat is taken", () -> open(Panel.BOOKING));
        reserve.setEnabled(free);
        if (flat) {
            first.addView(reserve, new LinearLayout.LayoutParams(-2, -2));
            box.addView(first);
            return box;
        }
        first.addView(skin.ghost(seated ? "Stand up" : "Sit here", () -> {
            if (seated) standUp();
            else sit(chosen);
        }), new LinearLayout.LayoutParams(-2, -2));
        box.addView(first);
        box.addView(reserve);
        return box;
    }

    private View number(String value, String caption) {
        LinearLayout box = column(0);
        box.addView(skin.label(value, 29, skin.board, skin.ink));
        box.addView(skin.small(caption));
        return box;
    }

    private View viewCard(Seat seat) {
        FrameLayout box = new FrameLayout(this);
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        thumbnails.into(view, StadiumShots.fromBlock(seat.getBlockLabel()), model.isNightFloodlights(), 2);
        box.addView(view, new FrameLayout.LayoutParams(-1, skin.dp(160)));
        TextView words = skin.label("Sit here and look", 15, skin.bold, Skin.NIGHT_INK);
        words.setBackground(Skin.rounded(0xF0FFFFFF, skin.dp(18)));
        words.setPadding(skin.dp(14), skin.dp(8), skin.dp(14), skin.dp(9));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.START);
        at.setMargins(skin.dp(12), 0, 0, skin.dp(12));
        box.addView(words, at);
        round(box, 24);
        box.setOnClickListener(v -> sit(seat));
        box.setForeground(skin.touch(24, 0xFFFFFFFF));
        Skin.asButton(box);
        Skin.press(box);
        return box;
    }

    // ------------------------------------------------------------------ booking

    private void buildBooking() {
        Seat seat = model.getSelectedSeat();
        content.addView(back("Back to the seat", () -> open(Panel.SEATS)));
        TicketView paper = new TicketView(skin, thumbnails, model.getActiveMatch(), seat, 124);
        paper.setHolder(name);
        content.addView(paper);

        EditText nameField = input(name, InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PERSON_NAME
                | InputType.TYPE_TEXT_FLAG_CAP_WORDS, View.AUTOFILL_HINT_NAME);
        EditText phoneField = input(phone, InputType.TYPE_CLASS_PHONE, View.AUTOFILL_HINT_PHONE);
        nameField.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        phoneField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        TextView nameError = error("Enter the name for the ticket.");
        TextView phoneError = error("Enter an 11-digit mobile number that starts with 01.");
        TextView failed = error("");
        onTyped(nameField, words -> {
            paper.setHolder(words);
            nameError.setVisibility(View.GONE);
        });
        onTyped(phoneField, words -> phoneError.setVisibility(View.GONE));
        content.addView(field("Full name", nameField, nameError));
        content.addView(field("Mobile number", phoneField, phoneError));
        content.addView(failed);

        String words = "Reserve for\u2002" + DisplayText.taka(seat.getPriceBdt());
        TextView[] confirm = new TextView[1];
        confirm[0] = skin.cta(words, () -> {
            // The keyboard's tick can arrive twice; one booking is enough
            if (!confirm[0].isEnabled()) return;
            name = nameField.getText().toString().trim();
            phone = phoneField.getText().toString().trim();
            boolean nameOk = !name.isEmpty();
            boolean phoneOk = DisplayText.isBangladeshMobile(phone);
            nameError.setVisibility(nameOk ? View.GONE : View.VISIBLE);
            phoneError.setVisibility(phoneOk ? View.GONE : View.VISIBLE);
            failed.setVisibility(View.GONE);
            if (!nameOk) nameField.requestFocus();
            else if (!phoneOk) phoneField.requestFocus();
            if (!nameOk || !phoneOk) return;
            confirm[0].setEnabled(false);
            confirm[0].setText("Reserving");
            book(seat, message -> {
                confirm[0].setEnabled(true);
                confirm[0].setText(words);
                failed.setText(message);
                failed.setVisibility(View.VISIBLE);
            });
        });
        phoneField.setOnEditorActionListener((v, id, e) -> {
            if (id != EditorInfo.IME_ACTION_DONE) return false;
            confirm[0].performClick();
            return true;
        });
        content.addView(skin.small("This is a demonstration. No payment is taken."));
        actions.addView(confirm[0]);
    }

    private void book(Seat seat, java.util.function.Consumer<String> onFailed) {
        controller.bookSelectedSeat(name, phone, new MobileBookingController.Callback<>() {
            @Override
            public void onSuccess(Booking booking) {
                if (isDestroyed()) return;
                ticket = booking;
                ticketSeat = seat;
                fresh = true;
                ground.setData(model.getStands(), model.getSeats());
                hideKeyboard();
                open(Panel.TICKET);
            }

            @Override
            public void onError(Throwable problem) {
                if (isDestroyed()) return;
                if (!(problem instanceof SeatAlreadyBookedException)) {
                    onFailed.accept("The seat was not reserved. " + problem.getMessage() + ". Try again.");
                    return;
                }
                controller.refreshSeats(() -> {
                    if (isDestroyed()) return;
                    notice = "Somebody reserved row " + seat.getRowLabel() + ", seat " + seat.getSeatNumber()
                            + " a moment ago. Your name and number are kept: choose another seat.";
                    ground.setData(model.getStands(), model.getSeats());
                    ground.setChosen(null);
                    hideKeyboard();
                    open(Panel.SEATS);
                }, onFailed);
            }
        });
    }

    private void buildTicket() {
        LinearLayout head = column(0);
        head.setPadding(0, skin.dp(18), 0, skin.dp(6));
        head.addView(skin.title("Your seat\nis reserved"));
        content.addView(head);
        TicketView paper = new TicketView(skin, thumbnails, model.getActiveMatch(), ticketSeat, 150);
        paper.setHolder(ticket.getCustomerName());
        paper.setReference(ticket.getBookingRef());
        content.addView(paper);
        if (fresh) paper.post(paper::celebrate);
        fresh = false;
        content.addView(skin.small("This is a demonstration ticket. No payment was taken and it is not valid for entry."));
        TextView[] copy = new TextView[1];
        copy[0] = skin.ghost("Copy the reference", () -> {
            getSystemService(ClipboardManager.class).setPrimaryClip(
                    ClipData.newPlainText("Booking reference", ticket.getBookingRef()));
            copy[0].setText("Copied");
        });
        actions.addView(copy[0]);
        actions.addView(skin.cta("Choose another seat", this::leaveStand));
    }

    // ------------------------------------------------------------------ where the seats come from

    private void buildServer(String problem) {
        LinearLayout head = column(2);
        head.addView(back("Back to the ground", () -> open(Panel.STANDS)));
        head.addView(skin.title("Where do seats\ncome from?"));
        content.addView(head);
        content.addView(skin.label(model.isOnline() ? "Showing live seats from " + model.getServerUrl() + "."
                : "Showing sample seats kept on this phone. Bookings are forgotten when you close the app.", 16, skin.text, skin.ink));
        EditText address = input(model.getServerUrl(), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI, null);
        content.addView(field("Server address", address, null));
        content.addView(skin.small("On the Android emulator, 10.0.2.2 is this computer."));
        if (problem != null) {
            TextView failed = error(problem);
            failed.setVisibility(View.VISIBLE);
            content.addView(failed);
        }
        TextView[] connect = new TextView[1];
        connect[0] = skin.cta("Connect", () -> {
            connect[0].setEnabled(false);
            connect[0].setText("Connecting");
            String wanted = address.getText().toString().trim();
            controller.connect(wanted, () -> {
                if (isDestroyed()) return;
                hideKeyboard();
                dataArrived();
                if (model.isOnline()) return;
                panel = Panel.SERVER;
                buildHeader();
                content.removeAllViews();
                actions.removeAllViews();
                buildServer("No answer from " + wanted + ". Check the address and that the server is running. "
                        + "Sample seats are shown meanwhile.");
                actions.setVisibility(View.VISIBLE);
                fitInsets();
            });
        });
        actions.addView(connect[0]);
    }

    // ------------------------------------------------------------------ small parts

    private LinearLayout column(double gap) { return list(LinearLayout.VERTICAL, gap); }

    private LinearLayout row(double gap) { return list(LinearLayout.HORIZONTAL, gap); }

    private LinearLayout list(int way, double gap) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(way);
        if (gap > 0) {
            android.graphics.drawable.GradientDrawable space = new android.graphics.drawable.GradientDrawable();
            space.setSize(skin.dp(gap), skin.dp(gap));
            l.setDividerDrawable(space);
            l.setShowDividers(LinearLayout.SHOW_DIVIDER_MIDDLE);
        }
        return l;
    }

    private HorizontalScrollView sideways(View line) {
        HorizontalScrollView s = new HorizontalScrollView(this);
        s.setHorizontalScrollBarEnabled(false);
        s.setClipToPadding(false);
        s.addView(line);
        return s;
    }

    private TextView back(String words, Runnable action) {
        TextView t = skin.label("‹  " + words, 15, skin.text, skin.ink);
        t.setContentDescription(words);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setMinHeight(skin.dp(44));
        t.setOnClickListener(v -> action.run());
        return t;
    }

    private EditText input(String value, int type, String autofill) {
        EditText e = new EditText(this);
        e.setInputType(type);
        e.setText(value);
        e.setTextSize(17);
        e.setTypeface(skin.text);
        e.setTextColor(skin.ink);
        e.setMinHeight(skin.dp(54));
        e.setSingleLine();
        e.setPadding(skin.dp(15), skin.dp(12), skin.dp(15), skin.dp(13));
        if (autofill != null) e.setAutofillHints(autofill);
        android.graphics.drawable.GradientDrawable frame = Skin.rounded(skin.raised, skin.dp(15));
        frame.setStroke(skin.dp(1), skin.edge);
        e.setBackground(frame);
        e.setOnFocusChangeListener((v, has) -> {
            if (has) v.postDelayed(this::showFocusedField, 60L);
            frame.setStroke(skin.dp(has ? 2.5 : 1), has ? Skin.CORAL : skin.edge);
        });
        return e;
    }

    private static void onTyped(EditText input, java.util.function.Consumer<String> then) {
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { then.accept(s.toString()); }

            @Override
            public void afterTextChanged(android.text.Editable s) { }
        });
    }

    private View field(String caption, EditText input, TextView error) {
        LinearLayout box = column(6);
        TextView label = skin.strong(caption);
        input.setId(View.generateViewId());
        label.setLabelFor(input.getId());
        box.addView(label);
        box.addView(input, new LinearLayout.LayoutParams(-1, -2));
        if (error != null) box.addView(error);
        return box;
    }

    private TextView error(String words) {
        TextView t = skin.label(words, 14, skin.text, skin.wrong);
        t.setVisibility(View.GONE);
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        return t;
    }

    private void round(View view, double radius) {
        view.setClipToOutline(true);
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), skin.dp(radius));
            }
        });
    }

    private void hideKeyboard() {
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN);
        WindowCompat.getInsetsController(getWindow(), root).hide(WindowInsetsCompat.Type.ime());
    }
}
