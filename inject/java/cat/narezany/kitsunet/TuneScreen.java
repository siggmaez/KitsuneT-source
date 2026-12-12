package cat.narezany.kitsunet;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

final class TuneScreen extends Dialog {
    private static final String PREFS = "kitsunet_music_screen";
    private static final int COVER = 0, LYRICS = 1, QUEUE = 2;

    private static final class Row {
        View root;
        TextView ruby, main, tr;
    }

    private final Activity activity;
    private final int baseColor;
    private final boolean dark;
    private TuneParts.Scheme scheme;
    private ValueAnimator schemeAnimator;
    private Sheet sheet;
    private FrameLayout container;
    private TuneParts.Ambient ambient;
    private LinearLayout content;
    private View evenSpace;
    private FrameLayout middle, coverHolder;
    private ImageView coverImage, coverNote;
    private LinearLayout lyricsPage, queuePage, lyricsBox, queueBox;
    private TextView lyricsInfo, lyricsStatus, captionView, sourceView, titleView, artistView;
    private TuneParts.Spinner lyricsSpinner;
    private ScrollView lyricsScroll, queueScroll;
    private TuneParts.Button romajiButton, translateButton, shuffleButton, prevButton, playButton, nextButton, repeatButton;
    private ImageView likeButton, closeButton, profileButton, shareButton;
    private TuneParts.Wave seek;
    private TextView lyricsSegment, queueSegment;
    private int mode = COVER;
    private boolean ambientOn, romajiOn, translateOn, closing;
    private String currentKey, lyricsKey, coverKey;
    private TuneLyrics.Lyrics lyrics;
    private TuneLyrics.Lyrics translating;
    private final List<Row> lyricRows = new ArrayList<>();
    private int lyricIndex = -1;
    private long lastLyricsTouch;
    private ValueAnimator translatePulse;
    private final TunePlayer.Listener listener = () -> update(false);
    private final Tunes.Watcher likes = () -> updateLike(false);

    static void open(Activity activity) {
        if (activity == null || TunePlayer.current() == null) return;
        try {
            new TuneScreen(activity).show();
        } catch (Throwable error) {
            Diary.note("music screen: " + error);
        }
    }

    private TuneScreen(Activity activity) {
        super(activity, android.R.style.Theme_Translucent_NoTitleBar);
        this.activity = activity;
        Skin skin = Skin.remembered(activity);
        dark = skin.dark();
        baseColor = dark ? 0xFF121212 : 0xFFFAFAFA;
        android.content.SharedPreferences prefs = activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        ambientOn = prefs.getBoolean("ambient", true);
        romajiOn = prefs.getBoolean("romaji", true);
        translateOn = prefs.getBoolean("translate", false);
        scheme = TuneParts.Scheme.of(Accent.colour(), baseColor, baseColor, dark);
    }

    private void save(String key, boolean value) {
        activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(key, value).apply();
    }

    private int systemBar(String name) {
        int id = getContext().getResources().getIdentifier(name, "dimen", "android");
        return id == 0 ? 0 : getContext().getResources().getDimensionPixelSize(id);
    }

    private int dp(float value) {
        return TuneParts.dp(getContext(), value);
    }

