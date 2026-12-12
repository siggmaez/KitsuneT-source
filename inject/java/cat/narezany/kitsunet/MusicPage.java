package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

final class MusicPage extends FrameLayout {
    private static final int HOME = 0, SEARCH = 1, LIKED = 2;
    private final Activity activity;
    private final boolean dark;
    private final int ground, ink, soft, primary, onPrimary, surface, tile, tonal, onTonal;
    private final ScrollView scroll;
    private final LinearLayout column, body, top;
    private final TextView heading;
    private final ImageView back;
    private final LinearLayout searchPill, sources;
    private final HorizontalScrollView chips;
    private final EditText field;
    private final LinearLayout mini;
    private final ImageView miniArt;
    private final TuneParts.Button miniPlay;
    private final TextView miniTitle, miniLine;
    private final View miniProgress;
    private int screen = HOME;
    private String source = Tune.TIKTOK;
    private List<Tune> results;
    private String trouble;
    private boolean searching;
    private int searchToken;
    private int room, topInset;
    private String drawnKey;

    MusicPage(Activity activity) {
        super(activity);
        this.activity = activity;
        Skin skin = Skin.remembered(activity);
        dark = skin.dark();
        ground = Design.m3Surface(dark);
        ink = Design.m3OnSurface(dark);
        soft = Design.m3OnSurfaceVariant(dark);
        primary = Design.m3Primary(skin);
        onPrimary = Design.m3OnPrimary(skin);
        surface = Design.m3SurfaceContainer(dark);
        tile = Design.m3SurfaceHigh(dark);
        tonal = Design.m3TonalContainer(skin);
        onTonal = Design.m3OnTonalContainer(skin);
        setBackgroundColor(ground);
        setClickable(true);
        setFocusableInTouchMode(true);
        setElevation(TuneParts.dp(activity, 2));

        scroll = new ScrollView(activity);
        scroll.setClipToPadding(false);
        scroll.setVerticalScrollBarEnabled(false);
        column = new LinearLayout(activity);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, 0, 0, dp(24));
        scroll.addView(column, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addView(scroll, TuneViews.fill());

        top = new LinearLayout(activity);
        top.setGravity(Gravity.CENTER_VERTICAL);
        back = new ImageView(activity);
        back.setImageDrawable(SettingsGlyph.make("arrow_back", ink));
        back.setPadding(dp(12), dp(12), dp(12), dp(12));
        back.setBackground(round(0, TuneParts.alpha(ink, 0.12f)));
        back.setOnClickListener(v -> back());
        back.setVisibility(GONE);
        top.addView(back, lp(48, 48, 8, 0, 0, 0));
        heading = new TextView(activity);
        heading.setText(Local.of("Музыка"));
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        heading.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        heading.setTextColor(ink);
        heading.setSingleLine(true);
        Fonts.apply(heading);
        LinearLayout.LayoutParams headingAt = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        headingAt.leftMargin = dp(20);
        top.addView(heading, headingAt);
        column.addView(top, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));