    @Override
    protected void onCreate(android.os.Bundle saved) {
        super.onCreate(saved);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(0));
        window.setWindowAnimations(0);
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS
                | WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS);
        window.setStatusBarColor(0);
        window.setNavigationBarColor(0);
        if (Build.VERSION.SDK_INT >= 28) window.getAttributes().layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        WindowManager.LayoutParams params = window.getAttributes();
        params.width = ViewGroup.LayoutParams.MATCH_PARENT;
        params.height = ViewGroup.LayoutParams.MATCH_PARENT;
        params.dimAmount = 0;
        window.setAttributes(params);
        Context context = getContext();
        container = new FrameLayout(context);
        sheet = new Sheet(context);
        container.addView(sheet, TuneViews.fill());
        setContentView(container, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        container.setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);

        ambient = new TuneParts.Ambient(context);
        ambient.strength(dark ? 0.9f : 0.6f);
        ambient.setVisibility(ambientOn ? View.VISIBLE : View.GONE);
        sheet.addView(ambient, TuneViews.fill());

        content = new LinearLayout(context) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                if (middle != null && evenSpace != null && MeasureSpec.getMode(heightSpec) != MeasureSpec.UNSPECIFIED) {
                    int height = MeasureSpec.getSize(heightSpec) - getPaddingTop() - getPaddingBottom();
                    int width = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
                    int fixed = 0;
                    for (int i = 0; i < getChildCount(); i++) {
                        View child = getChildAt(i);
                        LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) child.getLayoutParams();
                        fixed += lp.topMargin + lp.bottomMargin;
                        if (child == middle || child == evenSpace || child.getVisibility() == GONE) continue;
                        measureChildWithMargins(child, widthSpec, 0, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED), 0);
                        fixed += child.getMeasuredHeight();
                    }
                    int free = Math.max(0, height - fixed);
                    int side = Math.max(dp(120), Math.min(width, free - dp(36)));
                    int gap = Math.max(0, (free - side) / 3);
                    LinearLayout.LayoutParams m = (LinearLayout.LayoutParams) middle.getLayoutParams();
                    LinearLayout.LayoutParams e = (LinearLayout.LayoutParams) evenSpace.getLayoutParams();
                    m.weight = 0;
                    m.height = side + gap * 2;
                    e.weight = 0;
                    e.height = gap;
                }
                super.onMeasure(widthSpec, heightSpec);
            }
        };
        content.setOrientation(LinearLayout.VERTICAL);
        sheet.addView(content, TuneViews.fill());
        content.setPadding(dp(24), systemBar("status_bar_height") + dp(4), dp(24), systemBar("navigation_bar_height") + dp(12));
        container.setOnApplyWindowInsetsListener((v, insets) -> {
            int topInset = Math.max(insets.getSystemWindowInsetTop(), systemBar("status_bar_height"));
            int bottomInset = Math.max(insets.getSystemWindowInsetBottom(), insets.getSystemWindowInsetTop() == 0 ? systemBar("navigation_bar_height") : 0);
            if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout() != null) topInset = Math.max(topInset, insets.getDisplayCutout().getSafeInsetTop());
            content.setPadding(dp(24) + insets.getSystemWindowInsetLeft(), topInset + dp(4),
                    dp(24) + insets.getSystemWindowInsetRight(), bottomInset + dp(12));
            return insets.consumeSystemWindowInsets();
        });

        buildTop(context);
        buildMiddle(context);
        buildInfo(context);
        buildControls(context);
        ambient.anchor(coverHolder);
        update(true);
        applyScheme(scheme);

        sheet.setVisibility(View.INVISIBLE);
        container.post(() -> {
            sheet.setVisibility(View.VISIBLE);
            sheet.setTranslationY(container.getHeight());
            sheet.animate().translationY(0).setDuration(320).setInterpolator(new DecelerateInterpolator(2.4f)).start();
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        TunePlayer.listen(listener);
        Tunes.watch(likes);
    }

    @Override
    protected void onStop() {
        TunePlayer.unlisten(listener);
        Tunes.forget(likes);
        super.onStop();
    }

    @Override
    public void onBackPressed() {
        if (mode != COVER) {
            setMode(COVER);
            return;
        }
        close();
    }

    private void close() {
        if (closing) return;
        closing = true;
        if (sheet == null || container.getHeight() == 0) {
            finishDismiss();
            return;
        }
        sheet.animate().translationY(container.getHeight()).setDuration(240).setInterpolator(new DecelerateInterpolator())
                .withEndAction(this::finishDismiss).start();
    }

    private void finishDismiss() {
        try {
            if (isShowing()) dismiss();
        } catch (Throwable ignored) {
        }
    }

    private ImageView icon(Context context, String glyph, int sizeDp) {
        ImageView view = new ImageView(context);
        view.setImageDrawable(SettingsGlyph.make(glyph, scheme.text));
        view.setTag(glyph);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = dp(Math.max(0, (48 - sizeDp) / 2f));
        view.setPadding(pad, pad, pad, pad);
        view.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(TuneParts.alpha(scheme.text, 0.12f)), null,
                new GradientDrawable() {{ setShape(OVAL); setColor(0xFFFFFFFF); }}));
        return view;
    }

    private void tint(ImageView view, String glyph, int colour) {
        view.setTag(glyph);
        view.setImageDrawable(SettingsGlyph.make(glyph, colour));
    }

    private LinearLayout.LayoutParams linear(int w, int h, float weight, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w <= 0 ? w : dp(w), h <= 0 ? h : dp(h), weight);
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private void buildTop(Context context) {
        FrameLayout top = new FrameLayout(context);
        closeButton = icon(context, "keyboard_arrow_down", 30);
        closeButton.setOnClickListener(v -> close());
        FrameLayout.LayoutParams closeAt = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.LEFT | Gravity.CENTER_VERTICAL);
        closeAt.leftMargin = -dp(12);
        top.addView(closeButton, closeAt);
        LinearLayout middleText = new LinearLayout(context);
        middleText.setOrientation(LinearLayout.VERTICAL);
        middleText.setGravity(Gravity.CENTER_HORIZONTAL);
        captionView = TuneViews.text(context, Local.of("Сейчас играет"), scheme.gray, 12, true);
        captionView.setLetterSpacing(0.04f);
        captionView.setGravity(Gravity.CENTER);
        middleText.addView(captionView, new LinearLayout.LayoutParams(WRAP, WRAP));
        sourceView = TuneViews.text(context, "", scheme.text, 14, true);
        sourceView.setGravity(Gravity.CENTER);
        middleText.addView(sourceView, new LinearLayout.LayoutParams(WRAP, WRAP));
        FrameLayout.LayoutParams textAt = new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER);
        textAt.leftMargin = dp(48);
        textAt.rightMargin = dp(48);
        top.addView(middleText, textAt);
        ImageView ambientButton = icon(context, "flare", 24);
        ambientButton.setAlpha(ambientOn ? 1f : 0.5f);
        ambientButton.setOnClickListener(v -> {
            ambientOn = !ambientOn;
            save("ambient", ambientOn);
            ambientButton.setAlpha(ambientOn ? 1f : 0.5f);
            ambient.animate().cancel();
            if (ambientOn) {
                ambient.setVisibility(View.VISIBLE);
                ambient.breathing(TunePlayer.playing());
            } else {
                ambient.breathing(false);
                ambient.setVisibility(View.GONE);
            }
        });
        FrameLayout.LayoutParams moreAt = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        moreAt.rightMargin = -dp(12);
        top.addView(ambientButton, moreAt);
        content.addView(top, new LinearLayout.LayoutParams(MATCH, dp(52)));
    }

    private void buildMiddle(Context context) {
        middle = new FrameLayout(context);
        content.addView(middle, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        coverHolder = new FrameLayout(context) {
            @Override
            protected void onMeasure(int widthSpec, int heightSpec) {
                int side = Math.min(MeasureSpec.getSize(widthSpec), MeasureSpec.getSize(heightSpec));
                int exact = MeasureSpec.makeMeasureSpec(side, MeasureSpec.EXACTLY);
                super.onMeasure(exact, exact);
            }
        };
        GradientDrawable placeholder = new GradientDrawable();
        placeholder.setCornerRadius(dp(28));
        placeholder.setColor(TuneParts.alpha(scheme.text, 0.08f));
        coverHolder.setBackground(placeholder);
        coverHolder.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(28));
            }
        });
        coverHolder.setClipToOutline(true);
        coverHolder.setElevation(dp(ambientOn ? 4 : 10));
        coverNote = new ImageView(context);
        coverNote.setImageDrawable(SettingsGlyph.make("music_note", TuneParts.alpha(scheme.text, 0.35f)));
        coverHolder.addView(coverNote, new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.CENTER));
        coverImage = new ImageView(context);
        coverImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        coverHolder.addView(coverImage, TuneViews.fill());
        middle.addView(coverHolder, new FrameLayout.LayoutParams(MATCH, MATCH, Gravity.CENTER));

        lyricsPage = new LinearLayout(context);
        lyricsPage.setOrientation(LinearLayout.VERTICAL);
        lyricsPage.setVisibility(View.GONE);
        LinearLayout header = new LinearLayout(context);
        header.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout headerTexts = new LinearLayout(context);
        headerTexts.setOrientation(LinearLayout.VERTICAL);
        headerTexts.addView(pageTitle(context, Local.of("Текст")));
        lyricsInfo = TuneViews.text(context, "", scheme.gray, 12, false);
        lyricsInfo.setVisibility(View.GONE);
        headerTexts.addView(lyricsInfo);
        header.addView(headerTexts, new LinearLayout.LayoutParams(0, WRAP, 1f));
        romajiButton = new TuneParts.Button(context, 22);
        romajiButton.drawable(new TuneParts.Letter("ツ", 0.8f));
        romajiButton.setVisibility(View.GONE);
        romajiButton.setOnClickListener(v -> {
            romajiOn = !romajiOn;
            save("romaji", romajiOn);
            applyRomaji();
            paintToggles();
        });
        header.addView(romajiButton, linear(40, 40, 0, 0, 0, 0, 0));
        translateButton = new TuneParts.Button(context, 22);
        translateButton.glyph("translate");
        translateButton.setVisibility(View.GONE);
        translateButton.setOnClickListener(v -> {
            translateOn = !translateOn;
            save("translate", translateOn);
            if (translateOn) startTranslation();
            applyTranslation();
            paintToggles();
        });
        header.addView(translateButton, linear(40, 40, 0, 4, 0, 0, 0));
        header.setMinimumHeight(dp(40));
        lyricsPage.addView(header, linear(MATCH, WRAP, 0, 0, 0, 0, 4));
        FrameLayout lyricsFrame = new FrameLayout(context);
        lyricsScroll = new ScrollView(context) {
            @Override
            public boolean dispatchTouchEvent(MotionEvent ev) {
                lastLyricsTouch = SystemClock.elapsedRealtime();
                return super.dispatchTouchEvent(ev);
            }
        };
        lyricsScroll.setVerticalScrollBarEnabled(false);
        lyricsScroll.setVerticalFadingEdgeEnabled(true);
        lyricsScroll.setFadingEdgeLength(dp(40));
        lyricsBox = new LinearLayout(context);
        lyricsBox.setOrientation(LinearLayout.VERTICAL);
        lyricsBox.setPadding(0, dp(16), 0, dp(160));
        lyricsScroll.addView(lyricsBox, new ScrollView.LayoutParams(MATCH, WRAP));
        lyricsFrame.addView(lyricsScroll, TuneViews.fill());
        LinearLayout status = new LinearLayout(context);
        status.setOrientation(LinearLayout.VERTICAL);
        status.setGravity(Gravity.CENTER);
        lyricsSpinner = new TuneParts.Spinner(context);
        status.addView(lyricsSpinner, new LinearLayout.LayoutParams(dp(44), dp(44)));
        lyricsStatus = new TextView(context);
        lyricsStatus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        lyricsStatus.setGravity(Gravity.CENTER);
        Fonts.apply(lyricsStatus);
        status.addView(lyricsStatus, linear(WRAP, WRAP, 0, 0, 12, 0, 0));
        FrameLayout.LayoutParams statusAt = new FrameLayout.LayoutParams(MATCH, WRAP, Gravity.CENTER);
        lyricsFrame.addView(status, statusAt);
        lyricsStatus.setTag(status);
        lyricsPage.addView(lyricsFrame, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        middle.addView(lyricsPage, TuneViews.fill());

        queuePage = new LinearLayout(context);
        queuePage.setOrientation(LinearLayout.VERTICAL);
        queuePage.setVisibility(View.GONE);
        queuePage.addView(pageTitle(context, Local.of("Очередь")), linear(WRAP, WRAP, 0, 0, 0, 0, 8));
        queueScroll = new ScrollView(context);
        queueScroll.setVerticalScrollBarEnabled(false);
        queueBox = new LinearLayout(context);
        queueBox.setOrientation(LinearLayout.VERTICAL);
        queueScroll.addView(queueBox, new ScrollView.LayoutParams(MATCH, WRAP));
        queuePage.addView(queueScroll, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        middle.addView(queuePage, TuneViews.fill());
    }

    private TextView pageTitle(Context context, String words) {
        TextView title = TuneViews.text(context, words, scheme.text, 22, true);
        title.setTag("title");
        return title;
    }

    private void buildInfo(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout texts = new LinearLayout(context);
        texts.setOrientation(LinearLayout.VERTICAL);
        titleView = TuneViews.text(context, "", scheme.text, 24, true);
        titleView.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        titleView.setMarqueeRepeatLimit(-1);
        titleView.setHorizontalFadingEdgeEnabled(true);
        titleView.setSelected(true);
        texts.addView(titleView, new LinearLayout.LayoutParams(MATCH, WRAP));
        artistView = TuneViews.text(context, "", scheme.gray, 16, false);
        texts.addView(artistView, linear(MATCH, WRAP, 0, 0, 2, 0, 0));
        row.addView(texts, new LinearLayout.LayoutParams(0, WRAP, 1f));
        likeButton = icon(context, "favorite", 26);
        likeButton.setOnClickListener(v -> {
            Tune tune = TunePlayer.current();
            if (tune == null) return;
            Tunes.toggle(tune);
            updateLike(true);
        });
        row.addView(likeButton, linear(48, 48, 0, 8, 0, -12, 0));
        content.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
        seek = new TuneParts.Wave(context);
        seek.listener(new TuneParts.Wave.Listener() {
            @Override
            public void moved(float progress) {
            }

            @Override
            public void ended(float progress) {
                long end = TunePlayer.duration();
                if (end > 0) TunePlayer.seek((long) (end * progress));
                lastLyricsTouch = 0;
            }
        });
        content.addView(seek, linear(MATCH, WRAP, 0, -6, 10, -6, 0));
    }

    private void buildControls(Context context) {
        LinearLayout row = new LinearLayout(context);
        row.setGravity(Gravity.CENTER_VERTICAL);
        shuffleButton = new TuneParts.Button(context, 24);
        shuffleButton.glyph("swap_horiz");
        shuffleButton.setOnClickListener(v -> {
            TunePlayer.setShuffle(!TunePlayer.shuffle());
            paintToggles();
            fillQueue();
        });
        prevButton = new TuneParts.Button(context, 30);
        prevButton.glyph("skip_previous_fill");
        prevButton.shape(0.5f, 0.25f, false);
        prevButton.setOnClickListener(v -> TunePlayer.previous());
        nextButton = new TuneParts.Button(context, 30);
        nextButton.glyph("skip_next_fill");
        nextButton.shape(0.5f, 0.25f, false);
        nextButton.setOnClickListener(v -> TunePlayer.next());
        repeatButton = new TuneParts.Button(context, 24);
        repeatButton.glyph("repeat");
        repeatButton.setOnClickListener(v -> {
            TunePlayer.setRepeat(!TunePlayer.repeat());
            paintToggles();
        });
        playButton = new TuneParts.Button(context, 36);
        playButton.pressScale(0.9f);
        playButton.setOnClickListener(v -> TunePlayer.toggle());
        row.addView(shuffleButton, linear(48, 48, 0, 0, 0, 0, 0));
        row.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(prevButton, linear(60, 60, 0, 0, 0, 0, 0));
        row.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(playButton, linear(80, 80, 0, 0, 0, 0, 0));
        row.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(nextButton, linear(60, 60, 0, 0, 0, 0, 0));
        row.addView(new View(context), new LinearLayout.LayoutParams(0, 1, 1f));
        row.addView(repeatButton, linear(48, 48, 0, 0, 0, 0, 0));
        content.addView(row, linear(MATCH, WRAP, 0, -4, 8, -4, 0));

        LinearLayout bottom = new LinearLayout(context);
        bottom.setGravity(Gravity.CENTER_VERTICAL);
        profileButton = icon(context, "account_circle", 24);
        profileButton.setOnClickListener(v -> {
            Tune tune = TunePlayer.current();
            if (tune != null && Tune.TIKTOK.equals(tune.source)) ProfileTrack.add(activity, tune);
        });
        bottom.addView(profileButton, linear(48, 48, 0, -12, 0, 0, 0));
        LinearLayout group = new LinearLayout(context);
        group.setGravity(Gravity.CENTER);
        lyricsSegment = segment(context, "lyrics", Local.of("Текст"));
        lyricsSegment.setOnClickListener(v -> setMode(mode == LYRICS ? COVER : LYRICS));
        queueSegment = segment(context, "queue_music", Local.of("Очередь"));
        queueSegment.setOnClickListener(v -> setMode(mode == QUEUE ? COVER : QUEUE));
        group.addView(lyricsSegment, new LinearLayout.LayoutParams(WRAP, dp(40)));
        group.addView(queueSegment, linear(WRAP, 40, 0, 2, 0, 0, 0));
        bottom.addView(group, new LinearLayout.LayoutParams(0, WRAP, 1f));
        shareButton = icon(context, "share", 22);
        shareButton.setOnClickListener(v -> share());
        bottom.addView(shareButton, linear(48, 48, 0, 0, 0, -12, 0));
        evenSpace = new View(context);
        content.addView(evenSpace, new LinearLayout.LayoutParams(MATCH, 0));
        content.addView(bottom, linear(MATCH, 48, 0, 0, 4, 0, 0));
    }

    private TextView segment(Context context, String glyph, String words) {
        TextView view = new TextView(context);
        view.setText(words);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
        view.setGravity(Gravity.CENTER);
        view.setSingleLine(true);
        view.setPadding(dp(14), 0, dp(16), 0);
        view.setCompoundDrawablePadding(dp(8));
        view.setTag(glyph);
        Fonts.apply(view);
        return view;
    }

    private boolean noLyrics() {
        Tune tune = TunePlayer.current();
        return tune != null && Tune.TIKTOK.equals(tune.source) && tune.duration > 0 && tune.duration < 60000L;
    }

    private void paintSegment(TextView view, boolean selected, boolean first) {
        float full = dp(20), inner = dp(6);
        GradientDrawable shape = new GradientDrawable();
        if (selected || (view == queueSegment && lyricsSegment.getVisibility() != View.VISIBLE)) shape.setCornerRadius(full);
        else if (first) shape.setCornerRadii(new float[]{full, full, inner, inner, inner, inner, full, full});
        else shape.setCornerRadii(new float[]{inner, inner, full, full, full, full, inner, inner});
        shape.setColor(selected ? scheme.container : TuneParts.alpha(scheme.text, dark ? 0.1f : 0.07f));
        int fg = selected ? scheme.onContainer : scheme.text;
        view.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(TuneParts.alpha(fg, 0.12f)), shape, null));
        view.setTextColor(fg);
        android.graphics.drawable.Drawable icon = SettingsGlyph.make((String) view.getTag(), fg);
        if (icon != null) {
            icon.setBounds(0, 0, dp(18), dp(18));
            view.setCompoundDrawables(icon, null, null, null);
        }
    }

    private void share() {
        Tune tune = TunePlayer.current();
        if (tune == null) return;
        String link;
        if (Tune.YOUTUBE.equals(tune.source)) link = "https://music.youtube.com/watch?v=" + tune.id;
        else if (Tune.SOUNDCLOUD.equals(tune.source)) link = "https://api.soundcloud.com/tracks/" + tune.id;
        else link = "https://www.tiktok.com/music/-" + tune.id;
        String words = (tune.title == null ? "" : tune.title) + (tune.artist == null || tune.artist.isEmpty() ? "" : " - " + tune.artist) + "\n" + link;
        try {
            Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, words);
            activity.startActivity(Intent.createChooser(send, null));
        } catch (Throwable error) {
            Diary.note("music share: " + error);
        }
    }

    private void update(boolean force) {
        Tune tune = TunePlayer.current();
        if (tune == null) {
            if (!force) close();
            return;
        }
        String key = tune.key();
        boolean changed = force || !TextUtils.equals(key, currentKey);
        if (changed) {
            currentKey = key;
            titleView.setText(tune.title == null || tune.title.isEmpty() ? Local.of("Без названия") : tune.title);
            artistView.setText(tune.line());
            sourceView.setText(tune.sourceName());
            boolean tiktok = Tune.TIKTOK.equals(tune.source);
            profileButton.setEnabled(tiktok);
            paintToggles();
            profileButton.setAlpha(tiktok ? 1f : 0.35f);
            updateLike(false);
            if (mode == LYRICS) loadLyrics();
            fillQueue();
        }
        if (tune.cover != null && !tune.cover.equals(coverKey)) updateCover(tune);
        boolean playing = TunePlayer.playing();
        boolean waiting = TunePlayer.loading();
        playButton.glyph(playing || waiting ? "pause_fill" : "play_arrow_fill");
        playButton.loading(waiting);
        playButton.shape(playing ? 0.3f : 0.5f, 0.2f, true);
        seek.playing(playing);
        ambient.breathing(ambientOn && playing);
        nextButton.setAlpha(TunePlayer.hasNext() ? 1f : 0.4f);
        long total = TunePlayer.duration();
        long now = TunePlayer.position();
        seek.duration(total);
        if (!seek.dragging()) seek.progress(total > 0 ? now / (float) total : 0f);
        if (mode == LYRICS) followLyrics(now);
        if (mode == QUEUE) markQueue();
        paintToggles();
    }

    private void updateCover(Tune tune) {
        coverKey = tune.cover;
        final String key = tune.cover;
        Covers.get(key, picture -> {
            if (!TextUtils.equals(key, coverKey) || closing) return;
            if (picture == null) {
                coverImage.setImageDrawable(null);
                coverNote.setVisibility(View.VISIBLE);
                ambient.source(null);
                return;
            }
            coverNote.setVisibility(View.GONE);
            coverImage.setAlpha(0f);
            coverImage.setImageBitmap(picture);
            coverImage.animate().alpha(1f).setDuration(250).start();
            Bitmap small = null;
            try {
                small = Bitmap.createScaledBitmap(picture, 64, 64, true);
            } catch (Throwable ignored) {
            }
            ambient.source(small);
            if (small != null) {
                final Bitmap forColours = small;
                Net.away("music colours", () -> {
                    int[] picked = TuneParts.Scheme.picked(forColours);
                    int bg = soften(picked[0]);
                    final TuneParts.Scheme next = TuneParts.Scheme.of(picked[0], bg, baseColor, dark);
                    coverImage.post(() -> {
                        if (TextUtils.equals(key, coverKey) && !closing) animateScheme(next);
                    });
                });
            }
        });
    }

    private int soften(int colour) {
        float[] hsv = new float[3];
        android.graphics.Color.colorToHSV(colour, hsv);
        int strong = dark ? TuneParts.Scheme.hsl(hsv[0], Math.min(hsv[1], 0.65f), 0.3f) : TuneParts.Scheme.hsl(hsv[0], Math.min(hsv[1], 0.6f), 0.8f);
        return Expressive.mix(baseColor, strong, dark ? 0.85f : 0.75f);
    }

    private void animateScheme(TuneParts.Scheme to) {
        if (schemeAnimator != null) schemeAnimator.cancel();
        final TuneParts.Scheme from = scheme;
        schemeAnimator = ValueAnimator.ofFloat(0, 1);
        schemeAnimator.setDuration(450);
        schemeAnimator.addUpdateListener(a -> applyScheme(from.blend(to, (float) a.getAnimatedValue())));
        schemeAnimator.start();
    }

    private void applyScheme(TuneParts.Scheme s) {
        scheme = s;
        sheet.invalidate();
        seek.colours(s.primary, s.track, s.gray);
        playButton.colours(s.primary, s.onPrimary);
        prevButton.colours(s.container, s.onContainer);
        nextButton.colours(s.container, s.onContainer);
        artistView.setTextColor(s.gray);
        captionView.setTextColor(s.gray);
        lyricsInfo.setTextColor(s.gray);
        lyricsStatus.setTextColor(s.gray);
        lyricsSpinner.colour(s.primary);
        paintToggles();
        updateLike(false);
    }

    private void paintToggles() {
        paintToggle(shuffleButton, TunePlayer.shuffle());
        repeatButton.glyph(TunePlayer.repeat() ? "repeat_one" : "repeat");
        paintToggle(repeatButton, TunePlayer.repeat());
        paintToggle(romajiButton, romajiOn);
        paintToggle(translateButton, translateOn);
        boolean hide = noLyrics();
        lyricsSegment.setVisibility(hide ? View.GONE : View.VISIBLE);
        if (hide && mode == LYRICS) setMode(COVER);
        paintSegment(lyricsSegment, mode == LYRICS, true);
        paintSegment(queueSegment, mode == QUEUE, false);
    }

    private void paintToggle(TuneParts.Button button, boolean on) {
        button.colours(on ? scheme.container : 0, on ? scheme.onContainer : scheme.gray);
        button.shape(on ? 0.3f : 0.5f, 0.2f, true);
    }

    private void updateLike(boolean bounce) {
        Tune tune = TunePlayer.current();
        boolean liked = tune != null && Tunes.isLiked(tune);
        tint(likeButton, liked ? "favorite_fill" : "favorite", liked ? scheme.primary : scheme.text);
        if (bounce) {
            likeButton.animate().cancel();
            likeButton.setScaleX(0.7f);
            likeButton.setScaleY(0.7f);
            likeButton.animate().scaleX(1f).scaleY(1f).setDuration(380).setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start();
        }
    }

    private void setMode(int to) {
        if (mode == to) return;
        mode = to;
        fade(coverHolder, to == COVER);
        fade(lyricsPage, to == LYRICS);
        fade(queuePage, to == QUEUE);
        ambient.mode(to == COVER ? 1f : 0.4f);
        paintToggles();
        if (to == LYRICS) loadLyrics();
        else if (to == QUEUE) {
            fillQueue();
            queueScroll.post(this::scrollQueue);
        }
    }

    private void fade(View view, boolean show) {
        view.animate().cancel();
        if (show) {
            view.setVisibility(View.VISIBLE);
            view.setAlpha(0f);
            view.animate().alpha(1f).setDuration(200).start();
        } else if (view.getVisibility() == View.VISIBLE) {
            view.animate().alpha(0f).setDuration(150).withEndAction(() -> view.setVisibility(View.GONE)).start();
        }
    }

    private void lyricsWaiting(boolean spinning, String words) {
        View status = (View) lyricsStatus.getTag();
        status.setVisibility(spinning || words != null ? View.VISIBLE : View.GONE);
        lyricsSpinner.setVisibility(spinning ? View.VISIBLE : View.GONE);
        lyricsStatus.setText(words == null ? "" : words);
        lyricsStatus.setVisibility(words == null ? View.GONE : View.VISIBLE);
    }

    private void loadLyrics() {
        final Tune tune = TunePlayer.current();
        if (tune == null) return;
        final String key = tune.key();
        if (TextUtils.equals(key, lyricsKey)) return;
        lyricsKey = key;
        lyrics = null;
        lyricIndex = -1;
        lyricRows.clear();
        lyricsBox.removeAllViews();
        lyricsScroll.scrollTo(0, 0);
        lyricsInfo.setVisibility(View.GONE);
        romajiButton.setVisibility(View.GONE);
        translateButton.setVisibility(View.GONE);
        setTranslatePulse(false);
        lyricsWaiting(true, null);
        TuneLyrics.find(tune.title, tune.artist, (int) (Math.max(tune.duration, TunePlayer.duration()) / 1000), found -> {
            if (!TextUtils.equals(key, lyricsKey) || closing) return;
            if (found == null) {
                lyricsWaiting(false, Local.of("Текст не нашёлся"));
                lyricsKey = key + "_none";
                return;
            }
            showLyrics(found);
        });
    }

    private Row lyricRow(Context context, String text, boolean synced) {
        Row row = new Row();
        LinearLayout box = new LinearLayout(context);
        box.setOrientation(LinearLayout.VERTICAL);
        row.root = box;
        row.ruby = TuneViews.text(context, "", TuneParts.alpha(scheme.text, 0.7f), synced ? 14 : 13, true);
        row.ruby.setSingleLine(false);
        row.ruby.setVisibility(View.GONE);
        box.addView(row.ruby, linear(MATCH, WRAP, 0, 0, 0, 0, 1));
        row.main = TuneViews.text(context, text, scheme.text, synced ? 24 : 20, true);
        row.main.setSingleLine(false);
        row.main.setEllipsize(null);
        row.main.setLineSpacing(dp(synced ? 2 : 3), 1f);
        box.setPadding(0, dp(synced ? 8 : 4), 0, dp(synced ? 8 : 4));
        box.addView(row.main, new LinearLayout.LayoutParams(MATCH, WRAP));
        row.tr = TuneViews.text(context, "", TuneParts.alpha(scheme.text, 0.7f), 14, false);
        row.tr.setSingleLine(false);
        row.tr.setVisibility(View.GONE);
        box.addView(row.tr, linear(MATCH, WRAP, 0, 0, 2, 0, 0));
        return row;
    }

    private void showLyrics(final TuneLyrics.Lyrics found) {
        lyrics = found;
        lyricsWaiting(false, null);
        lyricsBox.removeAllViews();
        lyricRows.clear();
        lyricIndex = -1;
        Context context = getContext();
        boolean synced = found.synced();
        List<String> texts = found.textLines();
        if (synced) {
            for (final TuneLyrics.Line line : found.lines) {
                Row row = lyricRow(context, TextUtils.isEmpty(line.text) ? "♪" : line.text, true);
                row.root.setAlpha(0.4f);
                row.root.setOnClickListener(v -> {
                    lastLyricsTouch = 0;
                    TunePlayer.seek(line.time);
                    if (!TunePlayer.playing()) TunePlayer.resume();
                });
                lyricsBox.addView(row.root, new LinearLayout.LayoutParams(MATCH, WRAP));
                lyricRows.add(row);
            }
        } else {
            for (String raw : texts) {
                String line = raw.trim();
                Row row;
                if (line.isEmpty()) {
                    row = new Row();
                    row.root = new View(context);
                    lyricsBox.addView(row.root, new LinearLayout.LayoutParams(MATCH, dp(18)));
                } else if (line.length() > 2 && line.startsWith("[") && line.endsWith("]")) {
                    row = new Row();
                    TextView label = TuneViews.text(context, line.substring(1, line.length() - 1), scheme.primary, 13, true);
                    label.setLetterSpacing(0.06f);
                    label.setAllCaps(true);
                    label.setPadding(0, dp(6), 0, dp(4));
                    row.root = label;
                    lyricsBox.addView(label, new LinearLayout.LayoutParams(MATCH, WRAP));
                } else {
                    row = lyricRow(context, line, false);
                    lyricsBox.addView(row.root, new LinearLayout.LayoutParams(MATCH, WRAP));
                }
                lyricRows.add(row);
            }
        }
        TextView credit = TuneViews.text(context, Local.of("Текст") + ": " + found.source, scheme.gray, 12, false);
        credit.setPadding(0, dp(24), 0, 0);
        lyricsBox.addView(credit, new LinearLayout.LayoutParams(MATCH, WRAP));
        lyricsInfo.setText(synced ? found.source : found.source + " · " + Local.of("без синхронизации"));
        lyricsInfo.setVisibility(View.VISIBLE);
        boolean needs = TuneLyrics.needsRomaji(found);
        romajiButton.setVisibility(needs ? View.VISIBLE : View.GONE);
        if (needs) {
            if (found.romaji != null) applyRomaji();
            else TuneLyrics.romanize(found, () -> {
                if (lyrics == found && !closing) applyRomaji();
            });
        }
        TuneLyrics.detectLanguage(found, lang -> {
            if (lyrics != found || closing) return;
            boolean other = lang != null && !lang.equals(appLanguage());
            translateButton.setVisibility(other ? View.VISIBLE : View.GONE);
            if (other && translateOn) startTranslation();
            applyTranslation();
        });
        update(false);
    }

    private static String appLanguage() {
        return TuneLyrics.baseLanguage(java.util.Locale.getDefault().getLanguage());
    }

    private void startTranslation() {
        final TuneLyrics.Lyrics found = lyrics;
        if (found == null || translating == found || translateButton.getVisibility() != View.VISIBLE) return;
        String lang = appLanguage();
        if (lang == null || found.translations.containsKey(lang)) return;
        translating = found;
        setTranslatePulse(true);
        TuneLyrics.translate(found, lang, 0, (lines, error) -> {
            if (translating == found) translating = null;
            if (lyrics != found || closing) return;
            setTranslatePulse(false);
            if (lines == null) {
                translateOn = false;
                save("translate", false);
                paintToggles();
                Screen.say(Local.of("Не получилось перевести текст"));
            }
            applyTranslation();
        });
    }

    private void setTranslatePulse(boolean on) {
        if (translatePulse != null) {
            translatePulse.cancel();
            translatePulse = null;
        }
        if (!on) {
            translateButton.icon.setAlpha(1f);
            return;
        }
        translatePulse = ValueAnimator.ofFloat(1f, 0.35f);
        translatePulse.setDuration(600);
        translatePulse.setRepeatMode(ValueAnimator.REVERSE);
        translatePulse.setRepeatCount(ValueAnimator.INFINITE);
        translatePulse.addUpdateListener(a -> translateButton.icon.setAlpha((float) a.getAnimatedValue()));
        translatePulse.start();
    }

    private void applyTranslation() {
        TuneLyrics.Lyrics found = lyrics;
        if (found == null) return;
        ArrayList<String> tr = translateOn && translateButton.getVisibility() == View.VISIBLE ? found.translations.get(appLanguage()) : null;
        for (int i = 0; i < lyricRows.size(); i++) {
            Row row = lyricRows.get(i);
            if (row.tr == null) continue;
            String text = tr != null && i < tr.size() ? tr.get(i) : null;
            boolean show = !TextUtils.isEmpty(text);
            if (show) row.tr.setText(text);
            row.tr.setVisibility(show ? View.VISIBLE : View.GONE);
        }
    }

    private void applyRomaji() {
        TuneLyrics.Lyrics found = lyrics;
        if (found == null) return;
        ArrayList<String> romaji = found.romaji;
        for (int i = 0; i < lyricRows.size(); i++) {
            Row row = lyricRows.get(i);
            if (row.ruby == null) continue;
            String text = romaji != null && i < romaji.size() ? romaji.get(i) : null;
            if (romajiOn && !TextUtils.isEmpty(text)) {
                row.ruby.setText(text);
                row.ruby.setVisibility(View.VISIBLE);
            } else row.ruby.setVisibility(View.GONE);
        }
    }

    private void followLyrics(long nowMs) {
        if (lyrics == null || !lyrics.synced() || lyricRows.isEmpty()) return;
        long at = nowMs + 250;
        int lo = 0, hi = lyrics.lines.size() - 1, found = -1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            if (lyrics.lines.get(mid).time <= at) {
                found = mid;
                lo = mid + 1;
            } else hi = mid - 1;
        }
        if (found == lyricIndex) return;
        if (lyricIndex >= 0 && lyricIndex < lyricRows.size()) lyricRows.get(lyricIndex).root.animate().alpha(0.4f).setDuration(250).start();
        lyricIndex = found;
        if (found < 0 || found >= lyricRows.size()) return;
        View line = lyricRows.get(found).root;
        line.animate().alpha(1f).setDuration(250).start();
        if (SystemClock.elapsedRealtime() - lastLyricsTouch > 3000) lyricsScroll.smoothScrollTo(0, Math.max(0, line.getTop() - lyricsScroll.getHeight() / 3));
    }

    private void fillQueue() {
        if (queueBox == null) return;
        queueBox.removeAllViews();
        List<Tune> list = TunePlayer.queue();
        Context context = getContext();
        for (int i = 0; i < list.size(); i++) {
            final int index = i;
            Tune tune = list.get(i);
            LinearLayout row = new LinearLayout(context);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(8), dp(6), dp(8), dp(6));
            ImageView art = TuneViews.cover(context, 48, 10, TuneParts.alpha(scheme.text, 0.08f));
            Covers.into(art, tune.cover);
            row.addView(art);
            LinearLayout words = new LinearLayout(context);
            words.setOrientation(LinearLayout.VERTICAL);
            words.addView(TuneViews.text(context, tune.title == null ? "" : tune.title, scheme.text, 15, true));
            words.addView(TuneViews.text(context, tune.line(), scheme.gray, 13, false));
            LinearLayout.LayoutParams wordsAt = new LinearLayout.LayoutParams(0, WRAP, 1f);
            wordsAt.leftMargin = dp(12);
            row.addView(words, wordsAt);
            row.setBackground(Expressive.tile(context, 0, TuneParts.alpha(scheme.text, 0.12f), dp(16), dp(16), dp(16)));
            row.setOnClickListener(v -> TunePlayer.jump(index));
            row.setTag(index);
            queueBox.addView(row, new LinearLayout.LayoutParams(MATCH, WRAP));
        }
        markQueue();
    }

    private void markQueue() {
        int now = TunePlayer.index();
        for (int i = 0; i < queueBox.getChildCount(); i++) {
            View row = queueBox.getChildAt(i);
            boolean on = Integer.valueOf(now).equals(row.getTag());
            GradientDrawable fill = new GradientDrawable();
            fill.setCornerRadius(dp(16));
            fill.setColor(on ? scheme.container : 0);
            row.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(TuneParts.alpha(scheme.text, 0.12f)), fill, null));
        }
    }

    private void scrollQueue() {
        int now = TunePlayer.index();
        if (now >= 0 && now < queueBox.getChildCount()) queueScroll.scrollTo(0, Math.max(0, queueBox.getChildAt(now).getTop() - dp(8)));
    }

    private class Sheet extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();
        private int shaderTint, shaderHeight;
        private final int slop;
        private float startX, startY, rawStart;
        private boolean dragging;
        private VelocityTracker velocity;

        Sheet(Context context) {
            super(context);
            setWillNotDraw(false);
            slop = ViewConfiguration.get(context).getScaledTouchSlop();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            int h = getHeight();
            int tint = scheme.bg;
            if (shaderTint != tint || shaderHeight != h) {
                shaderTint = tint;
                shaderHeight = h;
                paint.setShader(new LinearGradient(0, 0, 0, h, new int[]{tint, Expressive.mix(tint, baseColor, 0.55f), baseColor},
                        new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
            }
            rect.set(0, 0, getWidth(), h + dp(32));
            float radius = getTranslationY() > 0 ? dp(28) : 0;
            canvas.drawRoundRect(rect, radius, radius, paint);
        }

        private boolean scrollable(float x, float y) {
            View list = mode == LYRICS ? lyricsScroll : mode == QUEUE ? queueScroll : null;
            if (list == null || !list.canScrollVertically(-1)) return false;
            int[] at = new int[2], me = new int[2];
            list.getLocationOnScreen(at);
            getLocationOnScreen(me);
            float lx = x + me[0] - at[0], ly = y + me[1] - at[1];
            return lx >= 0 && ly >= 0 && lx <= list.getWidth() && ly <= list.getHeight();
        }

        private boolean onSeek(float x, float y) {
            int[] at = new int[2], me = new int[2];
            seek.getLocationOnScreen(at);
            getLocationOnScreen(me);
            float ly = y + me[1] - at[1];
            return ly >= 0 && ly <= seek.getHeight();
        }

        @Override
        public boolean onInterceptTouchEvent(MotionEvent ev) {
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    startX = ev.getX();
                    startY = ev.getY();
                    rawStart = ev.getRawY();
                    dragging = false;
                    break;
                case MotionEvent.ACTION_MOVE:
                    float dy = ev.getY() - startY, dx = Math.abs(ev.getX() - startX);
                    if (dy > slop && dy > dx * 1.5f && !scrollable(startX, startY) && !onSeek(startX, startY)) {
                        dragging = true;
                        velocity = VelocityTracker.obtain();
                        return true;
                    }
                    break;
            }
            return false;
        }

        @Override
        public boolean onTouchEvent(MotionEvent ev) {
            if (!dragging) return true;
            if (velocity != null) velocity.addMovement(ev);
            switch (ev.getActionMasked()) {
                case MotionEvent.ACTION_MOVE:
                    setTranslationY(Math.max(0, ev.getRawY() - rawStart));
                    invalidate();
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = false;
                    float speed = 0;
                    if (velocity != null) {
                        velocity.computeCurrentVelocity(1000);
                        speed = velocity.getYVelocity();
                        velocity.recycle();
                        velocity = null;
                    }
                    if (getTranslationY() > getHeight() * 0.25f || speed > dp(900)) close();
                    else animate().translationY(0).setDuration(220).setInterpolator(new DecelerateInterpolator()).start();
                    return true;
            }
            return true;
        }
    }
}