        searchPill = new LinearLayout(activity);
        searchPill.setGravity(Gravity.CENTER_VERTICAL);
        GradientDrawable pillGround = new GradientDrawable();
        pillGround.setColor(surface);
        pillGround.setCornerRadius(dp(28));
        searchPill.setBackground(pillGround);
        ImageView glass = new ImageView(activity);
        glass.setImageDrawable(SettingsGlyph.make("search", soft));
        searchPill.addView(glass, lp(24, 24, 18, 0, 12, 0));
        field = new EditText(activity);
        field.setBackground(null);
        field.setHint(Local.of("Песни и исполнители"));
        field.setHintTextColor(soft);
        field.setTextColor(ink);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        field.setSingleLine(true);
        field.setPadding(0, 0, 0, 0);
        field.setInputType(InputType.TYPE_CLASS_TEXT);
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        Fonts.apply(field);
        field.setOnFocusChangeListener((v, focused) -> {
            if (focused && screen != SEARCH) show(SEARCH);
        });
        field.setOnEditorActionListener((v, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                search();
                return true;
            }
            return false;
        });
        field.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (s.length() == 0 && results != null) {
                    results = null;
                    trouble = null;
                    fill();
                }
            }
        });
        LinearLayout.LayoutParams fieldAt = new LinearLayout.LayoutParams(0, dp(56), 1f);
        fieldAt.rightMargin = dp(16);
        searchPill.addView(field, fieldAt);
        column.addView(searchPill, lp(-1, 56, 16, 4, 16, 12));

        sources = new LinearLayout(activity);
        sources.setPadding(dp(16), 0, dp(8), 0);
        chips = new HorizontalScrollView(activity);
        chips.setHorizontalScrollBarEnabled(false);
        chips.addView(sources);
        chips.setVisibility(GONE);
        column.addView(chips, lp(-1, -2, 0, 0, 0, 8));
        drawChips();

        body = new LinearLayout(activity);
        body.setOrientation(LinearLayout.VERTICAL);
        column.addView(body, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        mini = new LinearLayout(activity);
        mini.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable miniGround = new GradientDrawable();
        miniGround.setColor(Design.m3SurfaceHighest(dark));
        miniGround.setCornerRadius(dp(16));
        mini.setBackground(miniGround);
        mini.setElevation(dp(2));
        mini.setClipToOutline(true);
        LinearLayout miniRow = new LinearLayout(activity);
        miniRow.setGravity(Gravity.CENTER_VERTICAL);
        miniRow.setPadding(dp(8), 0, dp(4), 0);
        miniArt = TuneViews.cover(activity, 48, 12, tile);
        miniRow.addView(miniArt);
        LinearLayout miniWords = new LinearLayout(activity);
        miniWords.setOrientation(LinearLayout.VERTICAL);
        miniTitle = TuneViews.text(activity, "", ink, 16, true);
        miniLine = TuneViews.text(activity, "", soft, 14, false);
        miniWords.addView(miniTitle);
        miniWords.addView(miniLine);
        LinearLayout.LayoutParams miniWordsAt = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        miniWordsAt.leftMargin = dp(12);
        miniRow.addView(miniWords, miniWordsAt);
        miniPlay = new TuneParts.Button(activity, 28);
        miniPlay.colours(0, ink);
        miniPlay.glyph("play_arrow_fill");
        miniPlay.setOnClickListener(v -> TunePlayer.toggle());
        miniRow.addView(miniPlay, lp(48, 48, 0, 0, 0, 0));
        TuneParts.Button miniNext = new TuneParts.Button(activity, 26);
        miniNext.colours(0, ink);
        miniNext.glyph("skip_next_fill");
        miniNext.setOnClickListener(v -> TunePlayer.next());
        miniRow.addView(miniNext, lp(48, 48, 0, 0, 0, 0));
        mini.addView(miniRow, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        miniProgress = new View(activity) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.RectF bar = new android.graphics.RectF();

            @Override
            protected void onDraw(Canvas canvas) {
                long end = TunePlayer.duration();
                float f = end > 0 ? Math.min(1f, TunePlayer.position() / (float) end) : 0f;
                float h = getHeight();
                float r = h / 2f;
                float pad = dp(12);
                float left = pad, right = getWidth() - pad;
                float span = Math.max(0f, right - left);
                float activeW = span * f;
                float gap = dp(4);
                if (activeW > h) {
                    paint.setColor(primary);
                    bar.set(left, 0f, left + activeW, h);
                    canvas.drawRoundRect(bar, r, r, paint);
                }
                float trackLeft = activeW > h ? left + activeW + gap : left;
                if (trackLeft < right - h) {
                    paint.setColor(tonal);
                    bar.set(trackLeft, 0f, right, h);
                    canvas.drawRoundRect(bar, r, r, paint);
                    paint.setColor(primary);
                    canvas.drawCircle(right - r, r, r, paint);
                }
            }
        };
        LinearLayout.LayoutParams progAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(4));
        progAt.bottomMargin = dp(4);
        mini.addView(miniProgress, progAt);
        mini.setOnClickListener(v -> TuneScreen.open(activity));
        Motion.touch(mini);
        FrameLayout.LayoutParams miniAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(68), Gravity.BOTTOM);
        miniAt.setMargins(dp(12), 0, dp(12), dp(8));
        addView(mini, miniAt);
        mini.setVisibility(GONE);
    }

    private int dp(float value) {
        return TuneParts.dp(activity, value);
    }

    private LinearLayout.LayoutParams lp(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w == -1 ? ViewGroup.LayoutParams.MATCH_PARENT : w == -2 ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(w),
                h == -1 ? ViewGroup.LayoutParams.MATCH_PARENT : h == -2 ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(h));
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private android.graphics.drawable.Drawable round(int fill, int ripple) {
        GradientDrawable shape = new GradientDrawable();
        shape.setShape(GradientDrawable.OVAL);
        shape.setColor(fill == 0 ? 0xFFFFFFFF : fill);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple), fill == 0 ? null : shape, shape);
    }

    @Override
    public WindowInsets onApplyWindowInsets(WindowInsets insets) {
        topInset = insets.getSystemWindowInsetTop();
        column.setPadding(0, topInset + dp(4), 0, column.getPaddingBottom());
        return insets;
    }

    void bottomRoom(int px) {
        room = px;
        place();
    }

    private void place() {
        boolean playing = TunePlayer.current() != null;
        FrameLayout.LayoutParams miniAt = (FrameLayout.LayoutParams) mini.getLayoutParams();
        miniAt.bottomMargin = room + dp(8);
        mini.setLayoutParams(miniAt);
        column.setPadding(0, column.getPaddingTop(), 0, room + dp(playing ? 96 : 24));
    }

    void shown() {
        requestApplyInsets();
        TuneRecs.refresh(false);
        fill();
    }

    void top() {
        scroll.smoothScrollTo(0, 0);
    }

    boolean back() {
        if (screen != HOME) {
            show(HOME);
            return true;
        }
        return false;
    }

    private void show(int to) {
        if (screen != to) body.removeAllViews();
        screen = to;
        if (to != SEARCH) {
            field.setText("");
            results = null;
            trouble = null;
            searching = false;
            searchToken++;
            hideKeyboard();
        }
        boolean nested = to == LIKED;
        back.setVisibility(nested ? VISIBLE : GONE);
        ((LinearLayout.LayoutParams) heading.getLayoutParams()).leftMargin = dp(nested ? 4 : 20);
        heading.setText(to == LIKED ? Local.of("Понравившиеся") : Local.of("Музыка"));
        searchPill.setVisibility(to == LIKED ? GONE : VISIBLE);
        chips.setVisibility(to == SEARCH ? VISIBLE : GONE);
        fill();
        scroll.scrollTo(0, 0);
    }

    private void drawChips() {
        sources.removeAllViews();
        String[][] all = {{Tune.TIKTOK, "TikTok"}, {Tune.SOUNDCLOUD, "SoundCloud"}, {Tune.YOUTUBE, "YouTube Music"}};
        for (final String[] one : all) {
            boolean chosen = one[0].equals(source);
            TextView chip = new TextView(activity);
            chip.setText(one[1]);
            M3Type.labelLarge(chip);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(16), 0, dp(16), 0);
            chip.setTextColor(chosen ? onTonal : soft);
            Fonts.apply(chip);
            GradientDrawable shape = new GradientDrawable();
            shape.setCornerRadius(dp(8));
            if (chosen) shape.setColor(tonal);
            else shape.setStroke(Math.max(1, dp(1)), Design.m3Outline(dark));
            chip.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(TuneParts.alpha(ink, 0.12f)), shape, null));
            chip.setOnClickListener(v -> {
                source = one[0];
                drawChips();
                if (field.getText().toString().trim().length() > 0) search();
            });
            sources.addView(chip, lp(-2, 32, 0, 0, 8, 0));
        }
    }

    private void search() {
        final String words = field.getText().toString().trim();
        if (words.isEmpty()) return;
        hideKeyboard();
        final String from = source;
        final int mine = ++searchToken;
        searching = true;
        trouble = null;
        results = null;
        fill();
        Net.away("music search", () -> {
            List<Tune> found = null;
            String problem = null;
            try {
                found = Tunes.search(from, words);
            } catch (Throwable error) {
                Diary.note("music search " + from + ": " + error);
                problem = Local.of("Поиск не сработал. Проверь интернет или выбери другой источник");
            }
            final List<Tune> done = found;
            final String said = problem;
            post(() -> {
                if (mine != searchToken) return;
                searching = false;
                results = done;
                trouble = said;
                fill();
            });
        });
    }

    private void hideKeyboard() {
        try {
            InputMethodManager keys = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            keys.hideSoftInputFromWindow(field.getWindowToken(), 0);
            field.clearFocus();
        } catch (Throwable ignored) {
        }
    }

    private void section(String words, String action, View.OnClickListener tap) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        TextView title = TuneViews.text(activity, words, ink, 22, true);
        row.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (action != null) {
            TextView link = TuneViews.text(activity, action, primary, 15, true);
            link.setPadding(dp(12), dp(8), dp(12), dp(8));
            link.setOnClickListener(tap);
            row.addView(link);
        }
        body.addView(row, lp(-1, -2, 20, 20, 12, 10));
    }

    private void note(String words) {
        TextView line = new TextView(activity);
        line.setText(words);
        line.setTextColor(soft);
        line.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        line.setGravity(Gravity.CENTER);
        Fonts.apply(line);
        body.addView(line, lp(-1, -2, 24, 24, 24, 24));
    }

    private void waiting() {
        TuneParts.Spinner spinner = new TuneParts.Spinner(activity);
        spinner.colour(primary);
        LinearLayout.LayoutParams at = lp(48, 48, 0, 32, 0, 32);
        at.gravity = Gravity.CENTER_HORIZONTAL;
        body.addView(spinner, at);
    }

    private void fill() {
        final List<Integer> kept = new ArrayList<>();
        for (int i = 0; i < body.getChildCount(); i++) if (body.getChildAt(i) instanceof HorizontalScrollView) kept.add(body.getChildAt(i).getScrollX());
        final int keptScreen = screen;
        body.removeAllViews();
        body.post(() -> {
            if (keptScreen != screen) return;
            int k = 0;
            for (int i = 0; i < body.getChildCount() && k < kept.size(); i++) {
                if (body.getChildAt(i) instanceof HorizontalScrollView) body.getChildAt(i).scrollTo(kept.get(k++), 0);
            }
        });
        Tune now = TunePlayer.current();
        drawnKey = now == null ? null : now.key() + TunePlayer.playing() + TunePlayer.loading();
        if (screen == SEARCH) {
            if (searching) waiting();
            else if (trouble != null) note(trouble);
            else if (results == null) note(Local.of("Найди трек в TikTok, SoundCloud или YouTube Music"));
            else if (results.isEmpty()) note(Local.of("Ничего не нашлось"));
            else rows(results);
        } else if (screen == LIKED) {
            List<Tune> liked = Tunes.liked();
            if (liked.isEmpty()) note(Local.of("Лайкни трек, и он появится здесь. Понравившиеся скачиваются и играют без интернета"));
            else rows(liked);
        } else {
            body.addView(new LikedCard(activity), lp(-1, 120, 16, 4, 16, 0));
            List<Tune> recent = Tunes.recent();
            if (!recent.isEmpty()) {
                section(Local.of("Недавно играло"), null, null);
                shelf(recent.size() > 15 ? recent.subList(0, 15) : recent);
            }
            section(Local.of("Для тебя"), Local.of("Обновить"), v -> TuneRecs.refresh(true));
            List<Tune> recs = TuneRecs.list();
            if (TuneRecs.busy() && (recs == null || recs.isEmpty())) waiting();
            else if (recs == null || recs.isEmpty()) note(TuneRecs.trouble() != null ? TuneRecs.trouble() : Local.of("Послушай или лайкни пару треков, и здесь появится подборка"));
            else shelf(recs);
        }
        mini();
    }

    private void shelf(final List<Tune> tunes) {
        HorizontalScrollView scroller = new HorizontalScrollView(activity);
        scroller.setHorizontalScrollBarEnabled(false);
        scroller.setClipToPadding(false);
        scroller.setPadding(dp(16), 0, dp(16), 0);
        LinearLayout row = new LinearLayout(activity);
        for (int i = 0; i < tunes.size(); i++) {
            final int index = i;
            final Tune tune = tunes.get(i);
            LinearLayout cell = new LinearLayout(activity);
            cell.setOrientation(LinearLayout.VERTICAL);
            FrameLayout art = coverTile(tune, 160, 24);
            cell.addView(art, new LinearLayout.LayoutParams(dp(160), dp(160)));
            boolean current = TunePlayer.isCurrent(tune);
            TextView name = TuneViews.text(activity, title(tune), current ? primary : ink, 15, true);
            name.setPadding(dp(4), dp(8), dp(4), 0);
            cell.addView(name, new LinearLayout.LayoutParams(dp(160), ViewGroup.LayoutParams.WRAP_CONTENT));
            TextView by = TuneViews.text(activity, tune.line(), soft, 13, false);
            by.setPadding(dp(4), 0, dp(4), 0);
            cell.addView(by, new LinearLayout.LayoutParams(dp(160), ViewGroup.LayoutParams.WRAP_CONTENT));
            cell.setOnClickListener(v -> tap(tunes, index));
            pressable(cell);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            at.rightMargin = dp(12);
            row.addView(cell, at);
        }
        scroller.addView(row);
        body.addView(scroller, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    private static String title(Tune tune) {
        return tune.title == null || tune.title.isEmpty() ? Local.of("Без названия") : tune.title;
    }

    private void tap(List<Tune> tunes, int index) {
        Tune tune = tunes.get(index);
        if (TunePlayer.isCurrent(tune)) {
            TuneScreen.open(activity);
            return;
        }
        TunePlayer.play(new ArrayList<>(tunes), index);
    }

    private void pressable(final View view) {
        view.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action == android.view.MotionEvent.ACTION_DOWN) v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(120).start();
            else if (action == android.view.MotionEvent.ACTION_UP || action == android.view.MotionEvent.ACTION_CANCEL)
                v.animate().scaleX(1f).scaleY(1f).setDuration(220).start();
            return false;
        });
    }

    private FrameLayout coverTile(Tune tune, int sizeDp, int radiusDp) {
        FrameLayout frame = new FrameLayout(activity);
        final float r = dp(radiusDp);
        GradientDrawable back = new GradientDrawable();
        back.setColor(tile);
        back.setCornerRadius(r);
        frame.setBackground(back);
        frame.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), r);
            }
        });
        frame.setClipToOutline(true);
        ImageView note = new ImageView(activity);
        note.setImageDrawable(SettingsGlyph.make("music_note", TuneParts.alpha(ink, 0.4f)));
        int noteSide = Math.max(dp(20), dp(sizeDp) / 3);
        frame.addView(note, new FrameLayout.LayoutParams(noteSide, noteSide, Gravity.CENTER));
        ImageView art = new ImageView(activity);
        art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Covers.into(art, tune.cover);
        frame.addView(art, TuneViews.fill());
        if (TunePlayer.isCurrent(tune)) {
            FrameLayout shade = new FrameLayout(activity);
            shade.setBackgroundColor(0x66000000);
            int side = Math.max(dp(22), dp(sizeDp) / 4);
            if (TunePlayer.loading()) {
                TuneParts.Spinner spinner = new TuneParts.Spinner(activity);
                spinner.colour(0xFFFFFFFF);
                shade.addView(spinner, new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
            } else {
                ImageView eq = new ImageView(activity);
                eq.setImageDrawable(SettingsGlyph.make(TunePlayer.playing() ? "graphic_eq" : "pause_fill", 0xFFFFFFFF));
                shade.addView(eq, new FrameLayout.LayoutParams(side, side, Gravity.CENTER));
            }
            frame.addView(shade, TuneViews.fill());
        }
        Tune held = Tunes.kept(tune);
        if (Tunes.loading(tune) && !TunePlayer.isCurrent(tune)) {
            TuneParts.Spinner spinner = new TuneParts.Spinner(activity);
            spinner.colour(0xFFFFFFFF);
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.BOTTOM | Gravity.RIGHT);
            at.setMargins(0, 0, dp(6), dp(6));
            frame.addView(spinner, at);
        } else if (held != null && held.offline() && sizeDp >= 100) {
            ImageView badge = new ImageView(activity);
            badge.setImageDrawable(SettingsGlyph.make("download", 0xFFFFFFFF));
            badge.setPadding(dp(4), dp(4), dp(4), dp(4));
            GradientDrawable dot = new GradientDrawable();
            dot.setShape(GradientDrawable.OVAL);
            dot.setColor(0x88000000);
            badge.setBackground(dot);
            FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(dp(24), dp(24), Gravity.BOTTOM | Gravity.RIGHT);
            at.setMargins(0, 0, dp(8), dp(8));
            frame.addView(badge, at);
        }
        return frame;
    }

    private void rows(final List<Tune> tunes) {
        LinearLayout group = new LinearLayout(activity);
        group.setOrientation(LinearLayout.VERTICAL);
        float big = dp(20), small = dp(4);
        for (int i = 0; i < tunes.size(); i++) {
            final int index = i;
            final Tune tune = tunes.get(i);
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(10), dp(8), dp(4), dp(8));
            float topR = i == 0 ? big : small, bottomR = i == tunes.size() - 1 ? big : small;
            boolean current = TunePlayer.isCurrent(tune);
            row.setBackground(Expressive.tile(activity, current ? Expressive.mix(surface, primary, 0.18f) : surface, TuneParts.alpha(ink, 0.12f), topR, bottomR, big));
            row.addView(coverTile(tune, 52, 12), new LinearLayout.LayoutParams(dp(52), dp(52)));
            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(LinearLayout.VERTICAL);
            words.addView(TuneViews.text(activity, title(tune), current ? primary : ink, 16, true));
            String second = tune.line();
            if (tune.duration > 0) second += " · " + TuneViews.time(tune.duration);
            words.addView(TuneViews.text(activity, second, soft, 13, false));
            LinearLayout.LayoutParams wordsAt = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            wordsAt.leftMargin = dp(14);
            row.addView(words, wordsAt);
            boolean liked = Tunes.isLiked(tune);
            final TuneParts.Button heart = new TuneParts.Button(activity, 24);
            heart.colours(0, liked ? primary : soft);
            heart.glyph(liked ? "favorite_fill" : "favorite");
            heart.setOnClickListener(v -> {
                Tunes.toggle(tune);
                heart.setScaleX(0.7f);
                heart.setScaleY(0.7f);
                heart.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start();
            });
            row.addView(heart, new LinearLayout.LayoutParams(dp(48), dp(48)));
            row.setOnClickListener(v -> tap(tunes, index));
            LinearLayout.LayoutParams rowAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) rowAt.topMargin = dp(2);
            group.addView(row, rowAt);
        }
        body.addView(group, lp(-1, -2, 16, 4, 16, 0));
    }

    private final class LikedCard extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        LikedCard(Context context) {
            super(context);
            setWillNotDraw(false);
            ImageView heart = new ImageView(context);
            heart.setImageDrawable(SettingsGlyph.make("favorite_fill", onPrimary));
            heart.setScaleType(ImageView.ScaleType.FIT_CENTER);
            FrameLayout.LayoutParams heartAt = new FrameLayout.LayoutParams(dp(60), dp(60), Gravity.LEFT | Gravity.CENTER_VERTICAL);
            heartAt.leftMargin = dp(22);
            addView(heart, heartAt);
            LinearLayout texts = new LinearLayout(context);
            texts.setOrientation(LinearLayout.VERTICAL);
            TextView title = TuneViews.text(context, Local.of("Понравившиеся"), onPrimary, 21, true);
            texts.addView(title);
            List<Tune> liked = Tunes.liked();
            int offline = 0;
            for (Tune one : liked) if (one.offline()) offline++;
            String line = liked.isEmpty() ? Local.of("Лайкай треки, они скачаются и будут играть без сети")
                    : liked.size() + " " + Local.of("треков") + (offline > 0 ? "  ·  " + Local.of("без сети") + ": " + offline : "");
            TextView sub = TuneViews.text(context, line, TuneParts.alpha(onPrimary, 0.8f), liked.isEmpty() ? 13 : 14, false);
            sub.setSingleLine(liked.isEmpty() ? false : true);
            sub.setMaxLines(liked.isEmpty() ? 3 : 1);
            texts.addView(sub, lp(-1, -2, 0, 4, 0, 0));
            FrameLayout.LayoutParams textsAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_VERTICAL);
            textsAt.leftMargin = dp(98);
            textsAt.rightMargin = dp(liked.isEmpty() ? 24 : 92);
            addView(texts, textsAt);
            if (!liked.isEmpty()) {
                TuneParts.Button play = new TuneParts.Button(context, 28);
                play.colours(onPrimary, primary);
                play.glyph("play_arrow_fill");
                play.shape(0.36f, 0.2f, false);
                play.setOnClickListener(v -> {
                    List<Tune> all = Tunes.liked();
                    if (!all.isEmpty()) TunePlayer.play(all, 0);
                });
                FrameLayout.LayoutParams playAt = new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
                playAt.rightMargin = dp(20);
                addView(play, playAt);
            }
            setOnClickListener(v -> show(LIKED));
            pressable(this);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            rect.set(0, 0, getWidth(), getHeight());
            paint.setShader(new LinearGradient(0, 0, getWidth(), getHeight(), primary, Expressive.mix(primary, 0xFF000000, 0.28f), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, dp(28), dp(28), paint);
        }
    }

    private void mini() {
        Tune tune = TunePlayer.current();
        boolean was = mini.getVisibility() == VISIBLE;
        mini.setVisibility(tune == null ? GONE : VISIBLE);
        if (was != (tune != null)) place();
        if (tune == null) return;
        miniTitle.setText(title(tune));
        miniLine.setText(TunePlayer.trouble() != null ? TunePlayer.trouble() : tune.line());
        if (tune.cover != null && !tune.cover.equals(miniArt.getTag(0x7e0c0a01))) Covers.into(miniArt, tune.cover);
        miniPlay.glyph(TunePlayer.playing() || TunePlayer.loading() ? "pause_fill" : "play_arrow_fill");
        miniPlay.loading(TunePlayer.loading());
        miniProgress.invalidate();
    }

    private final TunePlayer.Listener playerWatch = () -> {
        Tune now = TunePlayer.current();
        String key = now == null ? null : now.key() + TunePlayer.playing() + TunePlayer.loading();
        if (key == null ? drawnKey != null : !key.equals(drawnKey)) fill();
        else mini();
    };
    private final Tunes.Watcher tunesWatch = this::fill;

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        TunePlayer.listen(playerWatch);
        Tunes.watch(tunesWatch);
    }

    @Override
    protected void onDetachedFromWindow() {
        TunePlayer.unlisten(playerWatch);
        Tunes.forget(tunesWatch);
        super.onDetachedFromWindow();
    }
}
