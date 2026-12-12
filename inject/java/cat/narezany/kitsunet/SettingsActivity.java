package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.Spannable;
import android.text.SpannableString;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

/**
 * KitsuneT's own screen, drawn in TikTok's settings language.
 *
 * Page, cards, title, grey section labels: the shapes are TikTok's, and so are
 * the colours -- not copied out of a screenshot but the ones the row measured
 * off the real settings screen and kept. Opened from the launcher with TikTok
 * never having been on screen, it falls back to plain black or white.
 *
 * Every view is built here in code. Adding a layout or a style would mean
 * adding resources, and adding resources means rewriting a 25 MB resource
 * table -- the one thing this build refuses to do.
 */
public class SettingsActivity extends Activity {
    void accountAppearanceChanged(){skin=Skin.forSettings(this);rebuild();}

    private Skin skin;
    private FrameLayout root;
    private final java.util.Map<String,View> settingTargets=new java.util.HashMap<>();
    private LinearLayout column;
    private View restartBar;
    private RestartSymbol restartSymbol;
    private TextView restartWhy, restartAction;
    private GradientDrawable restartBackground;
    private boolean rebuildQueued;
    private boolean badgePlacementOpen,gradientFineOpen;
    private String disclosureKey,renderDisclosureKey;
    private boolean collapsing;
    private final java.util.Map<String,java.util.List<DisclosureBody>> disclosureBodies=new java.util.HashMap<>();
    private final java.util.Map<String,Chevron> disclosureArrows=new java.util.HashMap<>();
    private boolean revealAnimationRequested;
    private boolean revealAnimationUsed;
    private android.view.ViewTreeObserver.OnPreDrawListener scrollRestoreListener;
    private int requestedScrollY;
    private final Runnable delayedRebuild = new Runnable() {
        @Override
        public void run() {
            rebuildQueued = false;
            rebuild();
        }
    };

    /**
     * Whether a setting was changed in this process.
     *
     * Static, because the bar is about the process and not about the screen:
     * leaving the settings and coming back does not un-change what was changed,
     * and only a restart -- which is a new process, where this is false again --
     * does.
     */
    private static boolean pending;

    /** Where the mod, its people and its money live. */
    private static final String CHANNEL = "https://t.me/kitsumods";
    private static final String FORUM = "https://t.me/margeletforum";
    private static final String OWNER_TELEGRAM = "https://t.me/narezany";
    private static final String OWNER_TIKTOK =
            "https://tiktok.com/@narezany?_r=1&_t=ZT-99hPDJ26hji_";
    /** Where a receipt goes: the channel's own messages, not somebody's inbox. */
    private static final String CHANNEL_WRITE = "https://github.com/siggmaez/KitsuneT/issues";
    private static final String SKYTOK = "https://t.me/SkyTok_Mod";
    private static final String GIT = "https://github.com/siggmaez/KitsuneT";
    private static final String DOCS_PLUGINS =
            "https://github.com/siggmaez/KitsuneT/src/branch/main/docs/plugins.md";
    private static final String DOCS_STYLES =
            "https://github.com/siggmaez/KitsuneT/src/branch/main/docs/mtui.md";
    private static final String YOOMONEY = "https://yoomoney.ru/to/4100118196133693";
    private static final String BOOSTY = "https://boosty.to/ega_link";
    private static final String FUNPAY = "https://funpay.com/lots/offer?id=80127335";
    /** Stars go as gifts to this account; the link opens it in Telegram. */
    private static final String STARS = "https://t.me/narezany";

    private boolean countriesOpen;
    private boolean accentOpen;
    private Dot accentCustomSwatch;
    private boolean textOpen;
    private boolean backgroundOpen;
    private boolean themeColoursOpen;
    private boolean fontOpen;
    private ScrollView page;
    private int settingsGroup;
    /** The page open inside a shelf, or null for the shelf's own list of pages. */
    private String settingsPage;

    /**
     * A page of a shelf: one subject, with a name and a line that says what is in it.
     * Its settings are the sections listed, in the order they are built.
     */
    private static final class Shelf {
        final int group; final String id, icon, title, note; final String[] sections;
        Shelf(int group, String id, String icon, String title, String note, String... sections) {
            this.group = group; this.id = id; this.icon = icon; this.title = title; this.note = note; this.sections = sections;
        }
    }

    private static Shelf[] shelves;

    private Shelf[] shelves() {
        if (shelves != null) return shelves;
        shelves = new Shelf[] {
            new Shelf(1, "style", "image", Local.of("Значок приложения"), "", Text.APPEARANCE),
            new Shelf(1, "md3", "view_compact", Text.MD3_TIKTOK, Text.PAGE_MD3_NOTE, Text.MD3_TIKTOK),
            new Shelf(1, "theme", "contrast", Text.THEME, Text.PAGE_THEME_NOTE, Text.THEME),
            new Shelf(1, "font", "text_fields", Text.FONT, Text.PAGE_FONT_NOTE, Text.FONT),
            new Shelf(1, "editor", "tune", EDITOR, EDITOR_NOTE, EDITOR),
            new Shelf(1, "typing", "edit", TYPING, TYPING_NOTE, TYPING),
            new Shelf(1, "motionblur", "animation", MOTION_BLUR, MOTION_BLUR_NOTE, MOTION_BLUR),
            new Shelf(1, "uimotion", "animation", UI_MOTION, UI_MOTION_NOTE, UI_MOTION),
            new Shelf(2, "badges", "verified", Text.BADGES, Text.PAGE_BADGES_NOTE, Text.BADGES),
            new Shelf(2, "foxbadges", "verified", FOX_BADGES, FOX_BADGES_NOTE, FOX_BADGES),
            new Shelf(2, "foxwrapped", "flare", FOX_WRAPPED, FOX_WRAPPED_NOTE, FOX_WRAPPED),
            new Shelf(2, "frames", "account_circle", FRAMES, FRAMES_NOTE, FRAMES),
            new Shelf(2, "gradient", "palette", Text.GRADIENT, Text.PAGE_GRADIENT_NOTE, Text.GRADIENT),
            new Shelf(2, "nickfont", "text_fields", NICK_FONT, NICK_FONT_NOTE, NICK_FONT),
            new Shelf(2, "look", "account_circle", Text.PROFILE_VIEW, Text.PAGE_LOOK_NOTE, Text.PROFILE_VIEW),
            new Shelf(2, "account", "fingerprint", Text.ACCOUNT, Text.PAGE_ACCOUNT_NOTE, Text.ACCOUNT),
            new Shelf(2, "reposts", "repeat", REPOSTS, REPOSTS_NOTE, REPOSTS),
            new Shelf(3, "feed", "view_compact", Text.FEED, Text.PAGE_FEED_NOTE, Text.FEED, PLAY_QUALITY, AMBIENT, BEAT, Text.SIMPLE_FEED, Text.DATE_FILTER),
            new Shelf(3, "foxanti", "swap_vert", FOX_ANTI, FOX_ANTI_NOTE, FOX_ANTI),
            new Shelf(3, "video", "play_circle", Text.VIDEO, Text.PAGE_VIDEO_NOTE, Text.VIDEO, Text.FPS),
            new Shelf(3, "foxradar", "timeline", FOX_RADAR, FOX_RADAR_NOTE, FOX_RADAR),
            new Shelf(3, "sponsor", "fast_forward", SPONSOR, SPONSOR_NOTE, SPONSOR),
            new Shelf(3, "region", "public", Text.REGION, Text.PAGE_REGION_NOTE, Text.REGION, Text.COUNTRY),
            new Shelf(3, "burn", "eye_open", BURN, Text.PAGE_BURN_NOTE, BURN),
            new Shelf(3, "motion", "animation", MOTION, MOTION_NOTE, MOTION),
            new Shelf(4, "downloads", "download", Text.DOWNLOADS, Text.PAGE_DOWNLOADS_NOTE, Text.DOWNLOADS),
            new Shelf(4, "cleanlinks", "link", CLEAN_LINKS, CLEAN_LINKS_NOTE, CLEAN_LINKS),
            new Shelf(4, "foxdata", "lock", FOX_DATA, FOX_DATA_NOTE, FOX_DATA),
            new Shelf(4, "backup", "restore", Text.BACKUP, Text.PAGE_BACKUP_NOTE, Text.BACKUP),
            new Shelf(4, "diagnostics", "bug_report", Text.DIAGNOSTICS, Text.PAGE_DIAGNOSTICS_NOTE, Text.DIAGNOSTICS),
            new Shelf(4, "diary", "article", Text.DIARY, Text.PAGE_DIARY_NOTE, Text.DIARY),
            new Shelf(5, "update", "update", Text.UPDATE, Text.PAGE_UPDATE_NOTE, Text.CHANNEL, Text.UPDATE),
            new Shelf(5, "thanks", "favorite_border", Text.THANKS, Text.PAGE_THANKS_NOTE, Text.THANKS),
            new Shelf(6, "plugins", "extension", Text.PLUGINS, "", Text.PLUGINS),
            new Shelf(9, "ghost", "visibility_off", GHOST, GHOST_NOTE, GHOST),
            new Shelf(9, "cleanlinks", "link", CLEAN_LINKS, CLEAN_LINKS_NOTE, CLEAN_LINKS),
            new Shelf(7, "streaks", "schedule", Text.STREAKS, Text.PAGE_STREAKS_NOTE, Text.STREAKS),
            new Shelf(7, "notifications", "notifications", Text.NOTIFICATIONS, Text.PAGE_NOTIFICATIONS_NOTE, Text.NOTIFICATIONS),
            new Shelf(9, "applock", "lock", ENTRY_PROTECTION, "", ENTRY_PROTECTION),
            new Shelf(8, "party", "star", PARTY_GAME, PARTY_NOTE, PARTY_GAME),
            new Shelf(7, "deleted", "block", DELETED, DELETED_NOTE, DELETED),
            new Shelf(8, "rubble", "open_with", Text.FUN_RUBBLE, Text.PAGE_RUBBLE_NOTE, Text.FUN_RUBBLE),
            new Shelf(8, "tilcayo", "animation", Text.FUN_TILCAYO_RUN, Text.PAGE_TILCAYO_NOTE, Text.FUN_TILCAYO_RUN),
            new Shelf(8, "screamers", "animation", Text.FUN_SCREAMERS, Text.PAGE_SCREAMERS_NOTE, Text.FUN_SCREAMERS),
            new Shelf(8, "avariyka", "notifications", Text.FUN_AVARIYKA, Text.PAGE_AVARIYKA_NOTE, Text.FUN_AVARIYKA),
            new Shelf(8, "lag", "bug_report", Text.FUN_LAG, "", Text.FUN_LAG),
            new Shelf(8, "slop", "palette", Text.FUN_SLOP, "", Text.FUN_SLOP),
            new Shelf(8, "nofeed", "visibility_off", NO_FEED, NO_FEED_NOTE, NO_FEED),
            new Shelf(8, "cat", "image", Text.FUN_CAT, Text.PAGE_CAT_NOTE, Text.FUN_CAT),
        };
        return shelves;
    }

    private java.util.List<Shelf> shelvesOf(int group) {
        java.util.List<Shelf> out = new java.util.ArrayList<>();
        for (Shelf one : shelves()) {
            if (one.group != group) continue;
            if (one.id.equals("party") && !Party.open()) continue;
            if (hiddenShelf(one.id)) continue;
            if (Version.LITE) { boolean any = false; for (String section : one.sections) any |= inLite(section); if (!any) continue; }
            out.add(one);
        }
        return out;
    }

    private Shelf shelf(String id) {
        if (id == null) return null;
        for (Shelf one : shelves()) if (one.id.equals(id)) return one;
        return null;
    }

    private Shelf shelfOfSection(String section) {
        for (Shelf one : shelves()) for (String name : one.sections) if (name.equals(section)) return one;
        return null;
    }
    private boolean mineOpen;
    private java.util.List<Mine.Held> ordering;
    private boolean streakOpen;
    private boolean fontsAsked;
    private boolean diaryOpen;
    /** Set once the badges have been rearranged by hand and not yet saved. */
    private boolean rearranged;
    /** The card the donation button brings the screen down to. */
    private View donateAnchor;
    private final Runnable badgeUpdates = () -> runOnUiThread(() -> {
        if (!isFinishing() && !isDestroyed()) rebuild();
    });
    private String searchQuery = "";
    private final java.util.Map<String, View> sectionTargets =
            new java.util.HashMap<String, View>();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Kitsune.attach(this);
        // drawn in what TikTok's own settings were last seen wearing, which is
        // the theme when one is on: this screen is opened from that one
        skin = Skin.forSettings(this);
        Unsaved.look(this);
        dressTheWindow();
        // the list may still be the one cached before this screen existed, so
        // redraw when the server answers rather than waiting for a tap
        Badges.tell(badgeUpdates);
        // a test build is only for the people who paid for it, and whether
        // this account is one of them is a thing the server knows -- so the
        // refusal waits for its answer rather than firing on a cold start,
        // when the list of badges is simply not here yet
        Mine.ask(() -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            rebuild();
            if (Tester.on() && !Tester.allowed()) Tester.refuse(this);
        }));
        MargyId.ask(() -> runOnUiThread(() -> {
            if (isFinishing() || isDestroyed()) return;
            rebuild();
        }));
        if (Tester.on() && Tester.asked() && !Tester.allowed()) Tester.refuse(this);

        ScrollView scroll = page = new ScrollView(this);
        scroll.setBackgroundColor(Color.TRANSPARENT);
        scroll.setFillViewport(true);

        column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        column.setPadding(0, statusBar(), 0, dp(32));
        scroll.addView(column, new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        scroll.setOnScrollChangeListener((v, x, y, oldX, oldY) -> updateDock(true));
        root=new FrameLayout(this);
        root.setBackgroundColor(skin.page);
        root.addView(scroll, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        setContentView(root);
        Design.page(this, root, skin.page);
        if(getIntent().getBooleanExtra("kitsunet_quick",false))settingsGroup=QUICK_PAGE;
        rebuild();
        maybeAskForSupport();
        if(getIntent().getBooleanExtra("kitsunet_tutorial",false))root.postDelayed(()->Tutorial.show(this),350L);
        // from the birthday game: it needs a proved account, and this is where proving starts
        if(getIntent().getBooleanExtra("kitsunet_prove",false))root.postDelayed(this::proveAccount,350L);
        openPluginFile(getIntent());
        openStats(getIntent());
    }

    private Bundle stats;

    /** Opened from the button beside a video's share button: that video's numbers. */
    private void openStats(Intent intent) {
        Bundle given = intent == null ? null : intent.getBundleExtra(VideoStats.EXTRA);
        if (given == null) return;
        stats = given;
        settingsGroup = STATS_PAGE;
        settingsPage = null;
        searchQuery = "";
        rebuildAt(0);
    }

    private static final int STATS_PAGE = 96;
    private static final int COINS_PAGE = 94;

    void openCoins() {
        if (navigating) return;
        navigating = true;
        Motion.navigate(column, 1f, () -> { settingsGroup = COINS_PAGE; settingsPage = null; searchQuery = ""; navigate(); navigating = false; });
    }
    private static final int QUICK_PAGE = 95;
    private static final int EXPERIMENT_PAGE = 93;
    private static final int MODULES_PAGE = 92;
    /** A section opened from the list of all functions goes back to that list. */
    private boolean fromModules;

    private void openPage(final int group) {
        if (navigating) return;
        navigating = true;
        Motion.navigate(column, 1f, () -> { settingsGroup = group; settingsPage = null; searchQuery = ""; navigate(); navigating = false; });
    }

    private void modulesPage() {
        column.addView(title(Local.of("Все функции")));
        LinearLayout own = card();
        own.addView(actionRow("play_circle", Local.of("Радио"), null, () -> Radio.choose(this)));
        own.addView(actionRow("group", Local.of("Смотреть вместе"), null, () -> Rooms.choose(this)));
        own.addView(actionRow("bookmark", Local.of("Клипы"), null, () -> Clips.list(this)));
        own.addView(actionRow("gradient", Text.GRADIENT, null, () -> { fromModules = true; openPage(EXPERIMENT_PAGE); }));
        column.addView(wrap(own));
        for (int group = 1; group <= 9; group++) {
            java.util.List<Shelf> list = new java.util.ArrayList<>();
            for (Shelf one : shelves()) {
                if (one.group != group) continue;
                if (one.id.equals("party") && !Party.open()) continue;
                list.add(one);
            }
            if (list.isEmpty()) continue;
            column.addView(header(groupName(group)));
            LinearLayout card = card();
            for (int i = 0; i < list.size(); i++) {
                final Shelf one = list.get(i);
                if (i > 0) card.addView(line());
                card.addView(actionRow(one.icon, one.title, null, () -> { fromModules = true; openShelf(one.id); }));
            }
            column.addView(wrap(card));
        }
    }

    private void experimentPage() {
        column.addView(title(Local.of("Экспериментальные функции")));
        column.addView(header(Text.GRADIENT));
        column.addView(wrap(gradientCard()));
        column.addView(header(EDITOR));
        column.addView(wrap(actionRow("tune", EDITOR, null, () -> openShelf("editor"))));
        column.addView(header(Local.of("Флаги TikTok")));
        column.addView(wrap(actionRow("tune", Local.of("Флаги TikTok"), null, this::showFlags)));
    }

    private void quickCard(View toggle, String note) {
        LinearLayout card = card();
        card.addView(toggle);
        card.addView(quiet(note));
        column.addView(wrap(card));
    }

    private void quickPage() {
        if (MotionCues.available(this)) quickCard(liveToggleRow("animation", Local.of("Защита от укачивания"), MotionCues.enabled(),
                on -> MotionCues.setEnabled(this, on)),
                Local.of("Точки по краям экрана двигаются вместе с машиной, как на iPhone. Глазам становится понятно, что ты едешь, и меньше укачивает. Когда телефон не двигается, точки исчезают."));
        quickCard(liveToggleRow("speed", Local.of("Режим производительности"), DevicePerformance.light(), DevicePerformance::setLight),
                Local.of("Убирает живое размытие, вращение аватарок, градиенты и тяжёлую анимацию. Помогает, когда телефон греется или TikTok тормозит."));
        quickCard(liveToggleRow("visibility_off", Local.of("Режим призрака"), Ghost.on(Ghost.KEY), on -> Ghost.set(Ghost.KEY, on)),
                Local.of("Никто не увидит, что ты в сети, читаешь или печатаешь, смотрел историю или профиль. «В сети» спрячется после перезапуска TikTok."));
        quickCard(liveToggleRow("fast_forward", Local.of("Спонсор-блок"), SponsorBlock.enabled(), on -> SponsorBlock.set(SponsorBlock.KEY_ON, on)),
                Local.of("Куски, где автор что-то рекламирует, пропускаются сами, а вернуться можно кнопкой «Вернуть»."));
        LinearLayout all = card();
        all.addView(actionRow("tune", Local.of("Все настройки KitsuneT"), null, () -> {
            if (navigating) return;
            navigating = true;
            Motion.navigate(column, 1f, () -> { settingsGroup = 0; settingsPage = null; navigate(); navigating = false; });
        }));
        column.addView(wrap(all));
    }

    private static String whole(long n) {
        return String.format(Locale.ROOT, "%,d", n).replace(',', '\u00A0');
    }

    private static String share(long part, long of) {
        if (of <= 0) return "—";
        return String.format(Locale.ROOT, "%.2f%%", part * 100.0 / of).replace('.', ',');
    }

    private void editAdWords() {
        Panel p = Panel.with(this, skin, Local.of("Слова рекламы"));
        p.text(Local.of("Видео, в описании которого есть такое слово, скрывается, а где его произносят в субтитрах — пропускается. По одному слову или фразе в строке."));
        final android.widget.EditText words = p.field(Local.of("Например: ggdrop, промокод"));
        words.setSingleLine(false); words.setMinLines(4); words.setMaxLines(10); words.setGravity(Gravity.TOP | Gravity.START);
        words.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        words.setText(AdWords.own());
        final boolean[] builtIn = {AdWords.defaults()};
        p.view(liveToggleRow("block", Local.of("Встроенный список") + " (" + AdWords.BUILT_IN.length + ")", builtIn[0], on -> builtIn[0] = on));
        p.text(Local.of("Встроенные") + ": " + String.join(", ", AdWords.BUILT_IN));
        p.primary(Local.of("Сохранить"), () -> { AdWords.setWords(words.getText().toString(), builtIn[0]); Screen.say(Local.of("Сохранено. Сработает с новыми видео.")); });
        p.quiet(Text.CANCEL, null);
        p.show();
    }

    private static String[] localised(String[] russian) {
        String[] out = new String[russian.length];
        for (int i = 0; i < out.length; i++) out[i] = Local.of(russian[i]);
        return out;
    }

    private static final int BEAT_PERMISSION = 0x7442;

    /** Beat vibration reads TikTok's sound through Android's Visualizer, which needs "record audio" granted first. */
    private void setBeat(boolean on) {
        if (on && !BeatHaptics.allowed(this)) {
            Screen.say(Local.of("Android спросит про микрофон: так мод слышит музыку TikTok. Сам микрофон не включается"));
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO}, BEAT_PERMISSION);
            return;
        }
        BeatHaptics.set(on);
        rebuild();
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code != BEAT_PERMISSION) return;
        boolean granted = results.length > 0 && results[0] == android.content.pm.PackageManager.PERMISSION_GRANTED;
        BeatHaptics.set(granted);
        if (!granted) Screen.say(Local.of("Без этого разрешения вибрация в ритм не работает"));
        rebuild();
    }

    private View statRow(String picture, String title, String value) {
        final String copied = value;
        View row = actionRow(picture, title, value, () -> {
            try {
                ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                        .setPrimaryClip(android.content.ClipData.newPlainText(title, copied));
                Toast.makeText(this, Text.COPIED, Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {
            }
        });
        return row;
    }

    /** A row with a bar under it: the part of the views that did this. */
    private View ratioRow(String picture, String title, long part, long of, long best) {
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.addView(statRow(picture, title, share(part, of)));
        final float fill = of <= 0 || best <= 0 ? 0f : Math.min(1f, (float) part / best);
        View bar = new View(this) {
            final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            @Override protected void onDraw(Canvas canvas) {
                float h = getHeight(), w = getWidth();
                paint.setColor(Expressive.mix(skin.card, skin.text, 0.12f));
                canvas.drawRoundRect(0, 0, w, h, h / 2f, h / 2f, paint);
                paint.setColor(Accent.colour());
                canvas.drawRoundRect(0, 0, Math.max(h, w * fill), h, h / 2f, h / 2f, paint);
            }
        };
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(6));
        size.leftMargin = dp(72); size.rightMargin = dp(20); size.bottomMargin = dp(12);
        rows.addView(bar, size);
        return rows;
    }

    private static String compact(long n) {
        if (n < 10_000) return whole(n);
        if (n < 1_000_000) return String.format(Locale.ROOT, "%.1f", n / 1000.0).replace('.', ',').replace(",0", "") + " " + Local.of("тыс.");
        if (n < 1_000_000_000) return String.format(Locale.ROOT, "%.1f", n / 1_000_000.0).replace('.', ',').replace(",0", "") + " " + Local.of("млн");
        return String.format(Locale.ROOT, "%.1f", n / 1_000_000_000.0).replace('.', ',').replace(",0", "") + " " + Local.of("млрд");
    }

    private String postLink(Bundle s) {
        String handle = s.getString("handle", "");
        return "https://www.tiktok.com/@" + (handle.length() > 0 ? handle : "_") + (s.getInt("images") > 0 ? "/photo/" : "/video/") + s.getString("aid", "");
    }

    /** The whole page as text, to send anywhere. */
    private String statsText(Bundle s) {
        long views = s.getLong("play");
        StringBuilder out = new StringBuilder();
        out.append("📊 ").append(Local.of("Статистика видео")).append(" @").append(s.getString("handle", "")).append('\n');
        out.append("👁 ").append(Local.of("Просмотры")).append(": ").append(whole(views)).append('\n');
        out.append("❤️ ").append(Local.of("Лайки")).append(": ").append(whole(s.getLong("digg"))).append(" (").append(share(s.getLong("digg"), views)).append(")\n");
        out.append("💬 ").append(Local.of("Комментарии")).append(": ").append(whole(s.getLong("comment"))).append('\n');
        out.append("↗️ ").append(Local.of("Поделились")).append(": ").append(whole(s.getLong("share"))).append('\n');
        out.append("🔖 ").append(Local.of("Сохранили")).append(": ").append(whole(s.getLong("collect"))).append('\n');
        long engaged = s.getLong("digg") + s.getLong("comment") + s.getLong("share") + s.getLong("collect");
        out.append("⚡ ").append(Local.of("Вовлечённость")).append(": ").append(share(engaged, views)).append('\n');
        if (s.getLong("created") > 0) out.append("🕒 ").append(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.LONG,
                java.text.DateFormat.SHORT).format(new java.util.Date(s.getLong("created") * 1000L))).append('\n');
        out.append("🔗 ").append(postLink(s)).append("\n\nKitsuneT");
        return out.toString();
    }

    private void shareStats() {
        if (stats == null) return;
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_TEXT, statsText(stats));
        startActivity(Intent.createChooser(send, Local.of("Поделиться статистикой")));
    }

    /** One number of the grid: an icon, the number, and a line under it. */
    private View tile(String picture, String name, long value, String under) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(16), dp(12), dp(12), dp(12));
        LinearLayout head = new LinearLayout(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        ImageView glyph = new ImageView(this);
        glyph.setImageDrawable(SettingsGlyph.make(picture, accentInk()));
        head.addView(glyph, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView label = detail(name);
        label.setPadding(dp(6), 0, 0, 0);
        head.addView(label);
        tile.addView(head);
        TextView number = new TextView(this);
        number.setText(compact(value));
        number.setTextColor(skin.text);
        M3Type.titleLarge(number);
        number.setPadding(0, dp(4), 0, 0);
        tile.addView(number);
        if (under != null && under.length() > 0) tile.addView(detail(under));
        final String copied = whole(value);
        tile.setOnClickListener(v -> {
            try {
                ((android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE))
                        .setPrimaryClip(android.content.ClipData.newPlainText(name, copied));
                Toast.makeText(this, Text.COPIED, Toast.LENGTH_SHORT).show();
            } catch (Throwable ignored) {
            }
        });
        Motion.press(tile);
        return tile;
    }

    private LinearLayout pair(View left, View right) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (right != null) row.addView(right, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        else row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        return row;
    }

    private int chartKind = 1;
    private long[][] chartPoints;

    /** The history of one number, as a line over time. */
    private final class Chart extends View {
        final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG), area = new Paint(Paint.ANTI_ALIAS_FLAG),
                text = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG);
        final android.graphics.Path path = new android.graphics.Path(), fill = new android.graphics.Path();

        Chart() {
            super(SettingsActivity.this);
            line.setStyle(Paint.Style.STROKE);
            line.setStrokeWidth(getResources().getDisplayMetrics().density * 2.5f);
            line.setStrokeCap(Paint.Cap.ROUND);
            line.setStrokeJoin(Paint.Join.ROUND);
            text.setTextSize(dp(11));
        }

        @Override protected void onMeasure(int w, int h) { setMeasuredDimension(MeasureSpec.getSize(w), dp(170)); }

        @Override protected void onDraw(Canvas canvas) {
            long[][] points = chartPoints;
            int accent = Accent.colour() | 0xFF000000;
            text.setColor(skin.muted());
            float left = dp(16), right = getWidth() - dp(16), top = dp(14), bottom = getHeight() - dp(26);
            if (points == null) { canvas.drawText(Local.of("Загружаю…"), left, getHeight() / 2f, text); return; }
            if (points.length < 2) {
                canvas.drawText(Local.of("Истории пока мало: точки добавляются,"), left, getHeight() / 2f - dp(8), text);
                canvas.drawText(Local.of("когда ролик смотрят люди с KitsuneT."), left, getHeight() / 2f + dp(10), text);
                return;
            }
            long t0 = points[0][0], t1 = points[points.length - 1][0];
            long low = Long.MAX_VALUE, high = 0;
            for (long[] p : points) { low = Math.min(low, p[chartKind]); high = Math.max(high, p[chartKind]); }
            if (high == low) high = low + 1;
            path.reset(); fill.reset();
            for (int i = 0; i < points.length; i++) {
                float x = left + (right - left) * (points[i][0] - t0) / (float) Math.max(1, t1 - t0);
                float y = bottom - (bottom - top) * (points[i][chartKind] - low) / (float) (high - low);
                if (i == 0) { path.moveTo(x, y); fill.moveTo(x, bottom); }
                else path.lineTo(x, y);
                fill.lineTo(x, y);
                if (i == points.length - 1) {
                    fill.lineTo(x, bottom); fill.close();
                    area.setShader(new android.graphics.LinearGradient(0, top, 0, bottom, (accent & 0xFFFFFF) | 0x55000000,
                            accent & 0xFFFFFF, android.graphics.Shader.TileMode.CLAMP));
                    canvas.drawPath(fill, area);
                    line.setColor(accent);
                    canvas.drawPath(path, line);
                    dot.setColor(accent);
                    canvas.drawCircle(x, y, dp(4), dot);
                }
            }
            java.text.DateFormat day = java.text.DateFormat.getDateInstance(java.text.DateFormat.SHORT);
            canvas.drawText(day.format(new java.util.Date(t0 * 1000L)), left, getHeight() - dp(8), text);
            String end = day.format(new java.util.Date(t1 * 1000L));
            canvas.drawText(end, right - text.measureText(end), getHeight() - dp(8), text);
            canvas.drawText(compact(high), left, top + dp(4), text);
            canvas.drawText("+" + compact(high - low), right - text.measureText("+" + compact(high - low)), top + dp(4), text);
        }
    }

    private void statsPage() {
        final Bundle s = stats;
        if (s == null) return;
        long views = s.getLong("play"), likes = s.getLong("digg"), comments = s.getLong("comment"),
                shares = s.getLong("share"), saves = s.getLong("collect"), downloads = s.getLong("download"),
                reposts = s.getLong("repost");
        long created = s.getLong("created");
        long now = System.currentTimeMillis() / 1000L;
        float hours = created > 0 ? Math.max(1f / 60f, (now - created) / 3600f) : 0f;

        if (topBar != null) {
            ImageView send = new ImageView(this);
            send.setImageDrawable(SettingsGlyph.make("share", skin.text));
            send.setPadding(dp(12), dp(12), dp(12), dp(12));
            send.setContentDescription(Local.of("Поделиться статистикой"));
            send.setOnClickListener(v -> shareStats());
            Motion.press(send);
            topBar.addView(send, new LinearLayout.LayoutParams(dp(48), dp(48)));
        }

        // who, what, when
        LinearLayout head = card();
        LinearLayout who = row();
        who.addView(icon("account_circle"));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(label(s.getString("author", "")));
        String when = "";
        if (created > 0) {
            long age = now - created;
            when = age < 3600 ? (age / 60) + " " + Local.of("мин") : age < 86400 ? (age / 3600) + " " + Local.of("ч")
                    : (age / 86400) + " " + Local.of("дн");
            when = "  ·  " + when + " " + Local.of("назад");
        }
        words.addView(detail("@" + s.getString("handle", "") + when));
        who.addView(words, grow());
        head.addView(who);
        String desc = s.getString("desc", "");
        if (desc.length() > 0) {
            TextView text = detail(desc);
            text.setMaxLines(3);
            text.setEllipsize(android.text.TextUtils.TruncateAt.END);
            text.setPadding(dp(20), 0, dp(20), dp(12));
            head.addView(text);
        }
        column.addView(wrap(head));

        // the numbers, two by two
        LinearLayout grid = card();
        grid.addView(pair(tile("play_circle", Local.of("Просмотры"), views,
                hours > 0 ? compact(Math.round(views / hours)) + " " + Local.of("в час") : null),
                tile("bolt", Local.of("Вовлечённость"), 0, null)));
        // the engagement tile shows a share, not a count
        LinearLayout first = (LinearLayout) ((LinearLayout) grid.getChildAt(0)).getChildAt(1);
        ((TextView) first.getChildAt(1)).setText(share(likes + comments + shares + saves, views));
        grid.addView(pair(tile("favorite_border", Local.of("Лайки"), likes, share(likes, views)),
                tile("chat", Local.of("Комментарии"), comments, share(comments, views))));
        grid.addView(pair(tile("share", Local.of("Поделились"), shares, share(shares, views)),
                tile("bookmark", Local.of("Сохранили"), saves, share(saves, views))));
        if (reposts > 0 || downloads > 0) grid.addView(pair(tile("repeat", Local.of("Репосты"), reposts, null),
                downloads > 0 ? tile("download", Local.of("Скачали"), downloads, null) : null));
        column.addView(wrap(grid));

        // how it grew
        column.addView(section(Local.of("Динамика")));
        LinearLayout chartCard = card();
        final Chart chart = new Chart();
        chartCard.addView(segmented(new String[] {Local.of("Просмотры"), Local.of("Лайки"), Local.of("Комменты")},
                chartKind - 1, at -> { chartKind = at + 1; chart.invalidate(); }));
        chartCard.addView(chart);
        column.addView(wrap(chartCard));
        final String aid = s.getString("aid", "");
        if (aid.length() > 0) VideoStats.history(aid, points -> {
            // the numbers on screen now are the last point
            long[] latest = {now, views, likes, comments, shares, saves};
            if (points.length == 0 || points[points.length - 1][0] < now - 600) {
                long[][] more = java.util.Arrays.copyOf(points, points.length + 1);
                more[points.length] = latest;
                points = more;
            }
            chartPoints = points;
            chart.invalidate();
        });

        // the rest, short
        column.addView(section(Local.of("Подробно")));
        LinearLayout more = card();
        if (created > 0) more.addView(statRow("schedule", Local.of("Опубликовано"), java.text.DateFormat.getDateTimeInstance(
                java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT).format(new java.util.Date(created * 1000L))));
        String region = s.getString("region", "");
        if (region.length() > 0) {
            String name = new Locale("", region.toUpperCase(Locale.ROOT)).getDisplayCountry();
            more.addView(statRow("public", Local.of("Регион"), name.length() > 0 ? name : region));
        }
        long duration = s.getLong("duration");
        StringBuilder file = new StringBuilder();
        if (s.getInt("images") > 0) file.append(s.getInt("images")).append(' ').append(Local.of("фото"));
        else if (duration > 0) file.append(String.format(Locale.ROOT, "%d:%02d", duration / 60000, (duration / 1000) % 60));
        if (s.getLong("width") > 0) file.append(file.length() > 0 ? " · " : "").append(s.getLong("width")).append('×').append(s.getLong("height"));
        if (s.getLong("bitrate") > 0) file.append(" · ").append(String.format(Locale.ROOT, "%.1f", s.getLong("bitrate") / 1_000_000.0).replace('.', ','))
                .append(' ').append(Local.of("Мбит/с"));
        if (file.length() > 0) more.addView(statRow("hd", Local.of("Файл"), file.toString()));
        if (s.getString("music", "").length() > 0) more.addView(statRow("music_note", Local.of("Звук"),
                s.getString("music", "") + (s.getString("music_author", "").length() > 0 ? " · " + s.getString("music_author", "") : "")));
        java.util.ArrayList<String> tags = s.getStringArrayList("tags");
        if (tags != null && !tags.isEmpty()) {
            StringBuilder all = new StringBuilder();
            for (String tag : tags) all.append(all.length() > 0 ? " " : "").append('#').append(tag);
            more.addView(statRow("text_fields", Local.of("Хэштеги"), all.toString()));
        }
        if (s.getBoolean("ad")) more.addView(statRow("info", Local.of("Реклама"), Local.of("да")));
        if (s.getBoolean("ai")) more.addView(statRow("info", Local.of("Сделано с ИИ"), Local.of("да")));
        more.addView(statRow("link", Local.of("Ссылка"), postLink(s)));
        more.addView(statRow("fingerprint", "ID", aid));
        column.addView(wrap(more));
        if (topBar == null) column.addView(wrap(actionRow("share", Local.of("Поделиться статистикой"), null, this::shareStats)));
    }

    /** Set by PluginOpenActivity: a .mtp opened from a file manager, to review as if it were picked here. */
    static final String OPEN_PLUGIN = "kitsunet_open_plugin";
    /** Set by StyleOpenActivity: a .mtui opened from a file manager. */
    static final String OPEN_STYLE = "kitsunet_open_style";

    private void openStyleFile(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(OPEN_STYLE, false) || intent.getData() == null) return;
        final Uri file = intent.getData();
        intent.removeExtra(OPEN_STYLE);
        searchQuery = "";
        settingsGroup = groupOf(Text.APPEARANCE);
        Shelf to = shelfOfSection(Text.APPEARANCE);
        settingsPage = to == null ? null : to.id;
        rebuild();
        root.post(() -> reviewStyle(file));
    }
    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        openPluginFile(intent);
        openStats(intent);
    }

    private void openPluginFile(Intent intent) {
        if (intent == null || !intent.getBooleanExtra(OPEN_PLUGIN, false) || intent.getData() == null) return;
        final Uri file = intent.getData();
        intent.removeExtra(OPEN_PLUGIN);
        settingsGroup = 6;
        settingsPage = "plugins";
        rebuildAt(0);
        root.post(() -> reviewPlugin(file));
    }

    void tutorialStep(int step) {
        String id=step>=0 && step<Text.TUTORIAL_PAGES.length ? Text.TUTORIAL_PAGES[step] : null;
        if(id!=null && id.startsWith("#")){
            int group=0;
            try{group=Integer.parseInt(id.substring(1));}catch(Throwable ignored){}
            settingsGroup=group;
            settingsPage=null;
            searchQuery="";
            rebuildAt(0);
            return;
        }
        Shelf open=shelf(id);
        if(open!=null && Version.LITE && !shelvesOf(open.group).contains(open))open=null;
        settingsGroup=open==null ? 0 : open.group;
        settingsPage=open==null ? null : open.id;
        searchQuery="";
        rebuildAt(0);
    }

    private boolean margyIdOpened;

    @Override
    protected void onResume() {
        super.onResume();
        if(Streaks.isEnabled()){StreakAlarm.schedule(this,false);Streaks.round(this);}
        if (margyIdOpened) {
            margyIdOpened = false;
            ordering = null;
            MargyId.ask(() -> { if (!isFinishing() && !isDestroyed()) rebuild(); });
            Mine.ask(() -> { if (!isFinishing() && !isDestroyed()) rebuild(); });
            Badges.refresh();
        }
        if(root!=null && column!=null)rebuild();
    }

    @Override protected void onPause(){
        navigating=false;
        if(column!=null){column.animate().withEndAction(null).cancel();column.setAlpha(1f);column.setTranslationX(0f);}
        super.onPause();
    }

    private void dressTheWindow() {
        try {
            getWindow().setStatusBarColor(skin.page);
            getWindow().setNavigationBarColor(skin.page);
            if (!skin.dark()) {
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
            }
        } catch (Throwable ignored) {
        }
    }

    // --------------------------------------------------------- the screen

    private void rebuild() {
        final int previousScroll = page == null ? 0 : page.getScrollY();
        rebuildAt(scrollRestoreListener == null ? previousScroll : requestedScrollY);
    }

    private void rebuildAt(int scrollY) {
        final long began = android.os.SystemClock.uptimeMillis();
        renderPage();
        restoreScroll(scrollY);
        Diary.note("timing: settings page " + settingsGroup + " drawn in " + (android.os.SystemClock.uptimeMillis() - began) + " ms");
    }

    private void renderPage() {
        navigating=false;
        collapsing=false;
        column.animate().withEndAction(null).cancel(); column.setAlpha(1f); column.setTranslationX(0f);
        revealAnimationUsed = false;
        boolean animateReveal = revealAnimationRequested;
        revealAnimationRequested = false;
        revealAnimationUsed = !animateReveal;
        // a plain rebuild is asked for by a change: the pages are built again. Moving
        // between them (navigate()) keeps them
        if (!keepPages) built = null;
        keepPages = false;
        renderDisclosureKey=null;
        column.removeAllViews();
        topBar = null;
        heroView = null;
        if (dock != null) { root.removeView(dock); dock = null; dockShown = false; }
        if (floatingSearch != null) { root.removeView(floatingSearch); floatingSearch = null; }
        if (Design.fluent()) root.setBackground(mica()); else root.setBackgroundColor(skin.page);
        column.setBackgroundColor(Color.TRANSPARENT);
        final boolean mono = settingsGroup == 0 && !Version.LITE && searchQuery.length() == 0;
        monoWindow(mono);
        if (liftWatch != null) { root.getViewTreeObserver().removeOnGlobalLayoutListener(liftWatch); liftWatch = null; }
        homeHero = settingsGroup == 0 && !Version.LITE && !Design.frosted();
        if (mono) {
            monoHome();
            showRestartBar();
            if (built == null) column.postDelayed(this::prebuild, 1500);
            return;
        }
        if (settingsGroup == 0 && !Version.LITE && Design.frosted() && searchQuery.length() == 0) {
            glassHome();
            showRestartBar();
            if (built == null) column.postDelayed(this::prebuild, 1500);
            return;
        }
        if (homeHero && searchQuery.length() == 0) {
            homePage();
            showRestartBar();
            if (built == null) column.postDelayed(this::prebuild, 1500);
            return;
        }
        if (homeHero) {
            column.addView(heroCard());
            column.addView(heroSearch());
        } else column.addView(backArrow());
        if (settingsGroup == DONATE_PAGE) {
            column.addView(title(Text.DONATE_BANNER));
            donatePage();
            showRestartBar();
            return;
        }
        if (settingsGroup == COINS_PAGE) {
            column.addView(title(Local.of("Китсу-коины")));
            column.addView(new CoinsPage(this, skin));
            showRestartBar();
            return;
        }
        if (settingsGroup == MODULES_PAGE) {
            modulesPage();
            showRestartBar();
            return;
        }
        if (settingsGroup == EXPERIMENT_PAGE) {
            experimentPage();
            showRestartBar();
            return;
        }
        if (settingsGroup == QUICK_PAGE) {
            column.addView(title(Local.of("Быстрые настройки")));
            quickPage();
            showRestartBar();
            return;
        }
        if (settingsGroup == STATS_PAGE) {
            column.addView(title(Local.of("Статистика видео")));
            statsPage();
            // the reach radar's card, when this is one of the person's own videos it has samples of
            if (stats != null) {
                java.util.List<ReachRadar.Video> radar = ReachRadar.videos(this);
                ReachRadar.Video mine = ReachRadar.find(radar, stats.getString("aid", ""));
                if (mine != null) {
                    LinearLayout box = card();
                    box.addView(FoxScreen.text(this, "Радар охватов", 16, 0));
                    box.addView(FoxScreen.card(this, radar, mine));
                    box.addView(FoxScreen.text(this, FoxScreen.RADAR_NOTE, 12, android.graphics.Color.GRAY));
                    column.addView(box);
                }
            }
            showRestartBar();
            return;
        }
        if (settingsGroup == COUNTRY_PAGE) {
            column.addView(title(Local.of("Страна")));
            countriesPage();
            showRestartBar();
            return;
        }
        if (settingsGroup == FLAGS_PAGE) {
            column.addView(title(Text.DEV_FLAGS));
            flagsPage();
            showRestartBar();
            return;
        }
        // a shelf with one page opens on it straight away
        if (settingsGroup != 0 && settingsPage == null && searchQuery.length() == 0) {
            java.util.List<Shelf> pages = shelvesOf(settingsGroup);
            if (pages.size() == 1) settingsPage = pages.get(0).id;
        }
        Shelf open = shelf(settingsPage);
        if (open != null && open.group != settingsGroup) { settingsPage = null; open = null; }
        if (!homeHero) column.addView(title(settingsGroup == 0 ? (Version.LITE ? "KitsuneT Lite" : "KitsuneT") : open != null ? open.title : groupName(settingsGroup)));
        // 2.3.1: the birthday letter, a gold note under the title that opens the invitation
        if (!homeHero && settingsGroup == 0 && searchQuery.length() == 0) {
            View letter = Party.letter(this, null);
            if (letter != null) column.addView(letter);
        }
        if(!homeHero && (settingsGroup==0 || searchQuery.length()>0) && !(Design.glass() && settingsGroup==0))column.addView(searchBox());
        if (open != null && open.note.length() > 0) { View lead = lead(open.note); lead.setTag(LEAD, Boolean.TRUE); column.addView(lead); }
        // a search builds every page as if to show it, reads them, and shows what it found instead
        final boolean searching = searchQuery.length() > 0;
        if (settingsGroup == 0 && !searching) {
            if (Badges.freeStillOpen() && !Mine.hasFree()) column.addView(freeBanner());
            
            // the admin panel, at the very top of the main page for the account allowed to use it
            if (FoxAdmin.allowed()) column.addView(wrap(actionRow("verified_user", Local.of("Админка KitsuneT"),
                    Local.of("Выдать или забрать значки, журнал, токен GitHub"), () -> FoxAdmin.open(this))));
            column.addView(groupNavigation());
            column.addView(wrap(actionRow("info",Local.of("Обучение"),null,() -> Tutorial.show(this))));
            LinearLayout performance = card();
            View row = liveToggleRow("speed", Local.of("Режим производительности"), DevicePerformance.light(),
                    on -> { DevicePerformance.setLight(on); rebuild(); });
            performance.addView(row);
            if (row instanceof LinearLayout) info((LinearLayout) row, Local.of("Облегчает мод для слабых телефонов. Стекло и Fluent рисуются без живого размытия, градиент Вайс-Сити становится ровным цветом, выключаются вращение аватарок, размытие движения и анимации интерфейса, а Ambient и поиск рекламы по звуку по умолчанию выключены.\n\nНа телефонах, которые умеют только 32 бита, режим включён сам, но его можно выключить. Часть изменений применится после перезапуска."));
            column.addView(wrap(performance));
            column.addView(versions());
            showRestartBar();
            // the pages are built while this one is looked at, so the first one opened comes at once
            if (built == null) column.postDelayed(this::prebuild, 1500);
            return;
        }

        final int contentStart = column.getChildCount();
        if (built != null) {
            for (View page : built) {
                if (page.getParent() instanceof ViewGroup) ((ViewGroup) page.getParent()).removeView(page);
                if (page.getParent() == null) column.addView(page);
            }
        } else {
            sectionTargets.clear();settingTargets.clear();
            disclosureBodies.clear();disclosureArrows.clear();
            buildContent();
            built = new java.util.ArrayList<>();
            for (int i = contentStart; i < column.getChildCount(); i++) built.add(column.getChildAt(i));
        }

        if (searching) {
            java.util.List<Found> index = harvest(contentStart);
            while (column.getChildCount() > contentStart) column.removeViewAt(contentStart);
            searchResults(index);
            if (Design.glass() && settingsGroup == 0) {
                column.addView(new View(this), new LinearLayout.LayoutParams(1, dp(90)));
                glassSearch();
            }
            return;
        }
        if (settingsGroup != 0 && open == null) showShelfOverview(contentStart);
        else filterGroup(contentStart);

        showRestartBar();
    }

    private void showShelfOverview(int contentStart) {
        java.util.Set<String> small = smallSections(contentStart);
        java.util.Set<String> inline = new java.util.HashSet<>();
        java.util.List<Shelf> subpages = new java.util.ArrayList<>();
        for (Shelf shelf : shelvesOf(settingsGroup)) {
            boolean allSmall = shelf.sections.length > 0;
            for (String section : shelf.sections) allSmall &= small.contains(section);
            if (allSmall) java.util.Collections.addAll(inline, shelf.sections);
            else subpages.add(shelf);
        }
        filterSections(contentStart, inline);
        if (!subpages.isEmpty()) column.addView(shelfGrid(subpages), contentStart);
        if (settingsGroup == 2 && !Version.LITE) {
            LinearLayout promo = card();
            promo.addView(giftRow());
            column.addView(wrap(promo), contentStart);
        }
        if (settingsGroup == 8 && !Version.LITE) {
            LinearLayout goodies = card();
            View row = toggleRow("redeem", Local.of("Подарки и китсу-коины"), Goodies.on(), on -> { Goodies.set(on); rebuild(); });
            goodies.addView(row);
            if (row instanceof LinearLayout) info((LinearLayout) row, Local.of("Вкладка подарков в профилях, магазин и маркет подарков, китсу-коины за задания и обмен значков на коины."));
            column.addView(wrap(goodies), contentStart);
        }
    }

    /**
     * Every page of the settings, one after another; filterGroup() then shows
     * the one that is open. Built once and kept in `built`: moving between
     * pages reuses it, and only a change of a setting (a plain rebuild())
     * builds it again.
     */
    private void buildContent() {
        column.addView(section(Text.APPEARANCE));
        column.addView(wrap(designPicker()));
        LinearLayout icons = card();
        icons.addView(iconCarousel());
        icons.addView(line());
        icons.addView(actionRow("wallpaper", Text.CUSTOM_ICON, null, () -> CustomIcon.pick(this)));
        column.addView(wrap(icons));

        // 2.3.0: the accent is part of the theme now -- a ready theme brings its own, "own colours" has an accent row,
        // and the wallpaper switch takes the accent from the wallpaper with the rest; a separate page left them apart

        column.addView(section(Text.MD3_TIKTOK));
        LinearLayout loading = card();
        final SettingsArt.Loader loader = new SettingsArt.Loader(this, skin, Loading.isEnabled());
        loading.addView(loader);
        loading.addView(liveToggleRow("palette", Design.frosted()?Text.LOADING_INDICATOR:Text.LOADING_SHAPES, Loading.isEnabled(),
                on -> { Loading.setEnabled(on); loader.set(on); }));
        loading.addView(quiet(Design.frosted()?Text.LOADING_STYLE_NOTE:Text.LOADING_NOTE));
        column.addView(wrap(loading));

        LinearLayout shapes = card();
        shapes.addView(avatarShapes());
        column.addView(wrap(shapes));

        loading = card();
        final SettingsArt.Phone md3Phone = phone("md3");
        loading.addView(md3Phone);
        loading.addView(toggleRow("tune", Text.NAV_CAPSULE, NavBar.isEnabled(), on -> {
            NavBar.setEnabled(on);
            md3Phone.capsule(on).settle();
        }));
        loading.addView(line());
        loading.addView(toggleRow("tune", Design.caption(Text.MD3_FEED), Md3.isOn(Md3.KEY_FEED), on -> Md3.set(Md3.KEY_FEED, on)));
        loading.addView(line());
        loading.addView(toggleRow("tune", Design.caption(Text.MD3_PROFILE), Md3.isOn(Md3.KEY_PROFILE), on -> Md3.set(Md3.KEY_PROFILE, on)));
        loading.addView(line());
        loading.addView(toggleRow("tune", Design.caption(Text.MD3_INBOX), Md3.isOn(Md3.KEY_INBOX), on -> Md3.set(Md3.KEY_INBOX, on)));
        loading.addView(line());
        loading.addView(toggleRow("chat_bubble", Design.caption(Text.DESIGN_COMMENTS), CommentStyle.enabled(), CommentStyle::set));
        loading.addView(line());
        // 2.4, from LotusTok: a chat in the shapes of Material 3 Expressive
        loading.addView(toggleRow("chat", Design.caption(CHAT_MD3), ChatM3.isEnabled(), ChatM3::setEnabled));
        column.addView(wrap(loading));

        column.addView(section(Text.THEME));
        LinearLayout theme = card();
        final SettingsPictures.Black black = new SettingsPictures.Black(this, skin, Themes.amoledChosen() && Themes.isDark());
        theme.addView(black);
        theme.addView(liveToggleRow("contrast", Text.AMOLED, Themes.amoledChosen() && Themes.isDark(), on -> {
            black.set(on && Themes.isDark());
            if (on && !Themes.isDark()) {
                Panel.with(this, skin, Text.AMOLED).text(Text.AMOLED_LIGHT).primary(Local.of("Понятно"), null).show();
                rebuildAfterSwitchAnimation();
                return;
            }
            Themes.setAmoled(on);
            markChanged();
            rebuildAfterSwitchAnimation();
        }));
        theme.addView(quiet(Themes.isDark() ? Text.AMOLED_NOTE : Text.AMOLED_LIGHT));
        theme.addView(line());
        if (Themes.available()) {
            // on, and wearing the phone's own colours: one switch for both,
            // because the other way to be on is to pick a preset below
            theme.addView(toggleRow("wallpaper", Text.THEME_MATERIAL,
                    Themes.isEnabled() && Themes.isMaterial(), on -> {
                        Themes.setMaterial(on);
                        Themes.setEnabled(on);
                        markChanged();
                        rebuildAfterSwitchAnimation();
                    }));
            theme.addView(quiet(Text.THEME_NOTE));
            if (Themes.isEnabled() && Themes.isMaterial()) theme.addView(seedPicker());
        } else {
            theme.addView(quiet(Text.THEME_OLD));
        }
        theme.addView(line());
        theme.addView(actionRow("palette", Text.THEME_PRESETS + NewChip.MARK, Text.THEME_PRESETS_NOTE,
                this::chooseThemePreset));
        theme.addView(line());
        theme.addView(themeColoursHead());
        if (themeColoursOpen) {
            theme.addView(line());
            for (String role : AppearanceColors.ROLES) {
                theme.addView(appearanceColourRow(role));
                theme.addView(line());
            }
        }
        column.addView(wrap(theme));

        column.addView(section(Text.FONT));
        LinearLayout fonts = card();
        fonts.addView(fontCarousels());
        column.addView(wrap(fonts));

        column.addView(section(FRAMES));
        column.addView(wrap(framesCard()));

        column.addView(section(Text.GRADIENT));
        column.addView(wrap(gradientCard()));

        column.addView(section(NICK_FONT));
        column.addView(fontsCard());

        column.addView(section(Text.BADGES));
        column.addView(badgeTabs());
        if (badgesTab == 1) {
            badgesToGet();
        } else {
            LinearLayout badges = card();
            final SettingsPictures.Badged badged = new SettingsPictures.Badged(this, skin, Badges.isEnabled());
            badges.addView(badged);
            badges.addView(toggleRow("favorite_border", Text.BADGES_ON, Badges.isEnabled(), on -> {
                Badges.setEnabled(on);
                badged.set(on);
            }));

            badges.addView(line());
            badges.addView(mineHead());
            if (mineOpen) badges.addView(appear(mineRows()));
            if (AdminPanel.owner()) {
                // the owner's alone: which phones may use the admin inside TikTok
                badges.addView(line());
                badges.addView(actionRow("fingerprint", Text.ADMIN_DEVICES, null, () -> AdminPanel.devices(this)));
            }
            column.addView(wrap(badges));
        }

        column.addView(section(Text.ACCOUNT));
        LinearLayout account = card();
        account.addView(idRow(Text.ACCOUNT_ID, Account.id()));
        account.addView(line());
        account.addView(idRow(Text.ACCOUNT_SEC_ID, Account.secId()));
        column.addView(wrap(account));

        column.addView(section(Text.PROFILE_VIEW));
        LinearLayout look = card();
        final SettingsPictures.Layout layout = new SettingsPictures.Layout(this, skin, Flags.isOn(Flags.KEY_NEW_PROFILE));
        look.addView(layout);
        look.addView(toggleRow("view_compact", Text.NEW_PROFILE, Flags.isOn(Flags.KEY_NEW_PROFILE), on -> {
            Flags.set(Flags.KEY_NEW_PROFILE, on);
            layout.set(on);
        }));
        look.addView(quiet(Text.NEW_PROFILE_NOTE));
        column.addView(wrap(look));

        column.addView(section(Text.REGION));
        LinearLayout head = card();
        head.addView(switchRow());
        column.addView(wrap(head));

        column.addView(section(Text.COUNTRY));
        LinearLayout countries = card();
        countries.addView(countryHead());
        column.addView(wrap(countries));

        column.addView(section(Text.FEED));
        LinearLayout feed = card();
        feed.addView(liveToggleRow("fullscreen", Local.of("Без шторки сверху"), Fullscreen.on(), Fullscreen::set));
        feed.addView(line());
        // the feed as a strip of cards: what is hidden folds out of it
        final SettingsPictures.Feed strip = new SettingsPictures.Feed(this, skin)
                .hide(SettingsPictures.Feed.AD, Feed.isEnabled())
                .hide(SettingsPictures.Feed.LIVE, Feed.hides(Feed.KEY_LIVE))
                .hide(SettingsPictures.Feed.PHOTO, Feed.hides(Feed.KEY_PHOTOS))
                .hide(SettingsPictures.Feed.STORY, Feed.hides(Feed.KEY_STORIES));
        feed.addView(strip);
        feed.addView(actionRow("edit", Local.of("Слова рекламы"), Local.of("Свои слова и встроенный список"), this::editAdWords));
        feed.addView(line());
        feed.addView(actionRow("swap_vert", Local.of("Эффект прокрутки"), FeedScroll.name(), () ->
                new ModDialog.Builder(this).setSingleChoiceItems(localised(FeedScroll.NAMES), FeedScroll.effect(), (d, i) -> { FeedScroll.set(i); d.dismiss(); rebuild(); }).show()));
        if (FeedScroll.effect() != FeedScroll.NONE || FeedScroll.blur())
            feed.addView(slider("tune", Local.of("Сила эффекта"), FeedScroll.strength(), 100, 0, "%", FeedScroll::setStrength));
        feed.addView(liveToggleRow("animation", Local.of("Глубина при прокрутке"), FeedScroll.depth(), on -> { FeedScroll.setDepth(on); rebuild(); }));
        feed.addView(line());
        feed.addView(toggleRow("visibility_off", Text.HIDE_LIVE, Feed.hides(Feed.KEY_LIVE), on -> {
            Feed.setHides(Feed.KEY_LIVE, on);
            strip.hide(SettingsPictures.Feed.LIVE, on).settle();
        }));
        feed.addView(line());
        feed.addView(toggleRow("image", Text.HIDE_PHOTOS, Feed.hides(Feed.KEY_PHOTOS), on -> {
            Feed.setHides(Feed.KEY_PHOTOS, on);
            strip.hide(SettingsPictures.Feed.PHOTO, on).settle();
        }));
        feed.addView(line());
        feed.addView(liveToggleRow("mic",Local.of("Голосовые команды"),HandsFree.voiceAllowed(),on->HandsFree.setVoice(this,on,this::rebuildAfterSwitchAnimation)));
        feed.addView(liveToggleRow("visibility",Local.of("Жесты головой"),false,on->{
            if(on){Panel why=Panel.with(this,skin,Local.of("Жесты головой"));why.text(HandsFree.headGesturesWhy());why.quiet(Text.CLOSE,null);why.show();rebuildAfterSwitchAnimation();}
        }));
        feed.addView(actionRow("group",Local.of("Совместный просмотр"),Local.of("Комната до 4 человек: одно видео, реакции"),()->Rooms.choose(this)));
        feed.addView(actionRow("bookmark",Local.of("Мои клипы"),Local.of("Сохранённые моменты видео и коды от друзей"),()->Clips.list(this)));
        feed.addView(actionRow("play_circle",Local.of("Радио"),Local.of("Автолистание, звук в фоне, таймер сна"),()->Radio.choose(this)));
        feed.addView(liveToggleRow("visibility_off",Text.HIDE_STORIES,Feed.hides(Feed.KEY_STORIES),on->{
            Feed.setHides(Feed.KEY_STORIES,on);
            strip.hide(SettingsPictures.Feed.STORY, on).settle();
        }));
        feed.addView(line());
        feed.addView(actionRow("tag", Local.of("Формат чисел"), NumberStyle.names()[NumberStyle.style()],
                this::chooseNumberStyle));
        feed.addView(line());
        feed.addView(liveToggleRow("favorite_border", Local.of("Кнопка «Не интересно»"), Dislike.on(), Dislike::set));
        feed.addView(line());
        feed.addView(liveToggleRow("history", Local.of("Продолжать с места остановки"), VideoResume.on(), VideoResume::set));
        feed.addView(line());
        feed.addView(toggleRow("library_music", Local.of("Вкладка «Музыка»"), MusicTab.on(), MusicTab::set));

        column.addView(wrap(feed));

        column.addView(section(PLAY_QUALITY));
        LinearLayout quality = card();
        quality.addView(actionRow("hd", PLAY_QUALITY, Local.of(Playback.QUALITIES[Playback.quality()]), () ->
                new ModDialog.Builder(this).setSingleChoiceItems(localised(Playback.QUALITIES), Playback.quality(), (dialog, index) -> { Playback.setQuality(index); dialog.dismiss(); rebuild(); }).show()));
        quality.addView(line());
        quality.addView(liveToggleRow("sd", Local.of("H.264 для слабых телефонов"), Playback.h264(), Playback::setH264));
        column.addView(wrap(quality));


        column.addView(section(Text.SIMPLE_FEED));
        LinearLayout simpler = card();
        final SettingsArt.Phone simpleArt = phone("simple").simple(SimpleFeed.isOn());
        simpler.addView(simpleArt);
        simpler.addView(liveToggleRow("view_compact", Text.SIMPLE_FEED, SimpleFeed.isOn(), on -> {
            SimpleFeed.set(this, on);
            simpleArt.simple(on).settle();
        }));
        simpler.addView(quiet(Text.SIMPLE_FEED_NOTE));
        column.addView(wrap(simpler));

        column.addView(section(Text.DATE_FILTER));
        LinearLayout dates = card();
        final SettingsPictures.Ages ages = new SettingsPictures.Ages(this, skin, FeedDates.hours());
        dates.addView(ages);
        LinearLayout datesHead = row();
        datesHead.addView(icon("schedule"));
        datesHead.addView(label(Text.DATE_FILTER), grow());
        final TextView datesNow = detail(FeedDates.describe(FeedDates.hours()));
        datesNow.setTextColor(skin.text);
        datesHead.addView(datesNow);
        dates.addView(sized(datesHead, 52));
        String[] limits = new String[FeedDates.HOURS.length];
        int limitAt = 0;
        for (int i = 0; i < limits.length; i++) {
            limits[i] = FeedDates.describe(FeedDates.HOURS[i]);
            if (FeedDates.HOURS[i] == FeedDates.hours()) limitAt = i;
        }
        dates.addView(chips(limits, limitAt, index -> {
            FeedDates.setHours(FeedDates.HOURS[index]);
            datesNow.setText(FeedDates.describe(FeedDates.HOURS[index]));
            ages.set(FeedDates.HOURS[index]);
        }));
        dates.addView(caption(Text.DATE_FILTER_NOTE));
        column.addView(wrap(dates));


        column.addView(section(Text.VIDEO));
        LinearLayout video = card();
        // a finger on the edge of a video: the speed while held, and swiped down to keep it
        final SettingsPictures.Speed speedArt = new SettingsPictures.Speed(this, skin, PlayerTools.speed(),
                Flags.isOn(Flags.KEY_SPEED_LOCK));
        video.addView(speedArt);
        LinearLayout speedHead = row();
        speedHead.addView(icon("speed"));
        speedHead.addView(label(Text.PLAYER_SPEED), grow());
        final TextView speedNow = detail(PlayerTools.speed() + "\u00D7");
        speedNow.setTextColor(skin.text);
        speedHead.addView(speedNow);
        video.addView(sized(speedHead, 52));
        final float[] speeds = {1f, 1.5f, 2f, 3f};
        int speedAt = 4;
        for (int i = 0; i < speeds.length; i++) if (Math.abs(PlayerTools.speed() - speeds[i]) < 0.01f) speedAt = i;
        video.addView(segmented(new String[] {"1\u00D7", "1.5\u00D7", "2\u00D7", "3\u00D7", "\u2026"}, speedAt, index -> {
            if (index == 4) { PlayerTools.choose(this, this::rebuild); return; }
            PlayerTools.setSpeed(speeds[index]);
            speedNow.setText(speeds[index] + "\u00D7");
            speedArt.set(speeds[index], Flags.isOn(Flags.KEY_SPEED_LOCK));
        }));
        video.addView(toggleRow("lock", Text.SPEED_LOCK, Flags.isOn(Flags.KEY_SPEED_LOCK), on -> {
            Flags.set(Flags.KEY_SPEED_LOCK, on);
            speedArt.set(PlayerTools.speed(), on);
        }));

        column.addView(wrap(video));

        // 2.4: the bars round a video glow in its colours, as on YouTube
        column.addView(section(AMBIENT));
        LinearLayout ambient = card();
        ambient.addView(liveToggleRow("gradient", Local.of("Режим Ambient"), Ambient.on(), Ambient::set));
        ambient.addView(caption(Local.of("Полосы вокруг видео светятся его же цветами, как в YouTube.")));
        column.addView(wrap(ambient));

        column.addView(section(BEAT));
        LinearLayout beat = card();
        beat.addView(liveToggleRow("vibration", BEAT, BeatHaptics.on(), this::setBeat));
        if (BeatHaptics.on()) {
            beat.addView(actionRow("music_note", Local.of("Вибрировать на"), Local.of(BeatHaptics.MODES[BeatHaptics.mode()]), () ->
                    new ModDialog.Builder(this).setSingleChoiceItems(localised(BeatHaptics.MODES), BeatHaptics.mode(), (dialog, index) -> { BeatHaptics.setMode(index); dialog.dismiss(); rebuild(); }).show()));
            beat.addView(actionRow("tune", Local.of("Сила вибрации"), Local.of(BeatHaptics.POWERS[BeatHaptics.power()]), () ->
                    new ModDialog.Builder(this).setSingleChoiceItems(localised(BeatHaptics.POWERS), BeatHaptics.power(), (dialog, index) -> { BeatHaptics.setPower(index); dialog.dismiss(); rebuild(); }).show()));
        }
        column.addView(wrap(beat));

        column.addView(section(Text.FPS));
        LinearLayout fps = card();
        // a ball drawn as often as the chosen rate, beside TikTok's sixty, and the rates in one row
        final SettingsPictures.Fps fpsArt = new SettingsPictures.Fps(this, skin, Rate.name());
        fps.addView(fpsArt);
        String rate = Rate.name();
        String[] rates = new String[Rate.CHOICES.length];
        int rateAt = 0;
        for (int i = 0; i < Rate.CHOICES.length; i++) {
            rates[i] = Rate.CHOICES[i].length() == 0 ? Text.FPS_AUTO : Rate.CHOICES[i];
            if (Rate.CHOICES[i].equals(rate)) rateAt = i;
        }
        fps.addView(segmented(rates, rateAt, index -> {
            Rate.choose(Rate.CHOICES[index]);
            fpsArt.set(Rate.CHOICES[index]);
            markChanged();
        }));
        fps.addView(quiet(Text.FPS_ABOUT));
        if (!Rate.reachable(this)) fps.addView(quiet(Text.FPS_UNSUPPORTED));
        column.addView(wrap(fps));

        // copying part of a comment and links in comments are simply on: whoever doesn't want them doesn't use them
        column.addView(section(MOTION));
        LinearLayout cues = card();
        cues.addView(liveToggleRow("animation", MOTION, MotionCues.enabled(), on -> MotionCues.setEnabled(this, on)));
        cues.addView(quiet(Local.of("Точки по краям экрана двигаются вместе с машиной, как на iPhone. Глазам становится понятно, что ты едешь, и меньше укачивает. Когда телефон не двигается, точки исчезают.")));
        column.addView(wrap(cues));

        column.addView(section(BURN));
        LinearLayout burn = card();
        // the phone shows what the switch and the slider do, as they are moved
        final SettingsArt.Phone burnArt = phone("burn").burn(Dim.isConfigured(), Dim.strength(), NavBar.isKept());
        burn.addView(burnArt);
        burn.addView(liveToggleRow("eye_open", Text.DIM, Dim.isConfigured(), on -> {
            Dim.setEnabled(on);
            burnArt.burn(on, Dim.strength(), NavBar.isKept()).settle();
            rebuildAfterSwitchAnimation();
        }));
        if (Dim.isConfigured()) {
            burn.addView(line());
            burn.addView(slider("contrast", Text.DIM_HOW, Dim.strength(), 100, 0, "%", value -> Dim.setStrength(value), false,
                    value -> burnArt.burn(true, value, NavBar.isKept()).settle()));
            burn.addView(line());
            burn.addView(toggleRow("visibility_off", Text.KEEP_BAR, NavBar.isKept(), on -> {
                NavBar.setKept(on);
                burnArt.burn(true, Dim.strength(), on).settle();
            }));
        }
        burn.addView(quiet(Local.of("Глаз в ленте включает и выключает приглушение. При каждом запуске TikTok оно выключено, пока не нажмёшь на глаз.")));
        column.addView(wrap(burn));

        column.addView(section(Text.DOWNLOADS));
        LinearLayout downloads = card();
        downloads.addView(liveToggleRow("download", Text.DOWNLOAD_WINDOW, VideoActions.windowOn(), VideoActions::setWindow));
        downloads.addView(quiet(Text.DOWNLOAD_WINDOW_NOTE));
        downloads.addView(line());
        LinearLayout qualityHead = row();
        qualityHead.addView(icon("image"));
        qualityHead.addView(label(Text.FRAME_QUALITY), grow());
        downloads.addView(sized(qualityHead, 52));
        final int[] qualities = {480, 720, 1080};
        int qualityAt = FrameCapture.quality() == 480 ? 0 : FrameCapture.quality() == 1080 ? 2 : 1;
        downloads.addView(segmented(new String[] {"480p", "720p", "1080p"}, qualityAt, index ->
                AccountAppearance.prefs(this).edit().putInt(FrameCapture.KEY, qualities[index]).apply()));
        final SettingsPictures.Watermark mark = new SettingsPictures.Watermark(this, skin, Download.isEnabled());
        downloads.addView(mark, 0);
        downloads.addView(toggleRow("image", Text.NO_WATERMARK, Download.isEnabled(), on -> {
            Download.setEnabled(on);
            mark.set(on);
        }));
        downloads.addView(line());
        downloads.addView(toggleRow("download", Text.DOWNLOAD_ALWAYS, Download.isAlways(),
                Download::setAlways));
        downloads.addView(line());
        downloads.addView(toggleRow("place", Text.SAVE_AVATARS_ON, Avatars.isEnabled(),
                Avatars::setEnabled));
        downloads.addView(line());
        downloads.addView(toggleRow("star", Text.SAVE_STICKERS_ON, Stickers.isEnabled(),
                Stickers::setEnabled));
        column.addView(wrap(downloads));

        column.addView(section(Text.BACKUP));
        LinearLayout backup = card();
        backup.addView(actionRow("upload", Text.BACKUP_EXPORT, Text.BACKUP_EXPORT_NOTE,
                this::createBackup));
        backup.addView(line());
        backup.addView(actionRow("download", Text.BACKUP_IMPORT, Text.BACKUP_IMPORT_NOTE,
                this::pickBackup));
        backup.addView(line());
        backup.addView(actionRow("restore", Text.BACKUP_RESET, Text.BACKUP_RESET_NOTE,
                this::pickResetGroup));
        column.addView(wrap(backup));

        column.addView(section(Text.PLUGINS));
        LinearLayout plugins = card();
        View patchRow = liveToggleRow("update", Local.of("Заплатки"), Patches.on(), on -> Patches.set(this, on));
        if (patchRow instanceof LinearLayout) info((LinearLayout) patchRow, Local.of("Если в моде что-то сломалось, KitsuneT сам скачивает маленькое исправление и ставит его, без новой версии. Каждое исправление подписано ключом автора: подделанное мод не примет.\n\nЕсли выключить, исправления не скачиваются, а уже поставленные удаляются."));
        plugins.addView(patchRow);
        plugins.addView(line());
        plugins.addView(actionRow("add", Local.of("Добавить плагин"), null, this::showPluginAdd));
        plugins.addView(line());
        List<Plugins.Info> installed = Plugins.list();
        List<ScriptPlugins.Program> commands=ScriptPlugins.list(this);
        if(installed.isEmpty()&&commands.isEmpty())plugins.addView(quiet(Local.of("Пока нет установленных плагинов")));
        for(ScriptPlugins.Program program:commands){
            boolean enabled=getSharedPreferences(ScriptPlugins.STORE,0).getBoolean("on:"+program.id,false);
            plugins.addView(actionRow("extension",program.name,enabled?Local.of("Включён"):Local.of("Выключен"),()->ScriptPlugins.details(this,program,this::rebuild)));
        }
        for(Plugins.Info info:installed)plugins.addView(pluginRow(info));
        column.addView(wrap(plugins));

        column.addView(section(Text.STREAKS));
        LinearLayout streaks = card();
        final SettingsArt.Chat chat = new SettingsArt.Chat(this, skin);
        final String sent = Streaks.chosen();
        chat.state(Streaks.isEnabled(), sent.length() == 0 ? null : Streaks.thumbnail(this, sent, () -> {
            if (!chat.isAttachedToWindow()) return;
            chat.state(Streaks.isEnabled(), Streaks.thumbnail(this, sent));
        }));
        streaks.addView(chat);
        streaks.addView(betaRow("repeat", Text.STREAK_AUTO, Streaks.isEnabled(), on -> {
            Streaks.setEnabled(on);
            chat.state(on, sent.length() == 0 ? null : Streaks.thumbnail(this, sent)).settle();
        }));
        streaks.addView(line());
        // What the schedule is standing on, said plainly: an inexact alarm, a
        // battery saver or a muted notification channel each stop the send, and
        // none of them is visible anywhere else in the app.
        streaks.addView(actionRow("bug_report", Text.STREAK_HEALTH, StreakAlarm.status(this), () -> {
            StreakAlarm.permissions(this);
            Toast.makeText(this, StreakAlarm.status(this), Toast.LENGTH_LONG).show();
        }));
        streaks.addView(line());
        streaks.addView(actionRow("schedule", Local.of("Время отправки"),StreakSchedule.label(),()->StreakSchedule.choose(this,this::rebuild)));
        streaks.addView(stickerHead());
        if (streakOpen) {
            streaks.addView(line());
            streaks.addView(appear(stickerChoices()));
        }
        streaks.addView(line());
        streaks.addView(actionRow("play_circle", Text.STREAK_ALL, Text.STREAK_ALL_NOTE,
                () -> Popup.ask(this, Text.STREAK_ALL, Text.STREAK_ALL_ASK,
                        Text.STREAK_ALL_SEND, () -> Streaks.sendAll(this),
                        Text.CANCEL, null, null, null)));
        column.addView(wrap(streaks));

        column.addView(section(Text.NOTIFICATIONS));
        LinearLayout notifications=card();
        // three notifications as the phone shows them: the kinds turned off are struck out
        final SettingsPictures.Notices notices = new SettingsPictures.Notices(this, skin)
                .set(0, ModNotifications.option(0)).set(1, ModNotifications.option(1)).set(2, ModNotifications.option(2));
        notifications.addView(notices);
        notifications.addView(liveToggleRow("chat",Text.NOTIFY_MESSAGES,ModNotifications.option(0),on->{ModNotifications.set(ModNotifications.MESSAGES,on);notices.set(0,on).settle();if(!on)rebuildAfterSwitchAnimation();}));
        notifications.addView(liveToggleRow("notifications",Text.NOTIFY_PROMOS,ModNotifications.option(1),on->{ModNotifications.set(ModNotifications.PROMOS,on);notices.set(1,on).settle();if(!on)rebuildAfterSwitchAnimation();}));
        notifications.addView(liveToggleRow("notifications",Text.NOTIFY_OTHER,ModNotifications.option(2),on->{ModNotifications.set(ModNotifications.OTHER,on);notices.set(2,on).settle();if(!on)rebuildAfterSwitchAnimation();}));
        notifications.addView(liveToggleRow("notifications_off",Text.NOTIFY_NO_PROMPTS,ModNotifications.noPrompts(),on->{AccountAppearance.prefs(this).edit().putBoolean(ModNotifications.NO_PROMPTS,on).apply();ModNotifications.reload();}));
        notifications.addView(actionRow("settings",Text.NOTIFY_SETTINGS,null,()->ModNotifications.settings(this)));
        column.addView(wrap(notifications));

        column.addView(section(DELETED));
        LinearLayout deleted = card();
        final DeletedPreview preview = new DeletedPreview(this, skin);
        deleted.addView(preview);
        deleted.addView(liveToggleRow("block", Local.of("Сохранять удалённые"), Recalled.enabled(), on -> {
            Recalled.setEnabled(on);
            preview.set(on, Recalled.alphaPercent());
        }));
        deleted.addView(line());
        deleted.addView(slider("visibility_off", Local.of("Видимость удалённого"), Recalled.alphaPercent() - 20, 80, 20, "%",
                v -> Recalled.setAlphaPercent(v + 20), false, v -> preview.set(Recalled.enabled(), v + 20)));
        deleted.addView(line());
        deleted.addView(actionRow("article", Local.of("Журнал удалённых"), Integer.toString(Recalled.journal().size()), this::deletedJournal));
        deleted.addView(quiet(Local.of("Удалённое собеседником остаётся в чате с пометкой и попадает в журнал. Хранится только на этом телефоне.")));
        column.addView(wrap(deleted));
        column.addView(section(ENTRY_PROTECTION));
        LinearLayout protection = card();
        protection.addView(liveToggleRow("lock", Local.of("Защита входа в TikTok"), AppLock.app(), on -> {
            if (!AppLock.set(this, AppLock.APP, on)) rebuild();
        }));
        protection.addView(line());
        protection.addView(liveToggleRow("chat", Local.of("Защита переписок"), AppLock.chats(), on -> {
            if (!AppLock.set(this, AppLock.CHATS, on)) rebuild();
        }));
        protection.addView(line());
        protection.addView(actionRow("fingerprint", Local.of("Способ разблокировки"),
                Local.of(AppLock.METHODS[AppLock.method()]), this::chooseAppLockMethod));
        if (AppLock.usesPin()) {
            protection.addView(line());
            protection.addView(actionRow("key", Local.of("Сменить код"), null,
                    () -> AppLock.choosePin(this, this::rebuild)));
        }
        column.addView(wrap(protection));

        column.addView(section(Text.CHANNEL));
        column.addView(channelBanner());

        column.addView(section(Text.UPDATE));
        LinearLayout updates = card();
        updates.addView(actionRow("download", Text.UPDATE_CHECK,
                Updater.newer() ? Text.UPDATE_THERE_IS + " " + Updater.latest() : null,
                () -> Updater.check(this, true)));
        updates.addView(line());
        if (Updater.storeInstalled(this)) {
            updates.addView(actionRow("extension", Text.UPDATE_OPEN_STORE, Text.UPDATE_IN_STORE, () -> Updater.openStore(this)));
            updates.addView(line());
        }
        updates.addView(actionRow("download", Text.UPDATE_DOWNLOAD_STORE,
                Updater.storeInstalled(this) ? null : Text.UPDATE_IN_STORE, () -> Updater.downloadStore(this)));
        updates.addView(line());
        updates.addView(toggleRow("info", Text.UPDATE_REMIND, Updater.remind(this),
                on -> Updater.setRemind(this, on)));
        if (Updater.waiting(this)) {
            updates.addView(line());
            updates.addView(actionRow("extension", Text.UPDATE_INSTALL, null,
                    () -> Updater.install(this)));
        }
        column.addView(wrap(updates));

        column.addView(section(Text.LINKS));
        LinearLayout links = card();
        links.addView(linkRow("extension", Text.SOURCE, "siggmaez/KitsuneT", GIT));
        column.addView(wrap(links));

        column.addView(section(Text.DIAGNOSTICS));
        LinearLayout diagnostics = card();
        diagnostics.addView(liveToggleRow("bug_report", Local.of("Отчёты о сбоях"),CrashReports.enabled(this),on->CrashReports.set(this,on)));
        diagnostics.addView(quiet(Local.of("Технический стек сбоя, без сообщений и аккаунта.")));
        diagnostics.addView(quiet(Diagnostics.report()));
        diagnostics.addView(line());
        diagnostics.addView(liveToggleRow("timeline", Local.of("Записывать подвисания"), Lag.wanted(), on -> Lag.setWanted(on)));
        diagnostics.addView(quiet(Local.of("Нужно, только если присылаешь отчёт о лагах. Пока включено, немного тратит батарею.")));
        diagnostics.addView(line());
        diagnostics.addView(actionRow("article", Text.COPY_DIAGNOSTICS, null,
                () -> copy("KitsuneT diagnostics", DevMode.isOn()
                        ? Diagnostics.fullReport() : Diagnostics.report())));
        column.addView(wrap(diagnostics));

        column.addView(section(Text.DIARY));
        LinearLayout diary = card();
        diary.addView(diaryHead());
        if (diaryOpen) {
            diary.addView(line());
            diary.addView(appear(diaryLines()));
        }
        if (DevMode.isOn()) addDeveloperRows(diary);
        column.addView(wrap(diary));

        column.addView(section(Text.THANKS));
        donateAnchor = wrap(actionRow("favorite_border", Text.THANKS, Text.PAGE_THANKS_NOTE, this::showThanks));
        column.addView(donateAnchor);

        if (Party.open()) {
            column.addView(section(PARTY_GAME));
            LinearLayout party = card();
            party.addView(actionRow("play_arrow", Local.of("Играть"), PARTY_NOTE, () -> Party.play(this)));
            column.addView(wrap(party));
        }

        column.addView(section(Text.FUN_SCREAMERS));
        LinearLayout screamers = card();
        screamers.addView(new SettingsPictures.Scream(this, skin));
        screamers.addView(liveToggleRow("animation", Text.FUN_SCREAMERS, Screamer.isOn(this),
                on -> Screamer.set(this, on)));
        screamers.addView(quiet(Text.SCREAMERS_NOTE));
        screamers.addView(line());
        screamers.addView(liveToggleRow("volume_up", Text.SCREAMER_SOUND, Screamer.loud(this),
                on -> Screamer.setLoud(this, on)));
        screamers.addView(line());
        screamers.addView(actionRow("play_arrow", Text.SCREAMER_NOW, null, () -> Screamer.now(this)));
        column.addView(wrap(screamers));

        column.addView(section(Text.FUN_RUBBLE));
        LinearLayout rubble = card();
        rubble.addView(new SettingsPictures.Fall(this, skin));
        rubble.addView(liveToggleRow("open_with", Text.FUN_RUBBLE, Rubble.on(), on -> { if (on) Rubble.arm(this); else Rubble.stop(); }));
        rubble.addView(quiet(Text.RUBBLE_NOTE));
        column.addView(wrap(rubble));

        column.addView(section(Text.FUN_TILCAYO_RUN));
        LinearLayout runway = card();
        runway.addView(new TilcayoRun.Runway(this, false),
                new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(130)));
        runway.addView(liveToggleRow("animation", Text.FUN_TILCAYO_RUN, TilcayoRun.isOn(this), on -> TilcayoRun.set(this, on)));
        runway.addView(quiet(Text.TILCAYO_RUN_NOTE));
        runway.addView(line());
        runway.addView(labeled(Text.TILCAYO_SKINS, tilcayoSkins()));
        column.addView(wrap(runway));

        column.addView(section(Text.FUN_AVARIYKA));
        LinearLayout avariyka = card();
        avariyka.addView(new SettingsPictures.Emergency(this, skin));
        avariyka.addView(liveToggleRow("notifications", Text.FUN_AVARIYKA, Avariyka.isOn(this), on -> Avariyka.set(this, on)));
        avariyka.addView(quiet(Text.AVARIYKA_NOTE));
        column.addView(wrap(avariyka));

        column.addView(section(Text.FUN_LAG));
        LinearLayout lag = card();
        lag.addView(liveToggleRow("bug_report", Text.FUN_LAG, FakeLag.isOn(this), on -> FakeLag.set(this, on)));
        lag.addView(quiet(Text.LAG_NOTE));
        column.addView(wrap(lag));

        column.addView(section(Text.FUN_SLOP));
        LinearLayout slop = card();
        slop.addView(MaterialSlop.spare(liveToggleRow("palette", Text.FUN_SLOP, MaterialSlop.on(), on -> MaterialSlop.set(this, on))));
        column.addView(wrap(slop));

        // 2.4: TikTok without the For You feed, and without its button
        column.addView(section(NO_FEED));
        LinearLayout noFeed = card();
        noFeed.addView(liveToggleRow("visibility_off", NO_FEED, NoFeed.on(), NoFeed::set));
        noFeed.addView(quiet(Local.of("Пропадают лента «Для вас» и кнопка «Главная» внизу. TikTok открывается на соседней вкладке. Выключите, и всё вернётся.")));
        column.addView(wrap(noFeed));

        column.addView(section(Text.FUN_CAT));
        column.addView(fatCat());

        // from LotusTok (@saintcursed), with the ghost and long comments from the TT Extras plugin
        // the interface editor is held back until it is reliable: built, not shown
        if (EDITOR_READY) column.addView(section(EDITOR));
        LinearLayout editor = card();
        editor.addView(new NewPictures.Editor(this, skin));
        editor.addView(actionRow("tune", Local.of("Открыть редактор"), Local.of("Нажми на что угодно в TikTok, чтобы спрятать, сдвинуть или перекрасить"), () -> {
            ViewEditor.begin();
            Toast.makeText(this, Local.of("Откройте нужный экран TikTok"), Toast.LENGTH_LONG).show();
            finish();
        }));
        editor.addView(line());
        editor.addView(actionRow("block", Local.of("Сбросить все правки"), Integer.toString(ViewEditor.count()), () -> {
            ViewEditor.resetAll();
            rebuild();
        }));
        editor.addView(line());
        editor.addView(actionRow("upload", Local.of("Экспорт .ktlayout"), Local.of("Все правки одним файлом"), this::saveLayout));
        editor.addView(actionRow("download", Local.of("Импорт .ktlayout"), Local.of("Заменит текущие правки"), this::pickLayout));
        editor.addView(actionRow("star", Local.of("Пресеты"), Integer.toString(ViewEditor.presets().size()), this::layoutPresets));
        editor.addView(quiet(Local.of("Правки меняют настоящий интерфейс TikTok: элемент сдвигается, масштабируется, "
                + "поворачивается и прячется без перестройки экрана. Ширина, высота, отступы и анимации пока не меняются: "
                + "TikTok строит их сам, и вмешательство ломает раскладку.")));
        if (EDITOR_READY) column.addView(wrap(editor));

        column.addView(section(TYPING));
        LinearLayout typing = card();
        typing.addView(liveToggleRow("edit", Local.of("Анимация набора текста"), TypingAnim.on(TypingAnim.ON),
                on -> {
                    TextAnim.set(on);
                    rebuildAfterSwitchAnimation();
                }));
        typing.addView(quiet(Local.of("Буквы появляются с размытием, курсор плывёт, стёртое рассыпается. Анимация от @mihailkotovski и @mishabotov.")));
        column.addView(wrap(typing));
        if (TypingAnim.on(TypingAnim.ON)) textAnimationCards();

        column.addView(section(CLEAN_LINKS));
        LinearLayout clean = card();
        clean.addView(toggleRow("link", Local.of("Ссылки без слежки"), ShareLinks.enabled(), on -> ShareLinks.setEnabled(on)));
        clean.addView(quiet(Local.of("«Копировать ссылку» даёт голый адрес видео: без метки, кто поделился, и без «ответь другу» у того, кто откроет.")));
        column.addView(wrap(clean));

        column.addView(section(FOX_BADGES));
        LinearLayout fox = card();
        int[] foxGot = FoxRules.nineProgress(FoxStore.owned(this), FoxBadge.CATALOG);
        String foxShown = FoxBadges.shownId(this);
        fox.addView(actionRow("verified", Local.of("Мои значки"),
                String.format(Locale.ROOT, Local.of("Девятихвостый: %d из %d"), foxGot[0], foxGot[1])
                        + (foxShown == null ? "" : " · " + FoxBadge.byId(foxShown).title),
                () -> FoxScreen.badges(this)));
        fox.addView(line());
        fox.addView(toggleRow("visibility_off", Local.of("Скрыть значок у ника"), FoxStore.hidden(this), on -> {
            FoxStore.setHidden(this, on);
            FoxBadges.republish(this);
        }));
        fox.addView(quiet(Local.of("Значок у ника видят все с модом. По умолчанию показывается самый редкий из полученных.")));
        column.addView(wrap(fox));

        column.addView(section(FOX_WRAPPED));
        LinearLayout wrapped = card();
        wrapped.addView(actionRow("flare", Local.of("Открыть итоги недели"), null, () -> FoxWrapped.show(this)));
        wrapped.addView(quiet(Local.of("Каждое воскресенье карточка появляется сама. Её можно отправить друзьям.")));
        column.addView(wrap(wrapped));

        column.addView(section(FOX_ANTI));
        LinearLayout anti = card();
        anti.addView(actionRow("swap_vert", AntiAlgo.active() ? Local.of("Включён") : Local.of("Включить"),
                AntiAlgo.active() ? AntiAlgo.remaining() : Local.of("15 минут, 1 час или до выключения"),
                () -> AntiAlgo.choose(this)));
        anti.addView(quiet(Local.of("Пока он включён, из ленты пропадает примерно каждое третье рекомендованное видео. "
                + "Кнопка есть и в меню видео.")));
        column.addView(wrap(anti));

        column.addView(section(FOX_RADAR));
        LinearLayout radar = card();
        radar.addView(actionRow("timeline", Local.of("Мои видео"), null, () -> FoxScreen.radar(this)));
        radar.addView(quiet(Local.of(FoxScreen.RADAR_NOTE)));
        column.addView(wrap(radar));

        column.addView(section(FOX_DATA));
        LinearLayout foxData = card();
        foxData.addView(toggleRow("lock", Local.of("Собирать статистику"), FoxStore.collecting(),
                on -> FoxStore.setCollecting(this, on)));
        foxData.addView(quiet(Local.of("Всё хранится только на этом телефоне: время начала сессий и длительность просмотра, "
                + "счётчики просмотров, лайков и сохранений за неделю, полученные значки и динамика просмотров ваших "
                + "собственных видео для радара. Чужие видео, тексты и данные других людей не хранятся.")));
        foxData.addView(quiet(Local.of("Голосовые команды: распознавание только на телефоне, звук и сказанное не сохраняются "
                + "и никуда не отправляются; KitsuneT выполняет только саму команду. Жесты головой не используют камеру: "
                + "эта функция недоступна. Клипы хранятся на телефоне; в Worker уходят только те, которыми вы делитесь "
                + "(id видео, секунды, подпись). В комнатах совместного просмотра на сервере только код, видео и позиция.")));
        foxData.addView(line());
        foxData.addView(actionRow("block", Local.of("Очистить всё"), Local.of("Статистика, радар и итоги недели"),
                () -> FoxScreen.clear(this)));
        column.addView(wrap(foxData));

        column.addView(section(MOTION_BLUR));
        LinearLayout blur = card();
        blur.addView(liveToggleRow("animation", MOTION_BLUR, MotionBlur.on(), on -> {
            MotionBlur.set(on);
            markChanged();
            rebuildAfterSwitchAnimation();
        }));
        blur.addView(quiet(android.os.Build.VERSION.SDK_INT >= 31
                ? Local.of("Всё, что листается, размывается по направлению движения: лента, профиль, чаты, комментарии. Видео после включения размывается со следующего запуска TikTok.")
                : Local.of("Нужен Android 12 или новее.")));
        if (MotionBlur.on()) blur.addView(slider("tune", Local.of("Сила"), MotionBlur.strength(), 100, 0, "%",
                value -> MotionBlur.setStrength(value)));
        column.addView(wrap(blur));



        column.addView(section(SPONSOR));
        LinearLayout sponsor = card();
        sponsor.addView(new NewPictures.Sponsor(this, skin));
        sponsor.addView(liveToggleRow("fast_forward", Local.of("Спонсор-блок"), SponsorBlock.enabled(), on -> {
            SponsorBlock.set(SponsorBlock.KEY_ON, on);
            rebuildAfterSwitchAnimation();
        }));
        sponsor.addView(quiet(Local.of("Куски, где автор что-то рекламирует, пропускаются сами, а вернуться можно кнопкой «Вернуть». Рекламу в роликах отмечает Нарезанный.")));
        if (SponsorBlock.enabled()) {
            sponsor.addView(line());
            sponsor.addView(liveToggleRow("fast_forward", Local.of("Пропускать рекламу"), SponsorBlock.skipOn(),
                    on -> SponsorBlock.set(SponsorBlock.KEY_SKIP, on)));
            sponsor.addView(quiet(Local.of("Выключи, если хочешь только видеть рекламу на шкале.")));
            sponsor.addView(line());
            sponsor.addView(liveToggleRow("volume_up", Local.of("Искать рекламу по звуку"), SponsorBlock.soundOn(), on -> {
                SponsorBlock.set(SponsorBlock.KEY_SOUND, on);
                rebuildAfterSwitchAnimation();
            }));
            sponsor.addView(quiet(Local.of("Одну и ту же рекламу вставляют во много роликов. Мод узнаёт её по звуку, даже если в этом ролике её никто не отмечал. Для этого он ещё раз скачивает лёгкую версию ролика.")));
            if (SponsorBlock.soundOn()) {
                sponsor.addView(line());
                sponsor.addView(liveToggleRow("public", Local.of("По звуку и на мобильном интернете"), SponsorBlock.mobileOn(),
                        on -> SponsorBlock.set(SponsorBlock.KEY_MOBILE, on)));
                sponsor.addView(quiet(Local.of("Без этого по звуку ищется только на Wi-Fi. Лёгкая версия ролика весит обычно от 1 до 3 МБ.")));
            }
            sponsor.addView(line());
            sponsor.addView(liveToggleRow("timeline", Local.of("Показывать рекламу красным на шкале"), SponsorBlock.marksOn(),
                    on -> SponsorBlock.set(SponsorBlock.KEY_MARKS, on)));
        }
        column.addView(wrap(sponsor));

        column.addView(section(REPOSTS));
        LinearLayout reposts = card();
        reposts.addView(new NewPictures.Reposts(this, skin));
        reposts.addView(actionRow("repeat", Local.of("Удалить все мои репосты"), Local.of("Все репосты пропадут из профиля"), () -> RepostPurge.begin(this)));
        column.addView(wrap(reposts));

        // 2.4, after SkyTok: TikTok's buttons spring, follow pops, rows ease in
        column.addView(section(UI_MOTION));
        LinearLayout motion = card();
        motion.addView(liveToggleRow("touch_app", Local.of("Пружинящие кнопки"), UiMotion.on(UiMotion.KEY_PRESS), on -> UiMotion.set(UiMotion.KEY_PRESS, on)));
        motion.addView(line());
        motion.addView(liveToggleRow("person_add", Local.of("«Подписаться» подпрыгивает"), UiMotion.on(UiMotion.KEY_FOLLOW), on -> UiMotion.set(UiMotion.KEY_FOLLOW, on)));
        motion.addView(line());
        motion.addView(liveToggleRow("view_compact", Local.of("Плавное появление комментариев и чатов"), UiMotion.on(UiMotion.KEY_LISTS), on -> UiMotion.set(UiMotion.KEY_LISTS, on)));
        motion.addView(line());
        motion.addView(actionRow("tune", Local.of("Сила"), Local.of(UiMotion.STRENGTHS[UiMotion.strength()]), () ->
                new ModDialog.Builder(this).setSingleChoiceItems(localised(UiMotion.STRENGTHS), UiMotion.strength(), (d, i) -> { UiMotion.setStrength(i); d.dismiss(); rebuild(); }).show()));
        motion.addView(caption(Local.of("Идея из SkyTok.")));
        column.addView(wrap(motion));

        column.addView(section(GHOST));
        LinearLayout ghost = card();
        final NewPictures.Ghosting ghostArt = new NewPictures.Ghosting(this, skin, Ghost.on(Ghost.KEY));
        ghost.addView(ghostArt);
        ghost.addView(liveToggleRow("visibility_off", Local.of("Режим призрака"), Ghost.on(Ghost.KEY), on -> {
            Ghost.set(Ghost.KEY, on);
            ghostArt.set(on);
            rebuildAfterSwitchAnimation();
        }));
        ghost.addView(quiet(Local.of("Никто не увидит, что ты в сети, читаешь или печатаешь, смотрел историю или профиль. «В сети» спрячется после перезапуска TikTok.")));
        if (Ghost.on(Ghost.KEY)) {
            String[][] parts = {
                    {Ghost.ONLINE, Local.of("Не показывать «в сети»")},
                    {Ghost.READ, Local.of("Не отправлять «прочитано»")},
                    {Ghost.TYPING, Local.of("Не отправлять «печатает»")},
                    {Ghost.STORIES, Local.of("Не отмечать просмотр историй")},
                    {Ghost.PROFILES, Local.of("Не отмечать посещение профилей")},
                    {Ghost.VIEWS, Local.of("Не отправлять просмотры видео")}};
            for (String[] part : parts) {
                final String key = part[0];
                ghost.addView(line());
                ghost.addView(liveToggleRow("eye_open", part[1], Ghost.on(key), on -> Ghost.set(key, on)));
            }
        }
        column.addView(wrap(ghost));


    }

    /**
     * Two messages from a fox: «Првт», deleted, behind a dashed edge with a small mark under it,
     * and «Привет» as it is. The deleted one follows the switch and the slider as they move.
     */
    private static final class DeletedPreview extends View {
        private final Skin skin;
        private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.Paint words = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF box = new android.graphics.RectF();
        private boolean on;
        private int percent;
        private android.graphics.Bitmap fox;

        DeletedPreview(Context context, Skin skin) {
            super(context);
            this.skin = skin;
            on = Recalled.enabled();
            percent = Recalled.alphaPercent();
            try {
                int id = context.getResources().getIdentifier("ic_launcher", "mipmap", context.getPackageName());
                android.graphics.drawable.Drawable d = id == 0 ? null : context.getDrawable(id);
                if (d != null) {
                    fox = android.graphics.Bitmap.createBitmap(96, 96, android.graphics.Bitmap.Config.ARGB_8888);
                    d.setBounds(0, 0, 96, 96);
                    d.draw(new android.graphics.Canvas(fox));
                }
            } catch (Throwable ignored) {
            }
            float d = getResources().getDisplayMetrics().density;
            setMinimumHeight(Math.round(158 * d));
            words.setTextSize(16 * d);
        }

        void set(boolean on, int percent) {
            this.on = on;
            this.percent = percent;
            invalidate();
        }

        @Override
        protected void onMeasure(int w, int h) {
            setMeasuredDimension(MeasureSpec.getSize(w), Math.round(158 * getResources().getDisplayMetrics().density));
        }

        private void bubble(android.graphics.Canvas canvas, float left, float top, String text, int fill, int ink, float alpha, boolean dashed) {
            float d = getResources().getDisplayMetrics().density;
            float w = words.measureText(text) + 32 * d, h = 42 * d;
            box.set(left, top, left + w, top + h);
            paint.setStyle(android.graphics.Paint.Style.FILL);
            paint.setPathEffect(null);
            paint.setColor(fill);
            paint.setAlpha(Math.round(255 * alpha));
            canvas.drawRoundRect(box, h / 2f, h / 2f, paint);
            if (dashed) {
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setStrokeWidth(1.5f * d);
                paint.setPathEffect(new android.graphics.DashPathEffect(new float[] {5 * d, 4 * d}, 0));
                paint.setColor(0xFFD7263D);
                paint.setAlpha(Math.round(200 * alpha));
                box.inset(d, d);
                canvas.drawRoundRect(box, h / 2f, h / 2f, paint);
                paint.setPathEffect(null);
                paint.setStyle(android.graphics.Paint.Style.FILL);
            }
            words.setColor(ink);
            words.setAlpha(Math.round(255 * alpha));
            android.graphics.Paint.FontMetrics m = words.getFontMetrics();
            canvas.drawText(text, left + 16 * d, top + h / 2f - (m.ascent + m.descent) / 2f, words);
        }

        @Override
        protected void onDraw(android.graphics.Canvas canvas) {
            float d = getResources().getDisplayMetrics().density;
            boolean dark = NavBar.bright(skin.card) < .5f;
            int fill = dark ? 0xFF34343A : 0xFFF0EEEC, ink = skin.text;
            float left = 64 * d;
            // the deleted one
            float a = on ? percent / 100f : 0.22f;
            bubble(canvas, left, 14 * d, on ? "Првт" : "сообщение удалено", fill, ink, a, on);
            if (on) {
                words.setTextSize(11.5f * d);
                words.setColor(0xFFD7263D);
                words.setAlpha(255);
                canvas.drawText("удалено · 08:31", left + 14 * d, 72 * d, words);
                words.setTextSize(16 * d);
            }
            // the one that stays
            bubble(canvas, left, 90 * d, "Привет", fill, ink, 1f, false);
            // the fox who wrote them
            float cx = 34 * d, cy = 111 * d, r = 17 * d;
            if (fox != null) {
                android.graphics.Path round = new android.graphics.Path();
                round.addCircle(cx, cy, r, android.graphics.Path.Direction.CW);
                int saved = canvas.save();
                canvas.clipPath(round);
                box.set(cx - r, cy - r, cx + r, cy + r);
                canvas.drawBitmap(fox, null, box, null);
                canvas.restoreToCount(saved);
            } else {
                paint.setColor(Accent.colour());
                canvas.drawCircle(cx, cy, r, paint);
            }
        }
    }

    /** Every message taken back, newest first, as AyuGram keeps them. */
    private void deletedJournal() {
        final Panel panel = Panel.with(this, skin, Local.of("Удалённые сообщения"));
        java.util.List<Recalled.Entry> gone = Recalled.journal();
        java.text.SimpleDateFormat when = new java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault());
        if (gone.isEmpty()) panel.text(Local.of("Пока ничего не удаляли. Как только собеседник удалит сообщение, оно появится здесь."));
        int shown = 0;
        for (final Recalled.Entry one : gone) {
            if (shown++ >= 200) break;
            String detail = (one.sent > 0 ? Local.of("отправлено ") + when.format(new java.util.Date(one.sent)) + " · " : "")
                    + Local.of("удалено ") + when.format(new java.util.Date(one.gone));
            String text = one.text.length() > 140 ? one.text.substring(0, 140) + "…" : one.text;
            panel.item("article", text.length() == 0 ? Local.of("[пусто]") : text, detail, () -> {
                android.content.ClipboardManager clip = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                if (clip != null) clip.setPrimaryClip(android.content.ClipData.newPlainText("kitsunet", one.text));
                Screen.say(Local.of("Текст скопирован"));
            });
        }
        if (!gone.isEmpty()) panel.danger("block", Local.of("Очистить журнал"), null, () -> {
            Recalled.clearJournal();
            rebuild();
        });
        panel.quiet(Text.CLOSE, null).show();
    }

    /** The fat tilcayo, as wide as the screen will have him. */
    private View fatCat() {
        final ImageView cat = new ImageView(this);
        cat.setAdjustViewBounds(true);
        cat.setScaleType(ImageView.ScaleType.FIT_CENTER);
        cat.setContentDescription(Text.FUN_CAT);
        GradientDrawable round = new GradientDrawable();
        round.setColor(skin.card);
        round.setCornerRadius(dp(28));
        cat.setBackground(round);
        cat.setClipToOutline(true);
        cat.setMinimumHeight(dp(160));
        if (fatCatPicture != null) {
            cat.setImageBitmap(fatCatPicture);
        } else {
            final Context app = getApplicationContext();
            Net.away("fat cat", () -> {
                try {
                    byte[] raw = Cats.fat(app);
                    if (raw == null) return;
                    final android.graphics.Bitmap picture =
                            android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length);
                    runOnUiThread(() -> {
                        fatCatPicture = picture;
                        if (picture != null && cat.isAttachedToWindow()) cat.setImageBitmap(picture);
                    });
                } catch (Throwable error) {
                    Diary.note("fat cat: " + error);
                }
            });
        }
        LinearLayout box = new LinearLayout(this);
        box.setPadding(edge(), 0, edge(), dp(6));
        box.addView(cat, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private static android.graphics.Bitmap fatCatPicture;

    /** A row that opens something, with a word or two beside its name saying what kind of thing it is. */
    private View chipRow(String picture, String title, String[] chips, final Runnable action) {
        LinearLayout row = row();
        row.addView(icon(picture));
        row.addView(label(title));
        LinearLayout marks = new LinearLayout(this);
        marks.setGravity(Gravity.CENTER_VERTICAL);
        for (String word : chips) {
            TextView chip = new TextView(this);
            chip.setText(word);
            chip.setTextColor(onAccent());
            chip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setPadding(dp(8), dp(3), dp(8), dp(3));
            GradientDrawable back = new GradientDrawable();
            back.setColor(Accent.colour());
            back.setCornerRadius(dp(12));
            chip.setBackground(back);
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            place.rightMargin = dp(6);
            marks.addView(chip, place);
        }
        row.addView(marks, grow());
        ImageView chevron = new ImageView(this);
        chevron.setImageDrawable(SettingsGlyph.make("chevron_right", skin.muted()));
        row.addView(chevron, new LinearLayout.LayoutParams(dp(24), dp(24)));
        row.setOnClickListener(v -> action.run());
        return sized(row, 56);
    }

    private void restoreScroll(final int scrollY) {
        Fonts.applyTree(root);
        if (page == null) return;
        requestedScrollY = Math.max(0, scrollY);
        if (scrollRestoreListener != null && page.getViewTreeObserver().isAlive()) {
            page.getViewTreeObserver().removeOnPreDrawListener(scrollRestoreListener);
            scrollRestoreListener = null;
        }
        if (requestedScrollY == 0) {
            page.scrollTo(0, 0);
            return;
        }
        // Restore before the next frame is drawn. A posted scroll runs after
        // the new list has briefly appeared at the top of the screen.
        scrollRestoreListener = new android.view.ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                page.getViewTreeObserver().removeOnPreDrawListener(this);
                scrollRestoreListener = null;
                page.scrollTo(0, requestedScrollY);
                return true;
            }
        };
        page.getViewTreeObserver().addOnPreDrawListener(scrollRestoreListener);
    }

    /**
     * The bar that says a restart is due, pinned to the foot of the screen.
     *
     * It sits in the root frame rather than in the column, so it stays put
     * while the page scrolls under it, and it is built again on every rebuild
     * because the accent it is painted with may be what just changed.
     */
    private void showRestartBar() {
        if (pending && restartBar == null) {
            restartBar = restartBar();
            FrameLayout.LayoutParams floating = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            floating.setMargins(dp(12), 0, dp(12), dp(12) + navigationBar());
            root.addView(restartBar, floating);
            Motion.rise(restartBar);
        }
        if (pending && restartBar instanceof LinearLayout) {
            LinearLayout bar = (LinearLayout)restartBar;
            styleRestartBar(bar);
            restartSymbol.colour(Accent.colour());
            restartWhy.setTextColor(skin.text);
            restartAction.setTextColor(onAccent());
            restartBackground.setColor(Accent.colour());
        }
        // Keep an existing bar in place: rebuilding rows must not replay its entrance.
        if (!pending && restartBar != null) {
            restartBar.animate().withEndAction(null).cancel();
            root.removeView(restartBar);
            restartBar = null;
            restartSymbol=null;restartWhy=null;restartAction=null;restartBackground=null;
        }
        column.setPadding(0, homeHero ? 0 : statusBar(), 0,
                dp(32) + (pending ? dp(92) + navigationBar() : 0));
    }

    /** The restart bar floats: a rounded tonal container with the accent laid over it. */
    private void styleRestartBar(LinearLayout bar) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(Expressive.mix(skin.card, Accent.colour(), 0.22f));
        shape.setCornerRadius(dp(28));
        bar.setBackground(shape);
        bar.setElevation(dp(6));
    }

    /** A setting changed: redraw, and from now on the bar is up. */
    /** Something that needs a restart was changed on another screen: the store, say. */
    static void restartOwed() {
        pending = true;
        Unsaved.other();
    }

    private void markChanged() {
        // not simply "yes": put everything back as it was and there is
        // nothing left for a restart to apply
        pending = Unsaved.after(this);
        showRestartBar();
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        // what the settings were before this tap changed any of them
        if (event != null && event.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) {
            Unsaved.look(this);
        }
        return super.dispatchTouchEvent(event);
    }

    /** A live preview based on the identity TikTok has loaded for this account. */

    // ------------------------------------------------- what KitsuneT brings along

    /** Counted in preferences: asked on the third visit and then never again. */
    private static final String VISITS = "settings_visits";
    private static final String ASKED = "settings_asked";
    private static final int ON_VISIT = 3;

    private java.util.List<Integer> gradientColours;
    private int gradientSlot;

    /**
     * The first thing on the screen, and the only thing here that asks for
     * something. Short, because a long one is an advertisement.
     */
    /** Closed with its cross: gone until the settings are opened again. */
    private boolean donateClosed;

    /** A supporter can still ask to see the offer, to show it to a friend or to give again. */
    static final String BANNER_ALWAYS = "donate_banner_always";

    /** 2.2.2: the switch to keep the support banner for supporters is gone. */
    private boolean bannerAlways() {
        return false;
    }

    /** Whether this account already wears the supporter's badge, hidden or shown. */
    private static boolean supporter() {
        try {
            if (Mine.holds(Tester.SUPPORTER)) return true;
            Badges.Badge[] worn = Badges.of(Account.id());
            if (worn != null) for (Badges.Badge one : worn) if (one != null && Tester.SUPPORTER.equals(one.id)) return true;
        } catch (Throwable ignored) {}
        return false;
    }

    private View donateBanner() {
        float r = Design.fluent() ? dp(8) : Design.frosted() ? tileRadius() : dp(28);
        View card = supportCard(new float[] {r, r, r, r, r, r, r, r});
        LinearLayout holder = new LinearLayout(this);
        holder.setPadding(edge(), dp(16), edge(), 0);
        holder.addView(card, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return holder;
    }

    private View supportCard(float[] corners) {
        final int accent = Accent.colour();
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(10), dp(16));
        GradientDrawable background = new Design.FixedGradient(GradientDrawable.Orientation.TL_BR,
                new int[] {Expressive.mix(surface(), accent, 0.32f), Expressive.mix(surface(), accent, 0.1f)});
        background.setCornerRadii(corners);
        card.setBackground(background);
        card.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        card.setClipToOutline(true);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        android.widget.FrameLayout medal = new android.widget.FrameLayout(this);
        GradientDrawable ring = new Design.FixedGradient();
        ring.setShape(GradientDrawable.OVAL);
        ring.setColor(Expressive.mix(surface(), accent, 0.45f));
        medal.setBackground(ring);
        android.graphics.drawable.Drawable badge = null;
        try { badge = Badge.pictureFor(this, "supporter", dp(30)); } catch (Throwable ignored) { }
        ImageView picture = new ImageView(this);
        if (badge != null) picture.setImageDrawable(badge); else picture.setImageDrawable(SettingsGlyph.make("favorite_border", accentInk()));
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        medal.addView(picture, new android.widget.FrameLayout.LayoutParams(dp(30), dp(30), Gravity.CENTER));
        top.addView(medal, new LinearLayout.LayoutParams(dp(54), dp(54)));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.setPadding(dp(14), 0, dp(4), 0);
        TextView head = new TextView(this);
        head.setText(Text.DONATE_BANNER);
        head.setTextColor(skin.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        head.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        words.addView(head);
        TextView body = new TextView(this);
        body.setText(Text.DONATE_BANNER_TEXT);
        body.setTextColor(skin.muted());
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        body.setLineSpacing(0, 1.1f);
        body.setPadding(0, dp(3), 0, 0);
        words.addView(body);
        top.addView(words, grow());
        ImageView close = new ImageView(this);
        close.setImageDrawable(SettingsGlyph.make("close", skin.muted()));
        close.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        close.setPadding(dp(10), dp(10), dp(10), dp(10));
        close.setContentDescription(Text.CLOSE);
        Motion.press(close);
        close.setOnClickListener(v -> {
            donateClosed = true;
            View banner = card;
            ViewGroup holder = banner.getParent() instanceof ViewGroup ? (ViewGroup) banner.getParent() : null;
            View gone = holder != null && holder != column && holder.getChildCount() == 1 ? holder : banner;
            gone.animate().alpha(0f).setDuration(160).withEndAction(() -> rebuild()).start();
        });
        LinearLayout.LayoutParams closeAt = new LinearLayout.LayoutParams(dp(40), dp(40));
        closeAt.gravity = Gravity.TOP;
        top.addView(close, closeAt);
        card.addView(top);

        TextView go = new TextView(this);
        go.setText(Text.DONATE_BANNER_BUTTON);
        go.setTextColor(onAccent());
        go.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f);
        go.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        go.setGravity(Gravity.CENTER);
        go.setBackground(plateSolid(accent, dp(Design.fluent() ? 6 : 22)));
        Motion.touch(go);
        go.setOnClickListener(v -> showDonations());
        LinearLayout.LayoutParams below = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44));
        below.topMargin = dp(14);
        below.rightMargin = dp(8);
        card.addView(go, below);

        return card;
    }

    /**
     * Ask once, on the third time this screen is opened.
     *
     * Once, and only once: refusing is remembered for good, and so is having
     * been asked. Somebody who opens the settings twenty times should be left
     * alone after the first answer.
     */
    private void maybeAskForSupport() {
        try {
            android.content.SharedPreferences prefs =
                    getSharedPreferences(Kitsune.PREFS, MODE_PRIVATE);
            if (prefs.getBoolean(ASKED, false)) return;

            int visits = prefs.getInt(VISITS, 0) + 1;
            prefs.edit().putInt(VISITS, visits).apply();
            if (visits < ON_VISIT) return;
            prefs.edit().putBoolean(ASKED, true).apply();

            column.post(() -> Popup.ask(this, Text.REMIND_TITLE, Text.REMIND_TEXT,
                    Text.REMIND_MORE, this::showDonations,
                    Text.REMIND_NEVER, null,
                    null, null));
        } catch (Throwable error) {
            Diary.note("settings: " + error);
        }
    }

    private void tookFree(boolean ok, String trouble) {
        if (needsProof(ok, trouble)) return;
        Screen.say(ok ? Text.FREE_BADGE_GOT : Text.MINE_TOO_OFTEN);
        rebuild();
    }

    /**
     * The frames this account holds, in rows like its badges. One can be on at a time: turning one on
     * takes the others off, and turning it off leaves none. Saved as it's switched, like the rest of
     * these settings, and only with the account proved, like the badges.
     */
    private View fontsCard() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), 0, dp(16), 0);
        if (!NickFonts.loaded()) {
            LinearLayout wait = new LinearLayout(this);
            wait.setOrientation(LinearLayout.VERTICAL);
            wait.setGravity(Gravity.CENTER_HORIZONTAL);
            wait.setPadding(0, dp(36), 0, dp(36));
            GradientDrawable waitBack = new GradientDrawable();
            waitBack.setColor(skin.card);
            waitBack.setCornerRadius(dp(28));
            wait.setBackground(waitBack);
            TuneParts.Spinner spinner = new TuneParts.Spinner(this);
            spinner.colour(Accent.colour());
            wait.addView(spinner, new LinearLayout.LayoutParams(dp(44), dp(44)));
            TextView words = new TextView(this);
            words.setText(Local.of("Загружаю шрифты"));
            words.setTextColor(skin.muted());
            words.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 14);
            LinearLayout.LayoutParams wordsAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            wordsAt.topMargin = dp(12);
            wait.addView(words, wordsAt);
            box.addView(wait);
            // once only: refresh() tells this screen to rebuild, the rebuild builds this card again,
            // and with a server that has no fonts that went round for ever and nothing could be pressed
            if (!fontsAsked) {
                fontsAsked = true;
                column.post(Badges::refresh);
                column.postDelayed(() -> {
                    if (NickFonts.loaded()) rebuild();
                    else { spinner.setVisibility(View.GONE); words.setText(Local.of("Шрифты пока недоступны")); }
                }, 4000);
            } else {
                spinner.setVisibility(View.GONE);
                words.setText(Local.of("Шрифты пока недоступны"));
            }
            return box;
        }
        final java.util.List<String> held = NickFonts.mine();
        final String worn = NickFonts.mineWorn();
        String own = Account.profileName();
        final String name = own == null || own.trim().isEmpty() ? "KitsuneT" : own.trim();
        int tile = skin.card;
        int tonal = Design.m3TonalContainer(skin), onTonal = Design.m3OnTonalContainer(skin);
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setGravity(Gravity.CENTER_HORIZONTAL);
        hero.setPadding(dp(18), dp(22), dp(18), dp(20));
        GradientDrawable heroBack = new GradientDrawable();
        heroBack.setColor(tile);
        heroBack.setCornerRadius(dp(28));
        hero.setBackground(heroBack);
        ImageView face = TuneViews.cover(this, 72, 36, (skin.muted() & 0xFFFFFF) | 0x33000000);
        String avatar = Account.profileAvatar();
        if (avatar != null && !avatar.isEmpty()) Covers.into(face, avatar);
        hero.addView(face, new LinearLayout.LayoutParams(dp(72), dp(72)));
        TextView nick = new TextView(this);
        nick.setText(name);
        nick.setTextColor(skin.text);
        nick.setSingleLine(true);
        nick.setEllipsize(android.text.TextUtils.TruncateAt.END);
        android.graphics.Typeface face0 = NickFonts.typeface(worn);
        nick.setTypeface(face0 != null ? face0 : android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
        nick.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 26 * (worn.isEmpty() ? 1f : NickFonts.scale(worn)));
        Fonts.keep(nick);
        LinearLayout.LayoutParams nickAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        nickAt.topMargin = dp(10);
        hero.addView(nick, nickAt);
        box.addView(hero);
        box.addView(proveRow());
        java.util.List<String[]> choices = new java.util.ArrayList<>();
        choices.add(new String[]{"", Local.of("Обычный")});
        for (NickFonts.Font font : NickFonts.all()) choices.add(new String[]{font.id, font.title});
        LinearLayout row = null;
        for (int i = 0; i < choices.size(); i++) {
            final String id = choices.get(i)[0];
            String title = choices.get(i)[1];
            boolean have = id.isEmpty() || held.contains(id);
            boolean on = id.equals(worn);
            if (i % 2 == 0) {
                row = new LinearLayout(this);
                LinearLayout.LayoutParams rowAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                rowAt.topMargin = dp(i == 0 ? 12 : 8);
                box.addView(row, rowAt);
            }
            android.widget.FrameLayout cell = new android.widget.FrameLayout(this);
            cell.setMinimumHeight(dp(92));
            GradientDrawable back = new GradientDrawable();
            back.setColor(on ? tonal : tile);
            back.setCornerRadius(dp(20));
            cell.setBackground(back);
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            words.setPadding(dp(14), dp(14), dp(14), dp(12));
            TextView sample = new TextView(this);
            sample.setText(name);
            sample.setSingleLine(true);
            sample.setEllipsize(android.text.TextUtils.TruncateAt.END);
            sample.setTextColor(on ? onTonal : skin.text);
            android.graphics.Typeface type = id.isEmpty() ? null : NickFonts.typeface(id);
            sample.setTypeface(type != null ? type : android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.BOLD));
            sample.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 21 * (id.isEmpty() ? 1f : NickFonts.scale(id)));
            Fonts.keep(sample);
            words.addView(sample);
            LinearLayout label = new LinearLayout(this);
            label.setGravity(Gravity.CENTER_VERTICAL);
            if (!have) {
                ImageView lock = new ImageView(this);
                lock.setImageDrawable(SettingsGlyph.make("lock", skin.muted()));
                LinearLayout.LayoutParams lockAt = new LinearLayout.LayoutParams(dp(14), dp(14));
                lockAt.rightMargin = dp(4);
                label.addView(lock, lockAt);
            }
            TextView named = new TextView(this);
            named.setText(!have && id.equals(NickFonts.questFont())
                    ? title + " · " + Math.min(NickFonts.quests(), NickFonts.questsGoal()) + "/" + NickFonts.questsGoal() + " " + Local.of("заданий") : title);
            named.setTextColor(on ? onTonal : skin.muted());
            named.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 12);
            named.setTypeface(android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL));
            label.addView(named);
            LinearLayout.LayoutParams labelAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            labelAt.topMargin = dp(6);
            words.addView(label, labelAt);
            cell.addView(words, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            if (on) {
                android.widget.FrameLayout mark = new android.widget.FrameLayout(this);
                GradientDrawable round = new GradientDrawable();
                round.setShape(GradientDrawable.OVAL);
                round.setColor(Accent.colour());
                mark.setBackground(round);
                ImageView check = new ImageView(this);
                check.setImageDrawable(SettingsGlyph.make("check", onAccent()));
                mark.addView(check, new android.widget.FrameLayout.LayoutParams(dp(16), dp(16), Gravity.CENTER));
                android.widget.FrameLayout.LayoutParams markAt = new android.widget.FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP | Gravity.END);
                markAt.topMargin = dp(10);
                markAt.rightMargin = dp(10);
                cell.addView(mark, markAt);
            }
            if (!have) cell.setAlpha(0.45f);
            cell.setOnClickListener(v -> {
                if (!have) {
                    Screen.say(id.equals(NickFonts.questFont())
                            ? Local.of("Выполни заданий китсу-коинов:") + " " + NickFonts.questsGoal() + ", " + Local.of("ещё") + " " + Math.max(0, NickFonts.questsGoal() - NickFonts.quests())
                            : "poster".equals(id) ? Local.of("Есть у всех поддержавших")
                            : Local.of("Этот шрифт дают промокодом или в розыгрыше"));
                    return;
                }
                if (id.equals(NickFonts.mineWorn())) return;
                NickFonts.wear(id, (ok, trouble) -> {
                    if (needsProof(ok, trouble)) return;
                    if (!ok) { Screen.say(Text.MINE_TOO_OFTEN); Mine.ask(this::rebuild); }
                });
                rebuild();
            });
            Motion.touch(cell);
            LinearLayout.LayoutParams cellAt = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i % 2 == 1) cellAt.leftMargin = dp(8);
            row.addView(cell, cellAt);
        }
        if (row != null && choices.size() % 2 == 1) row.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        return box;
    }

    private View framesCard() {
        LinearLayout card = card();
        final java.util.List<String> held = Frames.mine();
        final int ground = (skin.muted() & 0xFFFFFF) | 0x33000000;
        final Frames.Preview large = new Frames.Preview(this, ground);
        large.set(Frames.byId(Frames.mineWorn()));
        LinearLayout.LayoutParams tall = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(190));
        tall.topMargin = dp(12);
        tall.bottomMargin = dp(8);
        card.addView(large, tall);
        card.addView(proveRow());
        if (held.isEmpty()) {
            card.addView(quiet(Local.of("Пока рамок нет. Рамка приходит вместе со значком: золотая за значок поддержавшего.")));
            return card;
        }
        final java.util.List<M3Switch> toggles = new java.util.ArrayList<>();
        for (final String id : held) {
            Frames.Frame frame = Frames.byId(id);
            if (frame == null) continue;
            card.addView(line());
            LinearLayout row = row();
            row.setPadding(edge(), dp(8), edge(), dp(8));
            Frames.Preview small = new Frames.Preview(this, ground);
            small.set(frame);
            LinearLayout.LayoutParams picture = new LinearLayout.LayoutParams(dp(60), dp(60));
            picture.rightMargin = dp(12);
            row.addView(small, picture);
            LinearLayout words = new LinearLayout(this);
            words.setOrientation(LinearLayout.VERTICAL);
            words.addView(label(frame.title));
            if (frame.text.length() > 0) words.addView(detail(frame.text));
            row.addView(words, grow());
            final M3Switch toggle = new M3Switch(this);
            toggle.colours(Accent.colour(), skin.muted(), skin.card);
            toggle.setChecked(id.equals(Frames.mineWorn()), false);
            toggle.setOnChanged(checked -> {
                if (checked) for (M3Switch other : toggles) if (other != toggle) other.setChecked(false, true);
                String now = checked ? id : "";
                large.set(Frames.byId(now));
                Frames.wear(now, (ok, trouble) -> {
                    if (needsProof(ok, trouble)) return;
                    if (!ok) { Screen.say(Text.MINE_TOO_OFTEN); Mine.ask(this::rebuild); }
                });
            });
            toggles.add(toggle);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(52), dp(32));
            size.leftMargin = dp(10);
            row.addView(toggle, size);
            row.setOnClickListener(v -> toggle.performClick());
            card.addView(row);
        }
        card.addView(quiet(Local.of("Рамка одна: включишь другую, эта снимется. Её видят все, у кого KitsuneT 2.2.1 или новее.")));
        return card;
    }

    /**
     * Whether this account has proved it is anybody's, and the way to do it.
     *
     * At the head of the badge list because nothing under it saves until this
     * is done, and because the reason is worth seeing once.
     */
    private View margyIdRow() {
        LinearLayout row = row();
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.addView(icon("badge"));
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        if (MargyId.linked()) {
            String display = MargyId.displayName();
            String user = MargyId.username();
            String heading = display.length() > 0 ? display : (user.length() > 0 ? "@" + user : "Margy ID");
            String sub = MargyId.deactivated()
                    ? Local.of("Margy ID деактивирован · нажми для управления")
                    : (user.length() > 0 ? "@" + user + " · Margy ID" : Local.of("Управление Margy ID"));
            text.addView(label(heading));
            text.addView(detail(sub));
        } else {
            text.addView(label(Local.of("Привязать к Margy ID")));
            text.addView(detail(Local.of("Единый аккаунт Margy и значок в профиль")));
        }
        row.addView(text, grow());
        ImageView ch = new ImageView(this);
        ch.setImageDrawable(SettingsGlyph.make("chevron_right", skin.muted()));
        row.addView(ch, new LinearLayout.LayoutParams(dp(24), dp(24)));
        row.setOnClickListener(v -> openMargyId());
        return sized(row, 68);
    }

    private void openMargyId() {
        if (!Proof.proved()) {
            proveAccount(this::openMargyId);
            return;
        }
        final android.app.Dialog wait = Popup.shown(this, Local.of("Открываю Margy ID…"));
        MargyId.ticket((url, trouble) -> {
            try {
                if (wait != null && wait.isShowing()) wait.dismiss();
            } catch (Throwable ignored) {
            }
            if (isFinishing() || isDestroyed()) return;
            if (Mine.PROVE.equals(trouble)) {
                proveAccount(this::openMargyId);
                return;
            }
            if (url == null || url.length() == 0) {
                Screen.say(trouble != null ? trouble : Local.of("Не получилось связаться с Margy ID. Попробуй позже."));
                return;
            }
            margyIdOpened = true;
            String fullUrl = url + (url.indexOf('?') >= 0 ? "&" : "?") + "theme=" + (skin.dark() ? "dark" : "light");
            try {
                android.content.Intent intent = new android.content.Intent(
                        android.content.Intent.ACTION_VIEW, android.net.Uri.parse(fullUrl));
                android.os.Bundle extras = new android.os.Bundle();
                extras.putBinder("android.support.customtabs.extra.SESSION", null);
                intent.putExtras(extras);
                intent.putExtra("android.support.customtabs.extra.TOOLBAR_COLOR", skin.page);
                intent.putExtra("androidx.browser.customtabs.extra.COLOR_SCHEME", skin.dark() ? 2 : 1);
                intent.putExtra("android.support.customtabs.extra.TITLE_VISIBILITY", 1);
                startActivity(intent);
            } catch (Throwable error) {
                Diary.note("margyid tab: " + error);
                open(fullUrl);
            }
        });
    }

    private View giftRow() {
        LinearLayout row = row();
        row.setPadding(dp(16), 0, dp(16), 0);
        row.addView(icon("star"));
        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(Local.of("Промокод")));
        row.addView(text, grow());
        row.setOnClickListener(v -> askGiftCode());
        return sized(row, 64);
    }

    private void askGiftCode() {
        if (!Proof.proved()) {
            proveAccount(this::askGiftCode);
            return;
        }
        final Panel panel = Panel.with(this, skin, Local.of("Промокод"));
        final android.widget.EditText field = panel.field("XXXX-XXXX-XXXX");
        field.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        panel.primaryKeepOpen(Local.of("Активировать"), () -> {
            String code = field.getText().toString().trim();
            if (code.replaceAll("[^A-Za-z0-9]", "").length() < 4) {  // the owner's own words are short
                Screen.say(Local.of("В коде не меньше 4 знаков."));
                return;
            }
            panel.busy(true, Local.of("Проверяю код..."));
            GiftCode.redeem(code, (ok, said) -> {
                panel.busy(false, null);
                if (Mine.PROVE.equals(said)) {
                    panel.close();
                    proveAccount(this::askGiftCode);
                    return;
                }
                if (ok) {
                    panel.close();
                    new ModDialog.Builder(this).setTitle(Local.of("Подарок получен")).setMessage(said)
                            .setPositiveButton(Text.CLOSE, null).show();
                    ordering = null;
                    Mine.ask(this::rebuild);
                    return;
                }
                Screen.say(said);
            });
        });
        panel.quiet(Text.CANCEL, null);
        panel.show();
    }

    private View proveRow() {
        boolean done = Proof.proved();
        LinearLayout row = row();
        row.setPadding(dp(16), 0, dp(16), 0);
        row.addView(icon(done ? "verified_user" : "fingerprint"));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(done ? Text.PROVE_DONE : Text.PROVE));
        text.addView(detail(done ? Text.PROVE_DONE_NOTE : Text.PROVE_NOTE));
        row.addView(text, grow());

        if (!done) row.setOnClickListener(v -> proveAccount());
        else row.setOnClickListener(v -> new ModDialog.Builder(this)
                .setTitle(Local.of("Сбросить подтверждение?"))
                .setMessage(Local.of("Аккаунт придётся подтвердить заново. Значки и градиент останутся."))
                .setPositiveButton(Local.of("Сбросить"), (d, w) -> { Proof.reset(); ordering = null; rebuild(); })
                .setNegativeButton(Text.CANCEL, null)
                .show());
        return sized(row, 64);
    }

    /**
     * Prove the account: by itself where TikTok lets the bio be saved from
     * here, and by hand -- the card with the code -- where it does not, or
     * where doing it by itself did not work.
     */
    private boolean proving;

    private void proveAccount() {
        proveAccount(null);
    }

    private void proveAccount(final Runnable after) {
        if (proving) return;
        if (!CommentProof.available()) {
            proveByBio(false, after);
            return;
        }
        proving = true;
        final android.app.Dialog wait = Popup.shown(this, Local.of("Подтверждаю аккаунт, это займёт до минуты"));
        CommentProof.start((proved, said) -> {
            proving = false;
            try {
                if (wait != null && wait.isShowing()) wait.dismiss();
            } catch (Throwable ignored) {
            }
            if (isFinishing() || isDestroyed()) return;
            if (proved) {
                provedNow(after);
                return;
            }
            proveByBio(true, after);
        });
    }

    private void provedNow(Runnable after) {
        ordering = null;
        Mine.ask(this::rebuild);
        rebuild();
        if (after != null) after.run();
        else Screen.say(Text.PROVE_OK);
    }

    private void proveByBio(boolean quiet, final Runnable after) {
        proveByHand();
    }

    /** Ask for a code, then show the card that takes the name. */
    private void proveByHand() {
        String already = Proof.waiting();
        if (already.length() > 0) {
            askToCheck(already);
            return;
        }
        Screen.say(Text.MINE_WAIT);
        Proof.want((ok, trouble) -> {
            if (!ok) {
                Screen.say(trouble);
                return;
            }
            askToCheck(Proof.waiting());
        });
    }

    /** A refusal that only means the account has not been proved yet. */
    private boolean needsProof(boolean ok, String trouble) {
        if (ok || !Mine.PROVE.equals(trouble)) return false;
        proveAccount();
        return true;
    }

    private void askToCheck(String code) {
        Popup.prove(this, code, (name, reply) -> Proof.check(name, (ok, trouble) -> {
            if (ok) {
                Screen.say(Text.PROVE_OK);
                ordering = null;
                Mine.ask(this::rebuild);
            }
            // the card stays open on a no, with the trouble under the code
            reply.said(ok, trouble, Proof.waiting(), Proof.wantsName());
            rebuild();
        }), reply -> Proof.fresh((ok, trouble) ->
                reply.said(ok, trouble, Proof.waiting(), false)));
    }

    private int gradientMode;

    private LinearLayout gradientCard() {
        LinearLayout card = card();
        if (gradientColours == null) {
            gradientColours = Gradient.starting();
            gradientMode = Looks.modeOf(Looks.of(Account.id()));
        }
        if (gradientSlot >= gradientColours.size()) gradientSlot = 0;

        card.addView(gradientPreview());
        card.addView(gradientDots());

        int[] hsv = Gradient.hsv(gradientColours.get(gradientSlot));
        card.addView(slider(Text.GRADIENT_HUE, hsv[0], 359, value -> setSlot(value, -1, -1)));
        card.addView(slider(Text.GRADIENT_SAT, hsv[1], 100, value -> setSlot(-1, value, -1)));
        card.addView(slider(Text.GRADIENT_VALUE, hsv[2], 100, value -> setSlot(-1, -1, value)));

        card.addView(line());
        if (gradientColours.size() < Gradient.MOST) {
            card.addView(actionRow("palette", Text.GRADIENT_ADD, null, () -> {
                gradientColours.add(gradientColours.get(gradientColours.size() - 1));
                gradientSlot = gradientColours.size() - 1;
                rebuild();
            }));
        }
        if (gradientColours.size() > Gradient.FEWEST) {
            card.addView(actionRow("block", Text.GRADIENT_DROP_ONE, null, () -> {
                gradientColours.remove(gradientSlot);
                gradientSlot = 0;
                rebuild();
            }));
        }
        card.addView(line());
        String[] ways = {Local.of("Неподвижный"), Local.of("Перелив"), Local.of("Пульс"), Local.of("Волна")};
        for (int i = 0; i < ways.length; i++) {
            final int way = i;
            card.addView(actionRow(way == gradientMode ? "check" : "animation", ways[i],
                    way == gradientMode ? Local.of("Выбрано") : null, () -> {
                        gradientMode = way;
                        rebuild();
                    }));
        }
        card.addView(line());
        card.addView(actionRow("star", Text.GRADIENT_SAVE, null, () -> Gradient.save(
                new java.util.ArrayList<>(gradientColours), gradientMode, (ok, trouble) -> {
                    if (needsProof(ok, trouble)) return;
                    Popup.show(this, Text.GRADIENT,
                            ok ? Text.GRADIENT_SAVED : trouble, Text.TEST_CLOSE);
                })));
        card.addView(actionRow("visibility_off", Text.GRADIENT_OFF, null, () -> Gradient.drop(
                (ok, trouble) -> {
                    if (needsProof(ok, trouble)) return;
                    Popup.show(this, Text.GRADIENT,
                            ok ? Text.GRADIENT_SAVED : trouble, Text.TEST_CLOSE);
                })));
        card.addView(caption(Text.GRADIENT_NOTE));
        return card;
    }

    private void setSlot(int hue, int saturation, int value) {
        int[] hsv = Gradient.hsv(gradientColours.get(gradientSlot));
        if (hue >= 0) hsv[0] = hue;
        if (saturation >= 0) hsv[1] = saturation;
        if (value >= 0) hsv[2] = value;
        gradientColours.set(gradientSlot, Gradient.from(hsv[0], hsv[1], hsv[2]));
        rebuild();
    }

    private View gradientPreview() {
        int[] colours = new int[gradientColours.size()];
        for (int i = 0; i < colours.length; i++) colours[i] = gradientColours.get(i);
        View bar = new View(this);
        android.graphics.drawable.GradientDrawable paint =
                new Design.FixedGradient(
                        android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                        colours);
        paint.setCornerRadius(dp(10));
        bar.setBackground(paint);
        LinearLayout holder = new LinearLayout(this);
        holder.setPadding(dp(16), dp(14), dp(16), dp(6));
        holder.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText("KitsuneT " + Local.of("ваш ник"));
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        name.setTypeface(Typeface.DEFAULT_BOLD);
        name.setGravity(Gravity.CENTER_HORIZONTAL);
        holder.addView(name, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        int[] shown = colours.clone();
        Looks.own("preview", shown, gradientMode);
        Looks.paint(name, shown);
        holder.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(14)));
        return holder;
    }

    private View gradientDots() {
        LinearLayout line = new LinearLayout(this);
        line.setOrientation(LinearLayout.HORIZONTAL);
        line.setPadding(dp(16), dp(6), dp(16), dp(10));
        for (int i = 0; i < gradientColours.size(); i++) {
            final int at = i;
            Dot dot = new Dot(this, gradientColours.get(i), i == gradientSlot);
            dot.setOnClickListener(v -> {
                gradientSlot = at;
                rebuild();
            });
            line.addView(dot, new LinearLayout.LayoutParams(dp(36), dp(36), 1f));
        }
        return line;
    }

    private static String fpsName(String which) {
        if (which == null || which.length() == 0) return Text.FPS_AUTO;
        return String.format(Text.FPS_LOCKED, which + " FPS");
    }

    private static String named(Badges.Badge badge) {
        if (badge.title != null && badge.title.length() > 0) return badge.title;
        return badge.text;
    }

    /** A card number is read off the screen by a person, so it is grouped. */
    private static String spaced(String digits) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < digits.length(); i++) {
            if (i > 0 && i % 4 == 0) out.append(' ');
            out.append(digits.charAt(i));
        }
        return out.toString();
    }

    /** Open the thanks, on the shelf they live on, and take the screen down to them. */
    /** Not one of the shelves: the page the "donate" button opens, and nothing else does. */
    private static final int DONATE_PAGE = 99;

    private void showDonations() {
        settingsGroup = DONATE_PAGE;
        searchQuery = "";
        rebuildAt(0);
    }

    /**
     * How to get the badge, as three things to do in order.
     *
     * The button used to open the list of thanks and scroll to the card number
     * at the bottom of it, and people who had just decided to pay were left
     * looking at credits, wondering what to do next. This says it: pay here,
     * copy this, write there.
     */
    private void donatePage() {
        LinearLayout what = card();
        what.addView(quiet(Text.DONATE_BANNER_TEXT));
        column.addView(wrap(what));

        column.addView(section(Text.DONATE_STEP_PAY));
        LinearLayout pay = card();
        pay.addView(linkRow("star", Text.YOOMONEY, Text.YOOMONEY_NOTE, YOOMONEY));
        pay.addView(line());
        pay.addView(linkRow("public", Text.BOOSTY, Text.BOOSTY_NOTE, BOOSTY));
        pay.addView(line());
        pay.addView(linkRow("public", Text.FUNPAY, Text.FUNPAY_NOTE, FUNPAY));
        pay.addView(line());
        pay.addView(linkRow("star", Text.STARS, Text.STARS_NOTE, STARS));
        column.addView(wrap(pay));

        column.addView(section(Text.DONATE_STEP_ID));
        LinearLayout mine = card();
        mine.addView(idRow(Text.ACCOUNT_ID, Account.id()));
        mine.addView(quiet(Text.DONATE_ID_NOTE));
        column.addView(wrap(mine));

        column.addView(section(Text.DONATE_STEP_WRITE));
        LinearLayout write = card();
        write.addView(actionRow("chat", Text.DONATE_BANNER_WRITE, Text.DONATE_WRITE_NOTE,
                () -> open(CHANNEL_WRITE)));
        write.addView(quiet(Text.DONATE_AFTER));
        column.addView(wrap(write));
    }

    private void rebuildAfterSwitchAnimation() {
        if (rebuildQueued) column.removeCallbacks(delayedRebuild);
        else rebuildQueued = true;
        column.postDelayed(delayedRebuild, M3Switch.ANIMATION_DURATION_MS);
    }

    // ----------------------------------------------------------- the rows

    private View switchRow() {
        LinearLayout row = row();
        final View lead = icon("language", true, 40);
        if (lead instanceof Expressive.Badge) ((Expressive.Badge) lead).set(Kitsune.isEnabled(), false);
        row.addView(lead);
        row.addView(label(Text.CHANGE_REGION), grow());

        final M3Switch toggle = new M3Switch(this);
        toggle.colours(Accent.colour(), skin.muted(), skin.card);
        toggle.setChecked(Kitsune.isEnabled());
        toggle.setOnChanged(checked -> {
            if (lead instanceof Expressive.Badge) ((Expressive.Badge) lead).set(checked, true);
            Kitsune.setEnabled(checked);
            markChanged();
            rebuildAfterSwitchAnimation();
        });
        row.addView(toggle);

        row.setOnClickListener(v -> {
            toggle.performClick();
        });
        return sized(row, 52);
    }

    private View countryHead() {
        String[] current = Kitsune.current();
        LinearLayout row = row();
        row.addView(flag(current[Kitsune.ISO]));
        row.setAlpha(Kitsune.isEnabled() ? 1f : 0.4f);

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(Kitsune.name(current)));
        text.addView(detail(current[Kitsune.CARRIER] + "  ·  " + current[Kitsune.MCCMNC]
                + "  ·  " + current[Kitsune.ISO].toUpperCase(Locale.US)));
        row.addView(text, grow());
        row.addView(away());

        // the countries are a screen of their own, with a search, not a list unfolding here
        if (Kitsune.isEnabled()) row.setOnClickListener(v -> showCountries());
        return sized(row, 60);
    }

    private View countryRow(final String[] country) {
        boolean selected = country[Kitsune.ISO].equals(Kitsune.iso());
        LinearLayout row = row();
        row.addView(flag(country[Kitsune.ISO]));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(Kitsune.name(country)));
        text.addView(detail(country[Kitsune.CARRIER] + "  ·  " + country[Kitsune.MCCMNC]
                + "  ·  " + country[Kitsune.ISO].toUpperCase(Locale.US)));
        row.addView(text, grow());

        if (selected) row.addView(new Check(this, Accent.colour()));

        row.setOnClickListener(v -> {
            Kitsune.setIso(country[Kitsune.ISO]);
            markChanged();
            goBack();
        });
        return sized(row, 60);
    }

    /**
     * A country's flag, spelled rather than drawn.
     *
     * The two letters of a country's code have twin characters in the regional
     * indicator block, and a pair of those is a flag -- so `ru` becomes the
     * Russian flag with no picture involved, in whichever emoji font is on.
     * Which is also why it is worth having: with an emoji pack chosen in the
     * settings above, these are that pack's flags.
     */
    private View flag(String iso) {
        TextView view = new TextView(this);
        StringBuilder out = new StringBuilder();
        String code = iso.toUpperCase(Locale.US);
        // the land of unlearned lessons flies a book
        if ("XX".equals(code)) { out.append("\uD83D\uDCDA"); code = ""; }
        // Atlantis under the sea, the pirates under their own flag
        if ("XA".equals(code)) { out.append("\uD83D\uDD31"); code = ""; }
        if ("XP".equals(code)) { out.append("\uD83C\uDFF4\u200D\u2620\uFE0F"); code = ""; }
        for (int i = 0; i < code.length() && i < 2; i++) {
            int letter = code.charAt(i) - 'A';
            if (letter < 0 || letter > 25) return spacer();
            out.appendCodePoint(0x1F1E6 + letter);
        }
        view.setText(out.toString());
        // always Twemoji, whatever is chosen for the app: a phone's own flag
        // emoji is often two letters in a box, and this one is always a flag
        android.graphics.Typeface flags = Fonts.twemoji(this);
        if (flags != null) view.setTypeface(flags);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        view.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams size =
                new LinearLayout.LayoutParams(dp(34), ViewGroup.LayoutParams.WRAP_CONTENT);
        size.rightMargin = dp(10);
        view.setLayoutParams(size);
        return view;
    }

    private View spacer() {
        View view = new View(this);
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(34), 1));
        return view;
    }

    private View disclosure(boolean expanded, String key) {
        renderDisclosureKey=expanded ? key : null;
        Chevron arrow=new Chevron(this,skin.muted(),expanded,key.equals(disclosureKey));
        disclosureArrows.put(key,arrow);return arrow;
    }

    private View accentHead() {
        LinearLayout row = row();
        row.addView(icon("palette"));
        row.addView(label(Text.ACCENT_COLOUR), grow());
        row.addView(new Dot(this, Accent.colour(), false));

        row.addView(disclosure(accentOpen,"accentOpen"));

        row.setOnClickListener(v -> {
            disclosureKey = "accentOpen";
            accentOpen = !accentOpen;
            rebuildAfterReveal(accentOpen);
        });
        return sized(row, 52);
    }

    private View themeColoursHead() {
        LinearLayout row = row();
        row.addView(icon("tune"));
        row.addView(label(Text.THEME_COLOURS), grow());
        row.addView(disclosure(themeColoursOpen,"themeColoursOpen"));
        row.setContentDescription(Text.THEME_COLOURS);
        row.setFocusable(true);
        row.setOnClickListener(v -> {
            disclosureKey = "themeColoursOpen";
            themeColoursOpen = !themeColoursOpen;
            rebuildAfterReveal(themeColoursOpen);
        });
        return sized(row, 52);
    }

    // ------------------------------------------------------------ own badges

    /** Which of the badges' tabs is open: 0 the ones you have, 1 the ones you could get. */
    private int badgesTab;

    /** Two tabs over the badges, like a browser's: the open one is the colour of the card under it. */
    private View badgeTabs() {
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(edge(), 0, edge(), 0);
        String[] names = {Local.of("Мои значки"), Local.of("Получить")};
        for (int i = 0; i < names.length; i++) {
            final int which = i;
            boolean on = badgesTab == i;
            TextView tab = new TextView(this);
            tab.setText(names[i]);
            M3Type.line(tab, 14, 0.1f);
            tab.setTextColor(on ? skin.text : skin.muted());
            tab.setTypeface(android.graphics.Typeface.create(tab.getTypeface(), on ? android.graphics.Typeface.BOLD : android.graphics.Typeface.NORMAL));
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(18), 0, dp(18), 0);
            GradientDrawable back = new GradientDrawable();
            float round = dp(14);
            back.setCornerRadii(new float[] {round, round, round, round, 0, 0, 0, 0});
            back.setColor(on ? skin.card : Expressive.mix(skin.page, skin.card, 0.45f));
            tab.setBackground(back);
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42));
            size.rightMargin = dp(4);
            strip.addView(tab, size);
            tab.setOnClickListener(v -> {
                if (badgesTab == which) return;
                badgesTab = which;
                if (which == 1) Mine.ask(this::rebuild);
                rebuild();
            });
            Motion.press(tab);
        }
        return strip;
    }

    /** The badges anybody can still get, each with what it takes and the button that starts on it. */
    private void badgesToGet() {
        if (!Proof.proved()) {
            LinearLayout prove = card();
            prove.addView(proveRow());
            column.addView(wrap(prove));
        }
    }

    private LinearLayout getCard(String id, String how, String act, Runnable action) {
        LinearLayout card = card();
        Badges.Badge badge = Badges.byId(id);
        boolean have = Mine.holds(id);
        LinearLayout row = row();
        row.setPadding(edge(), dp(14), edge(), dp(6));
        row.addView(badgeDot(badge));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(label(badge == null ? id : named(badge)));
        if (have) words.addView(detail(Local.of("Уже у тебя")));
        row.addView(words, grow());
        card.addView(row);
        card.addView(quiet(how));
        if (!have) card.addView(button(act, action));
        return card;
    }

    /** The code Kitsune Chat shows, typed in here; what Kitsune Chat says back is said here as it is. */
    private void askChatCode() {
        if (!Proof.proved()) {
            proveAccount();
            return;
        }
        final Panel panel = Panel.with(this, skin, Local.of("Код из Kitsune Chat"));
        panel.text(Local.of("Его показывает Kitsune Chat в настройках, в разделе «Аккаунт»: «Привязать KitsuneT». Код живёт 15 минут."));
        final android.widget.EditText code = panel.field("ABC123");
        code.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        code.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(6), new android.text.InputFilter.AllCaps()});
        panel.primaryKeepOpen(Local.of("Получить значок"), new Panel.Click() {
            @Override public void on() {
                String typed = code.getText().toString().trim();
                if (typed.length() != 6) {
                    code.setError(Local.of("В коде 6 букв и цифр"));
                    return;
                }
                Mine.takeChatBadge(typed, (ok, trouble) -> {
                    if (isFinishing() || isDestroyed()) return;
                    if (ok) {
                        panel.close();
                        Screen.say(Local.of("Значок «Выжил в Kitsune Chat» твой"));
                        ordering = null;
                        badgesTab = 0;
                        rebuild();
                        return;
                    }
                    if (Mine.PROVE.equals(trouble)) {
                        panel.close();
                        proveAccount();
                        return;
                    }
                    code.setError(trouble.length() > 0 ? trouble : Local.of("Не получилось, попробуй ещё раз"));
                });
            }
        });
        panel.quiet(Local.of("Отмена"), null).show();
    }

    private View mineHead() {
        LinearLayout row = row();
        row.addView(icon("favorite_border"));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(Text.MINE));
        text.addView(detail(Text.MINE_NOTE));
        row.addView(text, grow());

        row.addView(disclosure(mineOpen,"mineOpen"));

        row.setOnClickListener(v -> {
            disclosureKey = "mineOpen";
            mineOpen = !mineOpen;
            if (mineOpen) {
                ordering = null;
                Mine.ask(this::rebuild);
            }
            rebuildAfterReveal(mineOpen);
        });
        return sized(row, 60);
    }

    private View mineRows() {
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);

        // the list the server last sent wins over whatever was being
        // rearranged: the first answer on a cold start is empty, and without
        // this that empty answer is what stayed on screen
        if (Mine.tookFresh() && !rearranged) ordering = null;
        if (ordering == null) ordering = Mine.held();
        rows.addView(proveRow());
        if (ordering.isEmpty()) {
            rows.addView(quiet(Mine.everAsked() ? Text.MINE_NONE : Text.MINE_WAIT));
            return rows;
        }

        for (int i = 0; i < ordering.size(); i++) {
            final int at = i;
            final Mine.Held one = ordering.get(i);
            if (i > 0) rows.addView(line());

            LinearLayout row = row();
            row.setPadding(edge(), 0, edge(), 0);

            Badges.Badge badge = Badges.byId(one.id);
            row.addView(badgeDot(badge));
            // the short name, which is what a badge is called; the long line
            // is its description and belongs in the popup, not in a list
            row.addView(label(badge == null ? one.id : named(badge)), grow());

            // up and down rather than dragging: a row that can be dragged has
            // to fight the page it is on for the same gesture
            row.addView(mover(true, at > 0, () -> {
                java.util.Collections.swap(ordering, at, at - 1);
                rearranged = true;
                rebuild();
            }));
            row.addView(mover(false, at < ordering.size() - 1, () -> {
                java.util.Collections.swap(ordering, at, at + 1);
                rearranged = true;
                rebuild();
            }));

            M3Switch toggle = new M3Switch(this);
            toggle.colours(Accent.colour(), skin.muted(), skin.card);
            toggle.setChecked(one.shown, false);
            toggle.setOnChanged(checked -> {
                one.shown = checked;
                rearranged = true;
            });
            LinearLayout.LayoutParams size =
                    new LinearLayout.LayoutParams(dp(52), dp(32));
            size.leftMargin = dp(10);
            row.addView(toggle, size);

            rows.addView(sized(row, 60));
        }

        rows.addView(button(Text.MINE_SAVE, () -> Mine.save(ordering,
                (ok, trouble) -> {
                    if (needsProof(ok, trouble)) return;
                    Screen.say(ok ? Text.MINE_SAVED : Text.MINE_TOO_OFTEN);
                    if (ok) {
                        rearranged = false;
                        ordering = null;
                    }
                    rebuild();
                })));
        return rows;
    }

    /** Something to press, rather than a row that happens to do something. */
    private View button(String title, final Runnable action) {
        TextView view = new TextView(this);
        view.setText(title);
        view.setTextColor(onAccent());
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setGravity(Gravity.CENTER);
        view.setOnClickListener(v -> action.run());
        LinearLayout holder = new LinearLayout(this);
        if (Design.frosted()) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            view.setPadding(0, dp(15), 0, dp(15));
            // a full pill that squares off a little while it is held
            view.setBackground(Expressive.tile(this, Accent.colour(), 0x33FFFFFF, dp(28), dp(28), dp(12)));
            holder.setPadding(dp(16), dp(12), dp(16), dp(16));
            holder.addView(view, new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            return holder;
        }
        // 40dp, fully round, label large; the margin around it still answers the finger
        M3Type.line(view, 14, 0.1f);
        view.setPadding(dp(16), 0, dp(16), 0);
        view.setBackground(Expressive.tile(this, Accent.colour(), 0x33FFFFFF, dp(20), dp(20), dp(8)));
        holder.setPadding(edge(), dp(12), edge(), dp(16));
        holder.setOnClickListener(v -> action.run());
        holder.addView(view, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        return holder;
    }

    private View mover(boolean up, boolean can, final Runnable action) {
        android.widget.FrameLayout target=new android.widget.FrameLayout(this);
        Chevron arrow=new Chevron(this,can?skin.text:skin.muted(),up,false);
        android.widget.FrameLayout.LayoutParams image=new android.widget.FrameLayout.LayoutParams(dp(24),dp(24),Gravity.CENTER);
        target.addView(arrow,image);
        target.setLayoutParams(new LinearLayout.LayoutParams(dp(48),dp(48)));
        target.setContentDescription(up ? Local.of("Выше") : Local.of("Ниже"));
        target.setEnabled(can);
        if (can) {Motion.press(target);target.setOnClickListener(v -> action.run());}
        return target;
    }

    private View badgeDot(Badges.Badge badge) {
        android.widget.ImageView view = new android.widget.ImageView(this);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(26), dp(26));
        size.rightMargin = dp(12);
        view.setLayoutParams(size);
        if (badge == null) return view;
        if (badge.gift != null) {
            view.setImageDrawable(Badge.gift(this, badge));
            return view;
        }
        android.graphics.Bitmap picture = badge.image.length() == 0
                ? null : Badges.picture(this, badge.image);
        if (picture != null) {
            view.setImageBitmap(picture);
        } else {
            // a badge that names no picture of its own is the mod's own note,
            // which is the same thing it is drawn as beside a name
            view.setImageBitmap(Badges.note());
        }
        if (badge.colour != 0) {
            view.setColorFilter(badge.colour, android.graphics.PorterDuff.Mode.SRC_IN);
        }
        return view;
    }

    /** The one that is free until it is not. */
    private View freeBanner() {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(16), dp(18), dp(16));

        GradientDrawable background = new GradientDrawable();
        background.setCornerRadius(Math.max(skin.radius, dp(18)));
        background.setColor(blend(0xFF40E0D0, skin.card, 0.82f));
        card.setBackground(background);

        TextView head = new TextView(this);
        head.setText(Text.FREE_BADGE);
        head.setTextColor(skin.text);
        head.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        head.setTypeface(Typeface.DEFAULT_BOLD);
        card.addView(head);

        TextView body = new TextView(this);
        body.setText(Text.FREE_BADGE_TEXT);
        body.setTextColor(skin.text);
        body.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        body.setPadding(0, dp(4), 0, 0);
        card.addView(body);

        TextView take = new TextView(this);
        take.setText(Text.FREE_BADGE_TAKE);
        take.setTextColor(0xFF10221F);
        take.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        take.setTypeface(Typeface.DEFAULT_BOLD);
        take.setGravity(Gravity.CENTER);
        take.setPadding(0, dp(11), 0, dp(11));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(0xFF40E0D0);
        pill.setCornerRadius(dp(14));
        take.setBackground(pill);
        LinearLayout.LayoutParams below = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        below.topMargin = dp(14);
        take.setOnClickListener(v -> {
            if (!Mine.everAsked()) {
                Mine.ask(() -> Mine.takeFree(this::tookFree));
                return;
            }
            Mine.takeFree(this::tookFree);
        });
        card.addView(take, below);

        LinearLayout holder = new LinearLayout(this);
        holder.setPadding(dp(20), dp(14), dp(20), dp(2));
        holder.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return holder;
    }

    // ------------------------------------------- the typing animation's own settings

    private android.content.SharedPreferences animPrefs() {
        return getSharedPreferences(TextAnim.PREFS, MODE_PRIVATE);
    }

    /** A small heading inside the typing section; not a section of its own, so it is not on the shelves. */
    private TextView subhead(String words) {
        TextView view = new TextView(this);
        view.setText(words);
        view.setTextColor(accentInk());
        M3Type.titleSmall(view);
        view.setPadding(dp(32), dp(18), dp(24), dp(8));
        return view;
    }

    private View animToggle(String picture, String key, String title, boolean fallback) {
        return toggleRow(picture, title, animPrefs().getBoolean(key, fallback),
                on -> animPrefs().edit().putBoolean(key, on).apply());
    }

    private View animSlider(String picture, String key, String title, int least, int most, int fallback, String unit) {
        int now = Math.max(least, Math.min(most, animPrefs().getInt(key, fallback)));
        return slider(picture, title, now - least, most - least, least, unit,
                value -> animPrefs().edit().putInt(key, value + least).apply());
    }

    private View animChoice(String picture, String key, String title, final String[] names, int fallback) {
        int now = Math.max(0, Math.min(names.length - 1, animPrefs().getInt(key, fallback)));
        return actionRow(picture, title, names[now], () -> new ModDialog.Builder(this).setItems(names, (dialog, index) -> {
            animPrefs().edit().putInt(key, index).apply();
            rebuild();
        }).show());
    }

    /** What the animation's own screen had, as rows of this one, in its look and theme. */
    private void textAnimationCards() {
        column.addView(subhead(Local.of("Как появляются буквы")));
        LinearLayout come = card();
        come.addView(animToggle("expand_more", "slide", Local.of("Падают сверху"), true));
        come.addView(animToggle("add", "scale", Local.of("Вырастают"), true));
        come.addView(animSlider("speed", "duration", Local.of("Длительность, мс"), 80, 500, 260, ""));
        come.addView(animSlider("animation", "tilt", Local.of("Поворот"), 0, 40, 0, "°"));
        come.addView(animToggle("visibility_off", "blur", Local.of("Из размытия"), true));
        come.addView(animSlider("tune", "blur_radius", Local.of("Насколько размыто"), 1, 30, 6, ""));
        come.addView(animChoice("timeline", "easing", Local.of("Характер движения"), new String[] {
                Local.of("Плавный"),
                Local.of("Ровный"),
                Local.of("С торможением"),
                Local.of("Чуть дальше и назад"),
                Local.of("Пружинистый"),
                Local.of("Прыгучий")}, 4));
        column.addView(wrap(come));

        column.addView(subhead(Local.of("Цвет и свечение")));
        LinearLayout glow = card();
        glow.addView(animToggle("flare", "glow", Local.of("Свежие буквы светятся"), false));
        glow.addView(animChoice("palette", "glow_colour", Local.of("Цвет свечения"), new String[] {
                Local.of("Радуга"),
                Local.of("Розовый"),
                Local.of("Бирюзовый"),
                Local.of("Как выделение"),
                Local.of("Золотой"),
                Local.of("Белый"),
                Local.of("Зелёный"),
                Local.of("Фиолетовый")}, 0));
        glow.addView(animToggle("format_color_fill", "gradient", Local.of("Текст градиентом"), false));
        column.addView(wrap(glow));

        column.addView(subhead(Local.of("Свой курсор")));
        LinearLayout caret = card();
        caret.addView(animToggle("edit", "caret", Local.of("Плавно переезжает"), true));
        caret.addView(animToggle("animation", "liquid", Local.of("Тянется в движении"), true));
        caret.addView(animSlider("speed", "caret_speed", Local.of("Быстрота курсора"), 5, 100, 25, ""));
        caret.addView(animToggle("visibility", "blink", Local.of("Мигает мягко"), true));
        column.addView(wrap(caret));

        column.addView(subhead(Local.of("Стирание")));
        LinearLayout erase = card();
        erase.addView(animToggle("restore", "fade", Local.of("Буква тает"), true));
        erase.addView(animToggle("flare", "erase", Local.of("Разлетается на частицы"), true));
        erase.addView(animChoice("star", "style", Local.of("Вид частиц"), new String[] {
                Local.of("Искры"),
                Local.of("Снег"),
                Local.of("Лепестки"),
                Local.of("Сама буква"),
                Local.of("Буква падает"),
                Local.of("Песок"),
                Local.of("Дым"),
                Local.of("Пузыри"),
                Local.of("Чёрточки")}, 0));
        erase.addView(animChoice("palette", "palette", Local.of("Цвет частиц"), new String[] {
                Local.of("Розовый с бирюзой"),
                Local.of("Фиолетовый с синим"),
                Local.of("Пламя"),
                Local.of("Все цвета"),
                Local.of("Как буквы")}, 0));
        erase.addView(animSlider("tune", "amount", Local.of("Частиц на букву"), 1, 12, 6, ""));
        erase.addView(animToggle("bolt", "haptic", Local.of("Вибрация"), false));
        column.addView(wrap(erase));

        column.addView(subhead(Local.of("Отправка")));
        LinearLayout send = card();
        send.addView(animToggle("upload", "send", Local.of("Эффект при очистке поля"), true));
        send.addView(animChoice("flare", "send_preset", Local.of("Как разлетается"), new String[] {
                Local.of("Фонтан"),
                Local.of("Вверх"),
                Local.of("Взрыв"),
                Local.of("Вихрь"),
                Local.of("Комета"),
                Local.of("Салют"),
                Local.of("Дождь")}, 0));
        send.addView(animChoice("palette", "send_palette", Local.of("Цвета"), new String[] {
                Local.of("Розовый с бирюзой"),
                Local.of("Фиолетовый с синим"),
                Local.of("Пламя"),
                Local.of("Все цвета"),
                Local.of("Как буквы")}, 0));
        send.addView(animChoice("text_fields", "send_shape", Local.of("Чем становятся буквы"), new String[] {
                Local.of("Точки"),
                Local.of("Остаются буквами"),
                Local.of("Сердца"),
                Local.of("Конфетти"),
                Local.of("Чёрточки"),
                Local.of("Снежинки")}, 0));
        send.addView(animSlider("tune", "send_amount", Local.of("Сколько частиц"), 1, 8, 4, ""));
        send.addView(animSlider("speed", "send_speed", Local.of("Быстрота"), 40, 300, 100, "%"));
        send.addView(animSlider("animation", "send_swirl", Local.of("Закручивание"), 0, 250, 100, "%"));
        send.addView(animChoice("swap_horiz", "send_dir", Local.of("В какую сторону"), new String[] {
                Local.of("По часовой стрелке"),
                Local.of("Против стрелки"),
                Local.of("По-разному")}, 0));
        column.addView(wrap(send));
    }

    /** Where the colour circles were scrolled: kept across the rebuild a pick causes. */
    private static int seedScroll;

    /** Material colours like the phone's wallpaper picker: the wallpaper's first, then seeds. */
    private View seedPicker() {
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this) {
            @Override
            protected void onScrollChanged(int l, int t, int oldl, int oldt) {
                super.onScrollChanged(l, t, oldl, oldt);
                seedScroll = l;
            }
        };
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout circles = new LinearLayout(this);
        circles.setPadding(dp(12), dp(10), dp(12), dp(10));
        final boolean dark = Themes.isDark();
        final int chosen = MaterialSeeds.seed();
        for (final int seed : MaterialSeeds.SEEDS) {
            final int[] colours = MaterialSeeds.swatch(seed, dark);
            View circle = new View(this) {
                final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                final android.graphics.RectF box = new android.graphics.RectF();
                @Override
                protected void onDraw(android.graphics.Canvas canvas) {
                    float cx = getWidth() / 2f, cy = getHeight() / 2f;
                    boolean on = chosen == seed;
                    float r = dp(on ? 20 : 24);
                    box.set(cx - r, cy - r, cx + r, cy + r);
                    paint.setStyle(android.graphics.Paint.Style.FILL);
                    paint.setColor(colours[0]); canvas.drawArc(box, 180, 180, true, paint);
                    paint.setColor(colours[1]); canvas.drawArc(box, 90, 90, true, paint);
                    paint.setColor(colours[2]); canvas.drawArc(box, 0, 90, true, paint);
                    if (on) {
                        paint.setStyle(android.graphics.Paint.Style.STROKE);
                        paint.setStrokeWidth(dp(2));
                        paint.setColor(skin.text);
                        canvas.drawCircle(cx, cy, dp(25), paint);
                    }
                    if (seed == 0) {
                        // the wallpaper's circle: a dot in the middle
                        paint.setStyle(android.graphics.Paint.Style.FILL);
                        paint.setColor(skin.card);
                        canvas.drawCircle(cx, cy, dp(5), paint);
                    }
                }
            };
            circle.setContentDescription(seed == 0 ? Text.ACCENT_WALLPAPER : String.format("#%06X", seed & 0xFFFFFF));
            circle.setOnClickListener(v -> {
                if (MaterialSeeds.seed() == seed) return;
                MaterialSeeds.choose(seed);
                markChanged();
                rebuild();
            });
            LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(56), dp(56));
            size.leftMargin = size.rightMargin = dp(4);
            circles.addView(circle, size);
        }
        scroll.addView(circles);
        scroll.post(() -> scroll.scrollTo(seedScroll, 0));
        return scroll;
    }

    private static int blend(int colour, int into, float how) {
        int red = (int) (((colour >> 16) & 0xFF) * (1 - how) + ((into >> 16) & 0xFF) * how);
        int green = (int) (((colour >> 8) & 0xFF) * (1 - how) + ((into >> 8) & 0xFF) * how);
        int blue = (int) ((colour & 0xFF) * (1 - how) + (into & 0xFF) * how);
        return 0xFF000000 | (red << 16) | (green << 8) | blue;
    }

    // -------------------------------------------------------- the colours

    private View wallpaperRow() {
        final int colour = Accent.fromWallpaper();
        LinearLayout row = row();
        row.addView(icon("wallpaper"));
        row.addView(label(Text.ACCENT_WALLPAPER), grow());
        row.addView(new Dot(this, colour, Accent.isMaterial()));
        row.setOnClickListener(v -> {
            Accent.setMaterial(true);
            markChanged();
            rebuild();
        });
        return sized(row, 52);
    }

    /** The inline body expands with the disclosure arrow, as one group. */
    private View appear(View view) {
        boolean animated=!revealAnimationUsed && Motion.enabled(this);
        if(animated)revealAnimationUsed=true;
        DisclosureBody body=new DisclosureBody(this,view,animated);
        if(renderDisclosureKey!=null) {
            java.util.List<DisclosureBody> list=disclosureBodies.get(renderDisclosureKey);
            if(list==null){list=new java.util.ArrayList<>();disclosureBodies.put(renderDisclosureKey,list);}
            list.add(body);
        }
        return body;
    }

    private void rebuildAfterReveal(boolean expanded) {
        if(collapsing)return;
        java.util.List<DisclosureBody> bodies=disclosureBodies.get(disclosureKey);
        if(!expanded && bodies!=null && !bodies.isEmpty() && Motion.enabled(this)) {
            collapsing=true;
            Chevron arrow=disclosureArrows.get(disclosureKey);
            if(arrow!=null)arrow.animate().rotation(0f).setDuration(180L).start();
            final int[] remaining={bodies.size()};
            for(DisclosureBody body:new java.util.ArrayList<>(bodies))body.collapse(()->{
                if(--remaining[0]==0){collapsing=false;revealAnimationRequested=false;disclosureKey=null;rebuild();}
            });
            return;
        }
        revealAnimationRequested=expanded;rebuild();disclosureKey=null;
    }







    private static final int CREATE_BACKUP = 0x4D42; // "MB"
    private static final int PICK_BACKUP = 0x4D49;   // "MI"

    private void createBackup() {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            intent.putExtra(Intent.EXTRA_TITLE, "kitsunet-settings.json");
            startActivityForResult(intent, CREATE_BACKUP);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    private void pickBackup() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/json");
            startActivityForResult(intent, PICK_BACKUP);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    private void reviewBackup(final Uri source) {
        Screen.progress(Text.BACKUP_READING, 0);
        Net.away("backup", () -> {
            final Backup.Review review = Backup.review(this, source);
            if (review.fits()) Screen.progressDone(); else Screen.progressGone();
            runOnUiThread(() -> {
                if (!review.fits()) {
                    Screen.say(Text.BACKUP_FAILED);
                    return;
                }
                new ModDialog.Builder(this, skin)
                        .setTitle(Text.BACKUP_IMPORT)
                        .setMessage(Text.backupPreview(review.count()))
                        .setNegativeButton(Text.CANCEL, null)
                        .setPositiveButton(Text.BACKUP_APPLY, (dialog, which) -> {
                            if (Backup.apply(this, review)) {
                                markChanged();
                                rebuild();
                                Screen.say(Text.BACKUP_DONE);
                            } else Screen.say(Text.BACKUP_FAILED);
                        })
                        .show();
            });
        });
    }

    private void pickResetGroup() {
        final String[] groups = {
                Text.RESET_APPEARANCE, Text.RESET_PLAYER, Text.RESET_FEED, Text.RESET_ALL
        };
        try {
            new ModDialog.Builder(this, skin)
                    .setTitle(Text.BACKUP_RESET)
                    .setMessage(Text.BACKUP_RESET_ASK)
                    .setItems(groups, (dialog, chosen) -> askToReset(chosen + 1))
                    .setNegativeButton(Text.CANCEL, null)
                    .show();
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    private void askToReset(final int group) {
        new ModDialog.Builder(this, skin)
                .setTitle(Text.BACKUP_RESET)
                .setMessage(Text.BACKUP_RESET_ASK)
                .setNegativeButton(Text.CANCEL, null)
                .setPositiveButton(Text.BACKUP_APPLY, (dialog, which) -> {
                    Backup.reset(this, group);
                    markChanged();
                    rebuild();
                })
                .show();
    }

    /** A value between nothing and something, set by dragging. */
    private interface Chosen {
        void at(int value);
    }

    private View slider(String title, int now, int most, final Chosen chosen) {
        return slider(title, now, most, 0, "", chosen);
    }

    /** Ползунок с живым числом: показывает (положение + shift) и единицу измерения. */
    private View slider(String title, int now, int most, final int shift, final String unit, final Chosen chosen) {
        return slider("tune", title, now, most, shift, unit, chosen);
    }

    /** The same, with its own icon in front so no row of the list is left bare. */
    private View slider(String picture, String title, int now, int most, final int shift, final String unit, final Chosen chosen) {
        return slider(picture,title,now,most,shift,unit,chosen,false);
    }
    private View liveSlider(String picture,String title,int now,int most,int shift,String unit,Chosen chosen){
        return slider(picture,title,now,most,shift,unit,chosen,true);
    }
    private View slider(String picture, String title, int now, int most, final int shift, final String unit, final Chosen chosen, final boolean live) {
        return slider(picture, title, now, most, shift, unit, chosen, live, null);
    }

    /** `moving` hears every position while the finger is on it: for a picture that follows. */
    private View slider(String picture, String title, int now, int most, final int shift, final String unit,
                        final Chosen chosen, final boolean live, final Chosen moving) {
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(16), dp(10), dp(20), dp(10));

        LinearLayout head = new LinearLayout(this);
        head.setOrientation(LinearLayout.HORIZONTAL);
        head.setGravity(Gravity.CENTER_VERTICAL);
        head.addView(icon(picture));
        head.addView(label(title), new LinearLayout.LayoutParams(0,
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final TextView number = new TextView(this);
        number.setTextColor(accentInk());
        number.setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 15);
        number.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        number.setText((Math.min(now, most) + shift) + unit);
        head.addView(number);
        rows.addView(head);

        android.widget.SeekBar bar = new android.widget.SeekBar(this);
        bar.setMax(most);
        bar.setProgress(Math.min(now, most));
        Expressive.slider(bar, Design.controlsFrosted() ? Accent.colour() : Design.m3Primary(skin),
                Design.controlsFrosted() ? Expressive.mix(skin.card, skin.text, 0.2f) : Design.m3TonalContainer(skin));
        bar.setOnSeekBarChangeListener(new android.widget.SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(android.widget.SeekBar seek, int value, boolean human) {
                number.setText((value + shift) + unit);
                if(live && human)chosen.at(value);
                if(moving != null && human)moving.at(value);
            }

            @Override
            public void onStartTrackingTouch(android.widget.SeekBar seek) {
            }

            @Override
            public void onStopTrackingTouch(android.widget.SeekBar seek) {
                if(!live)chosen.at(seek.getProgress());
            }
        });
        LinearLayout.LayoutParams barSize = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        barSize.leftMargin = dp(56);
        rows.addView(bar, barSize);
        return rows;
    }


    // ---------------------------------------------------------- the font

    private static final int PICK_FONT = 0x4D46;  // "MF"
    private static final int PICK_EMOJI = 0x4D45;  // "ME"
    private static final int PICK_PROFILE_BADGE = 0x5450; // "TP"




    private GradientDrawable colourPreview(int colour) {
        GradientDrawable preview = new Design.FixedGradient();
        preview.setColor(colour);
        preview.setCornerRadius(dp(12));
        preview.setStroke(dp(1), skin.muted());
        return preview;
    }

    private int contrastingText(int colour) {
        float luminance = (0.299f * Color.red(colour) + 0.587f * Color.green(colour)
                + 0.114f * Color.blue(colour)) / 255f;
        return luminance > 0.55f ? Color.BLACK : Color.WHITE;
    }




    private View fontHead() {
        LinearLayout row = row();
        row.addView(icon("text_fields"));
        row.addView(label(Text.FONT), grow());

        TextView now = detail(fontName(Fonts.name()));
        now.setTextColor(skin.text);
        row.addView(now);

        row.addView(disclosure(fontOpen,"fontOpen"));

        row.setOnClickListener(v -> {
            disclosureKey = "fontOpen";
            fontOpen = !fontOpen;
            rebuildAfterReveal(fontOpen);
        });
        return sized(row, 52);
    }

    private static String fontName(String which) {
        if (Fonts.ROUNDED.equals(which)) return Text.FONT_ROUNDED;
        if (Fonts.SANS.equals(which)) return Text.FONT_SANS;
        if (Fonts.SANS_LIGHT.equals(which)) return Text.FONT_SANS_LIGHT;
        if (Fonts.SANS_CONDENSED.equals(which)) return Text.FONT_SANS_CONDENSED;
        if (Fonts.SERIF.equals(which)) return Text.FONT_SERIF;
        if (Fonts.MONOSPACE.equals(which)) return Text.FONT_MONOSPACE;
        if (Fonts.CURSIVE.equals(which)) return Text.FONT_CURSIVE;
        if (Fonts.FILE.equals(which)) return Text.FONT_FILE;
        return Text.FONT_SYSTEM;
    }

    private View fontChoices() {
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);

        String now = Fonts.name();
        for (int i = 0; i < Fonts.PRESETS.length; i++) {
            final String which = Fonts.PRESETS[i];
            if (i > 0) rows.addView(line());
            rows.addView(pickRow(fontName(which), which.equals(now),
                    Fonts.SYSTEM.equals(which) ? null : which, () -> {
                        Fonts.choose(which);
                        markChanged();
                        rebuild();
                    }));
        }
        rows.addView(line());
        rows.addView(actionRow("download", Text.FONT_PICK,
                Fonts.FILE.equals(now) ? Text.FONT_FILE : null, this::pickFont));

        rows.addView(line());
        rows.addView(section(Text.EMOJI));
        String emoji = Fonts.emoji();
        List<EmojiPackManager.Pack> packs = EmojiPackManager.packs(this);
        boolean firstPack = true;
        for (EmojiPackManager.Pack pack : packs) {
            final String which = pack.id;
            if (Fonts.EMOJI_FILE.equals(which)) continue;
            if (!firstPack) rows.addView(line());
            firstPack = false;
            rows.addView(pickRow(emojiName(pack), which.equals(emoji), null, () -> {
                Fonts.chooseEmoji(this, which);
                markChanged();
                rebuild();
            }));
        }
        rows.addView(line());
        rows.addView(actionRow("download", Text.EMOJI_FILE,
                Fonts.EMOJI_FILE.equals(emoji) ? Text.EMOJI_FILE : null, this::pickEmoji));
        TextView sample = new TextView(this);
        sample.setText(Text.EMOJI_PREVIEW);
        sample.setTextColor(skin.text);
        sample.setTextSize(TypedValue.COMPLEX_UNIT_SP, 25);
        sample.setGravity(Gravity.CENTER);
        sample.setPadding(dp(16), dp(12), dp(16), dp(12));
        android.graphics.Typeface emojiPreview = Fonts.preview(this, emoji);
        if (emojiPreview != null) sample.setTypeface(emojiPreview);
        rows.addView(sample, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(64)));
        rows.addView(quiet(Text.EMOJI_NOTE));
        return rows;
    }

    /** The fonts and the emoji packs, each a tile written in itself. */
    private View fontCarousels() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = row();
        head.addView(icon("text_fields"));
        head.addView(label(Text.FONT), grow());
        TextView now = detail(fontName(Fonts.name()));
        now.setTextColor(skin.text);
        head.addView(now);
        box.addView(sized(head, 52));
        LinearLayout letters = new LinearLayout(this);
        View chosen = null;
        String font = Fonts.name();
        for (final String which : Fonts.PRESETS) {
            Typeface face = Fonts.SYSTEM.equals(which) ? Typeface.DEFAULT
                    : Fonts.ROUNDED.equals(which) ? Fonts.rounded(this) : Typeface.create(which, Typeface.NORMAL);
            View tile = typeTile(face, "\u0410\u0430", fontName(which), which.equals(font), () -> {
                Fonts.choose(which);
                markChanged();
                rebuild();
            });
            if (which.equals(font)) chosen = tile;
            letters.addView(tile);
        }
        android.widget.HorizontalScrollView one = carousel(letters);
        box.addView(one);
        centre(one, chosen);
        box.addView(actionRow("download", Text.FONT_PICK, Fonts.FILE.equals(font) ? Text.FONT_FILE : null, this::pickFont));
        box.addView(line());

        LinearLayout emojiHead = row();
        emojiHead.addView(icon("star"));
        emojiHead.addView(label(Text.EMOJI), grow());
        box.addView(sized(emojiHead, 52));
        LinearLayout faces = new LinearLayout(this);
        View chosenPack = null;
        String emoji = Fonts.emoji();
        for (EmojiPackManager.Pack pack : EmojiPackManager.packs(this)) {
            final String which = pack.id;
            if (Fonts.EMOJI_FILE.equals(which)) continue;
            View tile = typeTile(Fonts.preview(this, which), "\uD83D\uDE00\uD83D\uDC31", emojiName(pack), which.equals(emoji), () -> {
                Fonts.chooseEmoji(this, which);
                markChanged();
                rebuild();
            });
            if (which.equals(emoji)) chosenPack = tile;
            faces.addView(tile);
        }
        android.widget.HorizontalScrollView two = carousel(faces);
        box.addView(two);
        centre(two, chosenPack);
        box.addView(actionRow("download", Text.EMOJI_FILE, Fonts.EMOJI_FILE.equals(emoji) ? Text.EMOJI_FILE : null, this::pickEmoji));
        box.addView(quiet(Text.EMOJI_NOTE));
        return box;
    }

    /**
     * A sample written in its own font. Fonts passes over a view whose class
     * is called an icon, as it does TikTok's icon fonts: otherwise the chosen
     * font was put on every sample, and they all looked the same.
     */
    private static final class SampleIcon extends TextView {
        SampleIcon(Context context) { super(context); }
    }

    private View typeTile(Typeface face, String sample, String name, boolean on, final Runnable action) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(4), dp(2), dp(4), dp(2));
        TextView big = new SampleIcon(this);
        big.setText(sample);
        big.setTextColor(skin.text);
        big.setTextSize(TypedValue.COMPLEX_UNIT_SP, 26);
        if (face != null) big.setTypeface(face);
        big.setGravity(Gravity.CENTER);
        GradientDrawable back = new GradientDrawable();
        back.setCornerRadius(dp(20));
        back.setColor(on ? Design.m3TonalContainer(skin) : Design.m3SurfaceHigh(skin));
        big.setTextColor(on ? Design.m3OnTonalContainer(skin) : Design.m3OnSurface(skin));
        big.setBackground(back);
        tile.addView(big, new LinearLayout.LayoutParams(dp(76), dp(76)));
        TextView label = new TextView(this);
        label.setText(name);
        M3Type.line(label, 12, 0.4f);
        label.setTextColor(on ? skin.text : skin.muted());
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(android.text.TextUtils.TruncateAt.END);
        label.setPadding(0, dp(6), 0, 0);
        tile.addView(label, new LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT));
        tile.setOnClickListener(v -> action.run());
        Motion.press(tile);
        return tile;
    }

    private String emojiName(EmojiPackManager.Pack pack) {
        if (Fonts.SYSTEM.equals(pack.id)) return Text.EMOJI_SYSTEM;
        return pack.name;
    }

    private void pickEmoji() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, PICK_EMOJI);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    /**
     * A row that is one of several answers to one question.
     *
     * `preview` is a typeface name to write the row in, so a font can be read
     * before it is chosen; null leaves the row in the app's own.
     */
    private View pickRow(String title, boolean chosen, String preview, final Runnable action) {
        LinearLayout row = row();
        row.setPadding(edge(), 0, edge(), 0);

        TextView name = label(title);
        if (preview != null) {
            try {
                name.setTypeface(android.graphics.Typeface.create(
                        preview, android.graphics.Typeface.NORMAL));
            } catch (Throwable ignored) {
            }
        }
        row.addView(name, grow());
        if (chosen) row.addView(new Check(this, Accent.colour()));
        row.setOnClickListener(v -> action.run());
        return sized(row, 52);
    }

    private void pickFont() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("*/*");
            startActivityForResult(intent, PICK_FONT);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------- the icon

    // ------------------------------------------------------------ choosing

    /** A choice with its name over it, as one tile of the card: the name is not a tile of its own. */
    private View labeled(String words, View control) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setText(words);
        name.setTextColor(skin.muted());
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setPadding(edge() + dp(4), dp(14), edge(), 0);
        tile.addView(name);
        tile.addView(control);
        return tile;
    }

    /**
     * The tilcayo's skins as tiles to scroll through: the picture, its name and who drew it, the one
     * worn ringed. Gold is for supporters: for anybody else it is shown dimmed and says so.
     */
    private View tilcayoSkins() {
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout strip = new LinearLayout(this);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(edge(), dp(8), edge(), dp(14));
        scroll.addView(strip);
        fillTilcayoSkins(strip);
        return scroll;
    }

    private void fillTilcayoSkins(LinearLayout strip) {
        strip.removeAllViews();
        String worn = TilcayoRun.skin(this);
        boolean supporter = Mine.holds(Tester.SUPPORTER);
        for (int i = 0; i < TilcayoRun.SKINS.length; i++) {
            final String id = TilcayoRun.SKINS[i];
            boolean locked = TilcayoRun.GOLD.equals(id) && !supporter;
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(10), dp(10), dp(10), dp(10));
            GradientDrawable back = new GradientDrawable();
            back.setCornerRadius(dp(20));
            back.setColor(id.equals(worn) ? Design.m3TonalContainer(skin) : Design.m3SurfaceHigh(skin));
            tile.setBackground(back);
            android.widget.ImageView picture = new android.widget.ImageView(this);
            picture.setImageBitmap(TilcayoRun.picture(this, id));
            picture.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
            if (locked) picture.setAlpha(0.35f);
            tile.addView(picture, new LinearLayout.LayoutParams(dp(76), dp(80)));
            TextView name = new TextView(this);
            name.setText(Text.TILCAYO_SKIN_NAMES[i] + (locked ? " 🔒" : ""));
            name.setTextColor(skin.text);
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
            name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            name.setGravity(Gravity.CENTER);
            tile.addView(name);
            TextView author = new TextView(this);
            String who = TilcayoRun.AUTHORS[i];
            author.setText(who.length() > 0 ? String.format(Text.TILCAYO_SKIN_AUTHOR, who) : " ");
            author.setTextColor(skin.muted());
            author.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            author.setGravity(Gravity.CENTER);
            tile.addView(author);
            tile.setOnClickListener(v -> {
                if (locked) {
                    Toast.makeText(this, Text.TILCAYO_SKIN_LOCKED, Toast.LENGTH_LONG).show();
                    return;
                }
                TilcayoRun.setSkin(this, id);
                fillTilcayoSkins(strip);
            });
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(dp(112), LinearLayout.LayoutParams.WRAP_CONTENT);
            place.setMarginEnd(dp(10));
            strip.addView(tile, place);
        }
        boolean custom = TilcayoRun.hasCustom(this);
        boolean wearing = TilcayoRun.CUSTOM.equals(worn);
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(10), dp(10), dp(10), dp(10));
        GradientDrawable back = new GradientDrawable();
        back.setCornerRadius(dp(20));
        back.setColor(wearing ? Design.m3TonalContainer(skin) : Design.m3SurfaceHigh(skin));
        tile.setBackground(back);
        android.widget.ImageView picture = new android.widget.ImageView(this);
        picture.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        if (custom) picture.setImageBitmap(TilcayoRun.picture(this, TilcayoRun.CUSTOM));
        else {
            picture.setImageDrawable(SettingsGlyph.make("add", skin.muted()));
            picture.setPadding(dp(20), dp(20), dp(20), dp(20));
        }
        tile.addView(picture, new LinearLayout.LayoutParams(dp(76), dp(80)));
        TextView name = new TextView(this);
        name.setText(Local.of("Своя"));
        name.setTextColor(skin.text);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setGravity(Gravity.CENTER);
        tile.addView(name);
        TextView note = new TextView(this);
        note.setText("PNG");
        note.setTextColor(skin.muted());
        note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        note.setGravity(Gravity.CENTER);
        tile.addView(note);
        tile.setOnClickListener(v -> {
            if (custom && !wearing) {
                TilcayoRun.setSkin(this, TilcayoRun.CUSTOM);
                fillTilcayoSkins(strip);
            } else pickTilcayo();
        });
        tile.setOnLongClickListener(v -> {
            pickTilcayo();
            return true;
        });
        strip.addView(tile, new LinearLayout.LayoutParams(dp(112), LinearLayout.LayoutParams.WRAP_CONTENT));
    }

    private static final int PICK_TILCAYO = 0x5443;

    private void pickTilcayo() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, PICK_TILCAYO);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    /** Told which of several was picked. */
    private interface Picked { void picked(int index); }

    /**
     * Material 3 segmented buttons: one outlined row, the chosen part filled
     * and ticked. For a choice of a few, in place of a list or a window.
     */
    private View segmented(final String[] labels, int chosen, final Picked picked) {
        LinearLayout box = new LinearLayout(this);
        box.setPadding(edge(), dp(6), edge(), dp(14));
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        final TextView[] parts = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView part = new TextView(this);
            part.setGravity(Gravity.CENTER);
            part.setSingleLine(true);
            part.setEllipsize(android.text.TextUtils.TruncateAt.END);
            M3Type.line(part, 14, 0.1f);
            part.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            part.setPadding(dp(6), 0, dp(6), 0);
            parts[i] = part;
            part.setOnClickListener(v -> {
                paintSegments(parts, labels, index);
                picked.picked(index);
            });
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(0, dp(40), 1f);
            if (i > 0) place.leftMargin = -dp(1);
            row.addView(part, place);
        }
        paintSegments(parts, labels, chosen);
        box.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));
        return box;
    }

    private void paintSegments(TextView[] parts, String[] labels, int chosen) {
        for (int i = 0; i < parts.length; i++) {
            boolean on = i == chosen, first = i == 0, last = i == parts.length - 1;
            GradientDrawable back = new GradientDrawable();
            float r = dp(20);
            back.setCornerRadii(new float[] {first ? r : 0, first ? r : 0, last ? r : 0, last ? r : 0,
                    last ? r : 0, last ? r : 0, first ? r : 0, first ? r : 0});
            back.setColor(on ? accentTonal() : 0);
            back.setStroke(dp(1), skin.muted());
            parts[i].setBackground(back);
            parts[i].setTextColor(on ? skin.text : skin.muted());
            parts[i].setText(on ? "\u2713 " + labels[i] : labels[i]);
        }
    }

    /** Filter chips in a row that scrolls: for a choice of more than fit across. */
    private View chips(final String[] labels, int chosen, final Picked picked) {
        LinearLayout strip = new LinearLayout(this);
        final java.util.List<TextView> all = new java.util.ArrayList<TextView>();
        View chosenChip = null;
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            TextView chip = new TextView(this);
            chip.setText(labels[i]);
            M3Type.line(chip, 14, 0.1f);
            chip.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(16), 0, dp(16), 0);
            all.add(chip);
            if (i == chosen) chosenChip = chip;
            chip.setOnClickListener(v -> {
                paintChips(all, index);
                picked.picked(index);
            });
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(32));
            place.rightMargin = dp(8);
            strip.addView(chip, place);
        }
        paintChips(all, chosen);
        android.widget.HorizontalScrollView scroll = carousel(strip);
        strip.setPadding(edge(), dp(4), edge(), dp(14));
        centre(scroll, chosenChip);
        return scroll;
    }

    private void paintChips(java.util.List<TextView> all, int chosen) {
        for (int i = 0; i < all.size(); i++) {
            boolean on = i == chosen;
            GradientDrawable back = new GradientDrawable();
            back.setCornerRadius(dp(8));
            back.setColor(on ? accentTonal() : 0);
            if (!on) back.setStroke(dp(1), skin.muted());
            all.get(i).setBackground(back);
            all.get(i).setTextColor(on ? skin.text : skin.muted());
        }
    }

    /**
     * TikTok's feed on a phone for one card. The bar, the seek bar, the date
     * and the buttons are drawn as they are set; the screen saver and the
     * simple feed only on their own cards, or every phone came out faint.
     */
    private SettingsArt.Phone phone(String card) {
        SettingsArt.Phone art = new SettingsArt.Phone(this, skin, card)
                .burn(false, 0, true).simple(false)
                .capsule(NavBar.isEnabled()).seekbar(Seekbar.isEnabled()).date(Dates.isEnabled());
        for (int i = 0; i < 4; i++) art.rail(i, FeedRail.shown(i));
        return art;
    }

    /** The switch inside a row, to move it from somewhere else on the page. */
    private static M3Switch switchIn(View row) {
        if (row instanceof M3Switch) return (M3Switch) row;
        if (row instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) row;
            for (int i = 0; i < group.getChildCount(); i++) {
                M3Switch found = switchIn(group.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    // ------------------------------------------------------------ carousels

    /** A row that scrolls sideways, for choosing one of many by its picture. */
    private android.widget.HorizontalScrollView carousel(LinearLayout strip) {
        final android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setClipToPadding(false);
        strip.setOrientation(LinearLayout.HORIZONTAL);
        strip.setPadding(dp(10), dp(2), dp(10), dp(14));
        scroll.addView(strip);
        return scroll;
    }

    /** Brought to the middle once laid out, so the chosen one is in sight. */
    private void centre(final android.widget.HorizontalScrollView scroll, final View chosen) {
        if (chosen == null) return;
        scroll.post(() -> scroll.scrollTo(Math.max(0,
                chosen.getLeft() - (scroll.getWidth() - chosen.getWidth()) / 2), 0));
    }

    /** The launcher icons as pictures to scroll through, the chosen one ringed. */
    private View iconCarousel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = row();
        head.addView(icon("image"));
        head.addView(label(Text.ICON), grow());
        final TextView named = detail(Launcher.nameOf(Launcher.chosen()));
        named.setTextColor(skin.text);
        head.addView(named);
        box.addView(sized(head, 52));

        LinearLayout strip = new LinearLayout(this);
        final java.util.List<View> frames = new java.util.ArrayList<View>();
        View chosen = null;
        for (String which : Launcher.shown()) {
            View tile = iconTile(which, frames, named);
            if (which.equals(Launcher.chosen())) chosen = tile;
            strip.addView(tile);
        }
        // the icons from before 2.1.0, only for whoever had the mod then
        if (Launcher.legacyOffered()) {
            TextView legacy = new TextView(this);
            legacy.setText(Text.ICON_LEGACY);
            legacy.setTextColor(accentInk());
            M3Type.titleSmall(legacy);
            legacy.setGravity(Gravity.CENTER);
            legacy.setPadding(dp(14), 0, dp(6), dp(22));
            strip.addView(legacy, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT));
            for (String which : Launcher.LEGACY) {
                View tile = iconTile(which, frames, named);
                if (which.equals(Launcher.chosen())) chosen = tile;
                strip.addView(tile);
            }
        }
        android.widget.HorizontalScrollView scroll = carousel(strip);
        box.addView(scroll);
        centre(scroll, chosen);
        return box;
    }

    private View iconTile(final String which, final java.util.List<View> frames, final TextView named) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(4), dp(2), dp(4), dp(2));
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        frame.setPadding(dp(4), dp(4), dp(4), dp(4));
        frame.setTag(which);
        ImageView picture = new ImageView(this);
        Bitmap shot = Launcher.preview(which);
        if (shot != null) picture.setImageBitmap(shot);
        picture.setScaleType(ImageView.ScaleType.CENTER_CROP);
        picture.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override
            public void getOutline(View view, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), dp(16));
            }
        });
        picture.setClipToOutline(true);
        frame.addView(picture, new android.widget.FrameLayout.LayoutParams(dp(60), dp(60)));
        // wrapped, or the column stretched it to the label's width and the ring came out oblong
        tile.addView(frame, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frames.add(frame);
        TextView name = new TextView(this);
        name.setText(Launcher.nameOf(which));
        M3Type.line(name, 12, 0.4f);
        name.setGravity(Gravity.CENTER);
        name.setMaxLines(2);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setPadding(0, dp(4), 0, 0);
        name.setTag("name");
        tile.addView(name, new LinearLayout.LayoutParams(dp(80), ViewGroup.LayoutParams.WRAP_CONTENT));
        ring(frames, Launcher.chosen());
        tile.setOnClickListener(v -> {
            Launcher.choose(this, which);
            ring(frames, which);
            named.setText(Launcher.nameOf(which));
        });
        Motion.press(tile);
        return tile;
    }

    /** The chosen one ringed in the accent and named in full colour; the rest quiet. */
    private void ring(java.util.List<View> frames, String chosen) {
        for (View frame : frames) {
            boolean on = chosen.equals(frame.getTag());
            GradientDrawable ring = new GradientDrawable();
            ring.setCornerRadius(dp(20));
            ring.setColor(0);
            if (on) ring.setStroke(dp(3), Accent.colour());
            frame.setBackground(ring);
            View tile = (View) frame.getParent();
            if (tile instanceof ViewGroup) {
                View name = ((ViewGroup) tile).findViewWithTag("name");
                if (name instanceof TextView) ((TextView) name).setTextColor(on ? skin.text : skin.muted());
            }
        }
    }

    /** narezany's profile with the avatar in the chosen shape, and the shapes to choose from under it. */
    private View avatarShapes() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        final SettingsArt.Profile art = new SettingsArt.Profile(this, skin);
        box.addView(art);
        LinearLayout head = row();
        head.addView(icon("account_circle"));
        head.addView(label(Text.AVATAR_SHAPE), grow());
        final TextView named = detail(AvatarShape.nameOf(AvatarShape.chosen()));
        named.setTextColor(skin.text);
        head.addView(named);
        box.addView(sized(head, 52));

        LinearLayout strip = new LinearLayout(this);
        final java.util.List<View> chips = new java.util.ArrayList<View>();
        View chosen = null;
        for (final String shape : AvatarShape.ALL) {
            LinearLayout chip = new LinearLayout(this);
            chip.setOrientation(LinearLayout.VERTICAL);
            chip.setGravity(Gravity.CENTER_HORIZONTAL);
            chip.setPadding(dp(10), dp(10), dp(10), dp(8));
            chip.setTag(shape);
            ImageView picture = new ImageView(this);
            picture.setTag("picture");
            chip.addView(picture, new LinearLayout.LayoutParams(dp(36), dp(36)));
            TextView name = new TextView(this);
            name.setText(AvatarShape.nameOf(shape));
            M3Type.line(name, 12, 0.4f);
            name.setGravity(Gravity.CENTER);
            name.setMaxLines(2);
            name.setTag("name");
            name.setPadding(0, dp(6), 0, 0);
            // a width of its own: wrapped to the word, letter spacing cut the last letter off
            chip.addView(name, new LinearLayout.LayoutParams(dp(76), ViewGroup.LayoutParams.WRAP_CONTENT));
            chips.add(chip);
            if (shape.equals(AvatarShape.chosen())) chosen = chip;
            chip.setOnClickListener(v -> {
                if (shape.equals(AvatarShape.chosen())) return;
                AvatarShape.choose(this, shape);
                art.shape(shape);
                named.setText(AvatarShape.nameOf(shape));
                shapeChips(chips);
                // a picture already cut keeps its shape until it is cut again
                markChanged();
            });
            Motion.press(chip);
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            place.rightMargin = dp(4);
            strip.addView(chip, place);
        }
        shapeChips(chips);
        android.widget.HorizontalScrollView scroll = carousel(strip);
        box.addView(scroll);
        centre(scroll, chosen);
        box.addView(liveToggleRow("animation", Text.AVATAR_SPIN, AvatarShape.spins(), on -> {
            AvatarShape.setSpin(this, on);
            art.invalidate();
        }));
        return box;
    }

    private void shapeChips(java.util.List<View> chips) {
        String now = AvatarShape.chosen();
        for (View chip : chips) {
            boolean on = now.equals(chip.getTag());
            GradientDrawable back = new GradientDrawable();
            back.setCornerRadius(dp(18));
            back.setColor(on ? accentTonal() : 0);
            chip.setBackground(back);
            View picture = chip.findViewWithTag("picture");
            if (picture instanceof ImageView) ((ImageView) picture).setImageBitmap(
                    AvatarShape.picture((String) chip.getTag(), dp(36), on ? Accent.colour() : skin.muted()));
            View name = chip.findViewWithTag("name");
            if (name instanceof TextView) ((TextView) name).setTextColor(on ? skin.text : skin.muted());
        }
    }


    /**
     * What a text colour and a background colour may be.
     *
     * Two ramps rather than one palette: what a background wants is a set of
     * near-blacks and near-whites, and what text wants is the other end. The
     * accent's own dots are bright colours and would be no use for either.
     */
    private static final int[] DARKS = {
            0xFF000000, 0xFF0B0B0F, 0xFF121212, 0xFF161823, 0xFF1B1B1B,
            0xFF0D1B2A, 0xFF12232E, 0xFF1A1423, 0xFF14261C, 0xFF241A1A,
    };

    private static final int[] LIGHTS = {
            0xFFFFFFFF, 0xFFF6F6F6, 0xFFEDEDED, 0xFFE8E4DA, 0xFFDCDCDC,
            0xFFCFD8DC, 0xFFB0B8C4, 0xFF8A8A8A, 0xFF5A5A5A, 0xFF2E2E2E,
    };


    private interface ColourPicked { void set(int colour); }

    private View appearanceColourRow(final String role) {
        final int selected = AppearanceColors.ACCENT.equals(role)
                ? Accent.colour() : AppearanceColors.get(role);
        LinearLayout row = row();
        row.setPadding(edge(), 0, edge(), 0);
        row.addView(label(AppearanceColors.label(role)), grow());
        row.addView(new Dot(this, selected == 0 ? skin.muted() : selected, false));
        TextView value = detail(selected == 0 ? "TikTok" : String.format(Locale.US,
                "#%06X", selected & 0xFFFFFF));
        value.setTextColor(skin.muted());
        LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        valueParams.leftMargin = dp(10);
        row.addView(value, valueParams);
        row.setOnClickListener(v -> askColour(AppearanceColors.label(role),
                selected == 0 ? Accent.TIKTOK : selected, colour -> {
                    AppearanceColors.set(role, colour);
                    markChanged();
                    rebuild();
                }));
        return sized(row, 52);
    }

    private void askColour(String title, int initial, ColourPicked picked) {
        Panel panel = Panel.with(this,skin,title);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        final View sample = new View(this);
        GradientDrawable sampleFill = new Design.FixedGradient();
        sampleFill.setCornerRadius(dp(14));
        sampleFill.setColor(initial | 0xFF000000);
        sample.setBackground(sampleFill);
        LinearLayout.LayoutParams sampleParams = new LinearLayout.LayoutParams(dp(56), dp(28));
        sampleParams.gravity = Gravity.CENTER_HORIZONTAL;
        sampleParams.bottomMargin = dp(8);
        content.addView(sample, sampleParams);
        final AccentColourPicker picker = new AccentColourPicker(this, initial | 0xFF000000);
        content.addView(picker, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(238)));
        panel.view(content);
        EditText input = panel.field("#RRGGBB");
        input.setText(String.format(Locale.US, "#%06X", initial & 0xFFFFFF));
        final boolean[] quiet = {false};
        picker.onColourChanged(colour -> {
            sampleFill.setColor(colour);
            if (quiet[0]) return;
            quiet[0] = true;
            input.setText(String.format(Locale.US, "#%06X", colour & 0xFFFFFF));
            input.setSelection(input.length());
            quiet[0] = false;
        });
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(android.text.Editable s) {
                if (quiet[0]) return;
                String text = s.toString().trim();
                if (!text.matches("#?[0-9A-Fa-f]{6}")) return;
                quiet[0] = true;
                picker.setColour(android.graphics.Color.parseColor(text.startsWith("#") ? text : "#" + text));
                quiet[0] = false;
            }
        });
        panel.primaryKeepOpen(getString(android.R.string.ok), () -> {
                    String text = input.getText().toString().trim();
                    if (!text.matches("#?[0-9A-Fa-f]{6}")) {
                        input.setError(Local.of("Укажите цвет в формате #RRGGBB"));
                        return;
                    }
                    picked.set(android.graphics.Color.parseColor(text.startsWith("#") ? text : "#" + text));
                    panel.close();
                });
        panel.quiet(Text.CANCEL,null); panel.show();
    }

    /** Keep theme presets together in one menu row instead of three buttons. */
    private void chooseThemePreset() {
        final String[] choices = {Text.THEME_PRESET_DARK, Text.THEME_PRESET_BLUE,
                Text.THEME_PRESET_VICE + NewChip.MARK, Text.THEME_RESET};
        // the one that is on is ticked; with none on, "TikTok's own" is
        int on = Themes.currentPreset();
        new ModDialog.Builder(this, skin)
                .setTitle(Text.THEME_PRESETS)
                .setSingleChoiceItems(choices, on < 0 ? choices.length - 1 : on, (dialog, index) -> {
                    if (index <= 2) Themes.preset(index);
                    else Themes.reset();
                    dialog.dismiss();
                    markChanged();
                    rebuild();
                })
                .setNegativeButton(Text.CANCEL, null)
                .show();
    }

    private void chooseNumberStyle() {
        new ModDialog.Builder(this, skin)
                .setTitle(Local.of("Формат чисел"))
                .setSingleChoiceItems(NumberStyle.names(), NumberStyle.style(), (dialog, index) -> {
                    dialog.dismiss();
                    NumberStyle.setStyle(index);
                    rebuild();
                })
                .setNegativeButton(Text.CANCEL, null)
                .show();
    }

    private void chooseAppLockMethod() {
        String[] choices = {Local.of(AppLock.METHODS[AppLock.SYSTEM]), Local.of(AppLock.METHODS[AppLock.CODE])};
        new ModDialog.Builder(this, skin)
                .setTitle(Local.of("Способ разблокировки"))
                .setSingleChoiceItems(choices, AppLock.method(), (dialog, index) -> {
                    dialog.dismiss();
                    if (index == AppLock.method()) return;
                    if (index == AppLock.CODE) {
                        AppLock.choosePin(this, this::rebuild);
                    } else if ((AppLock.app() || AppLock.chats()) && !AppLock.possible(this)) {
                        Screen.say(Local.of("Для этого способа нужна блокировка экрана на Android 9 или новее"));
                    } else {
                        AppLock.clearPin();
                        rebuild();
                    }
                })
                .setNegativeButton(Text.CANCEL, null)
                .show();
    }

    private void chooseAccentColour() {
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(20), dp(8), dp(20), dp(8));
        final AccentColourPicker picker = new AccentColourPicker(this, Accent.colour());
        final View sample = new View(this);
        LinearLayout.LayoutParams sampleParams = new LinearLayout.LayoutParams(dp(56), dp(28));
        sampleParams.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(sample, sampleParams);
        content.addView(picker, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(238)));
        picker.onColourChanged(colour -> sample.setBackgroundColor(colour));
        sample.setBackgroundColor(Accent.colour());
        android.widget.HorizontalScrollView extras=new android.widget.HorizontalScrollView(this);extras.setHorizontalScrollBarEnabled(false);LinearLayout strip=new LinearLayout(this);strip.setOrientation(LinearLayout.HORIZONTAL);strip.setPadding(0,dp(8),0,dp(8));
        final java.util.List<Dot> extraDots=new java.util.ArrayList<>();for(int colour:new int[]{0xFFFFA726,0xFF44D65B,0xFFAA45EE,0xFFF343C9,0xFF405FE8,0xFF35B8E5,0xFFFA4654}){Dot dot=new Dot(this,colour,colour==Accent.colour());extraDots.add(dot);dot.setContentDescription(String.format(Locale.ROOT,"#%06X",colour&0xffffff));Motion.touch(dot);dot.setOnClickListener(v->{picker.setColour(colour);for(Dot other:extraDots)other.choose(other==dot,true);});LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(44),dp(44));size.rightMargin=dp(8);strip.addView(dot,size);}extras.addView(strip);content.addView(extras);
        new ModDialog.Builder(this, skin).setTitle(Text.ACCENT_PICKER)
                .setView(content).setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(android.R.string.ok, (dialog, which) -> {
                    Accent.setCustom(picker.colour());
                    if(accentCustomSwatch!=null)accentCustomSwatch.reveal(picker.colour());
                    markChanged();
                    if(rebuildQueued)column.removeCallbacks(delayedRebuild);rebuildQueued=true;column.postDelayed(delayedRebuild,260L);
                }).show();
    }

    private View palette() {
        android.widget.HorizontalScrollView scroll=new android.widget.HorizontalScrollView(this);
        scroll.setHorizontalScrollBarEnabled(false);scroll.setClipToPadding(false);
        LinearLayout strip=new LinearLayout(this);strip.setOrientation(LinearLayout.HORIZONTAL);strip.setPadding(dp(16),dp(12),dp(16),dp(16));
        int[] colours=Accent.palette();final java.util.List<Dot> swatches=new java.util.ArrayList<>();
        for(int colour:colours){Dot dot=new Dot(this,colour,!Accent.isMaterial()&&colour==Accent.colour());swatches.add(dot);Motion.touch(dot);
            dot.setContentDescription(String.format(Locale.US,"#%06X",colour&0xFFFFFF));
            dot.setOnClickListener(v->{Accent.set(colour);for(Dot swatch:swatches)swatch.choose(swatch.fill.getColor()==colour,true);if(accentCustomSwatch!=null)accentCustomSwatch.choose(false,true);markChanged();rebuildAfterSwitchAnimation();});
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(dp(48),dp(48));size.rightMargin=dp(8);strip.addView(dot,size);
        }
        int custom=Accent.custom();
        Dot picker=new Dot(this,custom==0?Accent.colour():custom,custom!=0 && !Accent.isMaterial() && custom==Accent.colour());
        if(custom==0)picker.fill.setShader(new android.graphics.SweepGradient(dp(24),dp(24),new int[]{0xFFE53935,0xFFFFB300,0xFF43A047,0xFF00ACC1,0xFF1E88E5,0xFF8E24AA,0xFFE53935},null));
        accentCustomSwatch=picker;Motion.touch(picker);picker.setContentDescription(Text.ACCENT_PICKER);picker.setOnClickListener(v->chooseAccentColour());
        strip.addView(picker,new LinearLayout.LayoutParams(dp(48),dp(48)));scroll.addView(strip);return scroll;
    }

    /**
     * A Material icon, tinted to whatever this screen turned out to be.
     *
     * Decoded once per name and kept: the settings screen is rebuilt on every
     * tap, and decoding a dozen pngs each time would be felt.
     */
    private View icon(String name) {
        return icon(name, false, 40);
    }

    /** The shapes the first icons of the main list get; the rest are picked by name. */
    private static final java.util.Map<String, Integer> SHAPES = new java.util.HashMap<String, Integer>();
    static {
        SHAPES.put("palette", Expressive.COOKIE9);
        SHAPES.put("group", Expressive.CLOVER4);
        SHAPES.put("play_circle", Expressive.SUNNY);
        SHAPES.put("tune", Expressive.FLOWER6);
        SHAPES.put("info", Expressive.PENTAGON);
        SHAPES.put("extension", Expressive.COOKIE7);
        SHAPES.put("chat", Expressive.BURST12);
    }

    private static int shapeFor(String name) {
        Integer fixed = SHAPES.get(name);
        return fixed != null ? fixed : (name.hashCode() & 0x7FFFFFFF) % Expressive.KINDS;
    }

    /**
     * An icon inside an expressive shape.
     *
     * A toggle's shape is quiet when it is off and fills with the accent, turning
     * by a lobe, when it is on; anything else is a tonal shape that stays put.
     */
    private View icon(String name, boolean toggle, int sizeDp) {
        if (Design.glass()) return iosIcon(name);
        if (Design.fluent()) {
            ImageView plain = new ImageView(this);
            int mono = Expressive.mix(skin.text, skin.card, 0.1f);
            android.graphics.drawable.Drawable glyph = name.equals("search") ? new Expressive.Magnifier(mono) : SettingsGlyph.make(name, mono);
            if (glyph == null) { Bitmap picture = pictureFor(name); if (picture != null) glyph = new android.graphics.drawable.BitmapDrawable(getResources(), picture); }
            plain.setImageDrawable(glyph);
            plain.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(dp(20), dp(20));
            at.leftMargin = dp(4);
            at.rightMargin = dp(18);
            plain.setLayoutParams(at);
            return plain;
        }
        if (!Design.frosted()) {
            // Material 3: a plain 24dp symbol in the on-surface-variant colour, no shape under it
            android.graphics.drawable.Drawable plain = name.equals("search")
                    ? new Expressive.Magnifier(iconInk()) : SettingsGlyph.make(name, iconInk());
            if (plain != null) {
                android.widget.ImageView view = new android.widget.ImageView(this);
                view.setImageDrawable(plain);
                view.setScaleType(android.widget.ImageView.ScaleType.CENTER_INSIDE);
                int pad = dp(Math.max(0, (Math.min(sizeDp, 40) - 24) / 2));
                view.setPadding(pad, pad, pad, pad);
                LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(Math.min(sizeDp, 40)), dp(Math.min(sizeDp, 40)));
                size.leftMargin = dp(4);
                size.rightMargin = dp(16);
                view.setLayoutParams(size);
                return view;
            }
        }
        android.graphics.drawable.Drawable vector = name.equals("search")
                ? new Expressive.Magnifier(0xFFFFFFFF) : SettingsGlyph.make(name, 0xFFFFFFFF);
        if (vector == null) {
            Bitmap picture = pictureFor(name);
            if (picture != null) vector = new android.graphics.drawable.BitmapDrawable(getResources(), picture);
        }
        int accent = Accent.colour();
        int tonal = accentTonal();
        int ink = accentInk();
        Expressive.Badge badge = toggle
                ? new Expressive.Badge(this, shapeFor(name), vector, sizeDp,
                        Expressive.mix(skin.card, skin.text, 0.14f), accent, skin.muted(), onAccent())
                : new Expressive.Badge(this, shapeFor(name), vector, sizeDp, tonal, tonal, ink, ink);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        size.rightMargin = dp(Design.frosted() ? 16 : 12);
        badge.setLayoutParams(size);
        return badge;
    }

    private Bitmap pictureFor(String name) {
        Bitmap bitmap = ICONS.get(name);
        if (bitmap == null) {
            try {
                String data = Icons.PNG.get(name);
                if (data != null) {
                    byte[] png = android.util.Base64.decode(data, android.util.Base64.DEFAULT);
                    bitmap = android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length);
                    if (bitmap != null) ICONS.put(name, bitmap);
                }
            } catch (Throwable ignored) {
            }
        }
        return bitmap;
    }

    private static final java.util.Map<String, Bitmap> ICONS =
            new java.util.HashMap<String, Bitmap>();

    /** What is set by a setting: one line and a switch, wherever it lives. */
    private interface Setting {
        void set(boolean on);
    }

    private View toggleRow(String picture, String title, boolean on, final Setting setting) {
        return toggleRow(picture,title,on,setting,true);
    }

    private View liveToggleRow(String picture, String title, boolean on, final Setting setting) {
        return toggleRow(picture,title,on,setting,false);
    }

    private View toggleRow(String picture, String title, boolean on, final Setting setting,
                           final boolean requiresRestart) {
        LinearLayout row = row();
        final View lead = icon(picture, true, 40);
        if (lead instanceof Expressive.Badge) ((Expressive.Badge) lead).set(on, false);
        row.addView(lead);
        row.addView(label(title), grow());

        settingTargets.put(title,row);
        final M3Switch toggle = new M3Switch(this);
        toggle.colours(Accent.colour(), skin.muted(), skin.card);
        toggle.setContentDescription(title);
        toggle.setChecked(on);
        toggle.setOnChanged(checked -> {
            if (lead instanceof Expressive.Badge) ((Expressive.Badge) lead).set(checked, true);
            setting.set(checked);
            if (requiresRestart) markChanged();
        });
        row.addView(toggle);

        row.setOnClickListener(v -> {
            toggle.performClick();
        });
        return sized(row, 48);
    }

    /**
     * An identifier, and a tap to copy it.
     *
     * The long one does not fit on a phone, so what is shown is the ends of it
     * and what is copied is all of it.
     */
    /**
     * A switch with a word beside it saying not to trust it yet.
     *
     * The only thing in the mod that acts on its own and the only one that
     * sends anything, so it says so on the row rather than in a note nobody
     * reads.
     */
    private View betaRow(String picture, String title, boolean on, final Setting setting) {
        LinearLayout row = row();
        final View lead = icon(picture, true, 40);
        if (lead instanceof Expressive.Badge) ((Expressive.Badge) lead).set(on, false);
        row.addView(lead);
        row.addView(label(title), grow());

        TextView beta = new TextView(this);
        beta.setText(Text.BETA);
        beta.setTextColor(onAccent());
        beta.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        beta.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        beta.setPadding(dp(8), dp(3), dp(8), dp(3));
        GradientDrawable chip = new GradientDrawable();
        chip.setColor(Accent.colour());
        chip.setCornerRadius(dp(12));
        beta.setBackground(chip);
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        place.leftMargin = dp(8);
        row.addView(beta, place);

        final M3Switch toggle = new M3Switch(this);
        toggle.colours(Accent.colour(), skin.muted(), skin.card);
        toggle.setChecked(on);
        toggle.setOnChanged(checked -> {
            if (lead instanceof Expressive.Badge) ((Expressive.Badge) lead).set(checked, true);
            setting.set(checked);
            markChanged();
        });
        LinearLayout.LayoutParams togglePlace = new LinearLayout.LayoutParams(dp(52), dp(32));
        togglePlace.leftMargin = dp(10);
        row.addView(toggle, togglePlace);
        return sized(row, 52);
    }

    private View stickerHead() {
        LinearLayout row = row();
        row.addView(icon("star"));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(Text.STREAK_STICKER));
        int many = Streaks.offered().size();
        text.addView(detail(many == 0 ? Text.STREAK_NOTHING : String.valueOf(many)));
        row.addView(text, grow());

        row.addView(disclosure(streakOpen,"streakOpen"));

        row.setOnClickListener(v -> {
            disclosureKey = "streakOpen";
            streakOpen = !streakOpen;
            rebuildAfterReveal(streakOpen);
        });
        return sized(row, 60);
    }

    /** The stickers the app has drawn so far, as something to point at. */
    private View stickerChoices() {
        LinearLayout rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        rows.setPadding(dp(16), dp(10), dp(16), dp(14));

        FavouriteStickers.load(()->{if(!isFinishing())rebuild();});
        java.util.List<String> ids = Streaks.offered();
        if (ids.isEmpty()) {
            rows.addView(quiet(Text.STREAK_NOTHING));
            return rows;
        }

        String chosen = Streaks.chosen();
        LinearLayout line = null;
        for (int i = 0; i < ids.size() && i < 120; i++) {
            if (i % 5 == 0) {
                line = new LinearLayout(this);
                line.setOrientation(LinearLayout.HORIZONTAL);
                line.setPadding(0, dp(5), 0, dp(5));
                rows.addView(line);
            }
            final String id = ids.get(i);
            View one = stickerTile(id, id.equals(chosen));
            LinearLayout.LayoutParams size =
                    new LinearLayout.LayoutParams(dp(52), dp(52), 1f);
            line.addView(one, size);
        }
        return rows;
    }

    private View stickerTile(final String id, boolean chosen) {
        ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setPadding(dp(4), dp(4), dp(4), dp(4));
        if (chosen) {
            GradientDrawable ring = new GradientDrawable();
            ring.setColor(0x00000000);
            ring.setStroke(dp(2), Accent.colour());
            ring.setCornerRadius(dp(10));
            view.setBackground(ring);
        }
        final java.lang.ref.WeakReference<ImageView> target=new java.lang.ref.WeakReference<ImageView>(view);
        Bitmap picture = Streaks.thumbnail(this, id,()->{
            ImageView tile=target.get();if(tile!=null && tile.isAttachedToWindow()){
                Bitmap loaded=Streaks.thumbnail(tile.getContext(),id);if(loaded!=null)tile.setImageBitmap(loaded);
            }
        });
        if (picture != null) view.setImageBitmap(picture);
        view.setOnClickListener(v -> {
            Streaks.choose(id);
            rebuild();
        });
        return view;
    }

    /** A row that does something at once, rather than setting anything. */
    private View actionRow(String picture, String title, String detail, final Runnable action) {
        LinearLayout row = row();
        row.addView(icon(picture));
        boolean value = detail != null && detail.length() <= 14;

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        if (NewChip.marked(title)) {
            // a title with a NEW plate beside it
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            line.setGravity(Gravity.CENTER_VERTICAL);
            line.addView(label(NewChip.plain(title)));
            LinearLayout.LayoutParams chipWhere = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            chipWhere.leftMargin = dp(8);
            line.addView(NewChip.make(this), chipWhere);
            text.addView(line);
        } else {
            text.addView(label(title));
        }
        if (detail != null && !value) text.addView(detail(detail));
        row.addView(text, grow());

        if (value) {
            TextView shown = detail(detail);
            shown.setGravity(Gravity.CENTER_VERTICAL);
            shown.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);shown.setPadding(dp(8), 0, dp(6), 0);
            row.addView(shown);
        }
        if (Design.frosted()) {
            ImageView chevron = new ImageView(this);
            chevron.setImageDrawable(SettingsGlyph.make("chevron_right", skin.muted()));
            row.addView(chevron, new LinearLayout.LayoutParams(dp(24), dp(24)));
        }

        row.setOnClickListener(v -> action.run());
        return sized(row, detail == null || value ? 48 : 60);
    }

    /**
     * What this is and what it was built from, at the very bottom.
     *
     * Small and grey on purpose: nobody needs it until something has gone
     * wrong, and then it is the first thing anybody will ask for.
     */
    private View versions() {
        TextView view = new TextView(this);
        // the author and the licence live here as well: the licence asks that
        // a fork keep this line and the card that asks for support, rather
        // than moving the name into print nobody reads
        // a named update reads "KitsuneT Fun Update (2.2.1)": a name is easier to remember than numbers
        String mod = Version.NAME.length() > 0 ? Version.NAME + " (" + Version.MOD + ")" : Version.MOD;
        view.setText((Version.LITE ? "KitsuneT Lite " : "KitsuneT ") + mod
                + (Version.LITE ? " beta  ·  TikTok Lite " : "  ·  TikTok ") + Version.TIKTOK
                + "\n" + Text.FORK_NOTE + "\n" + Text.MADE_BY);
        view.setTextColor(skin.muted());
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(20), dp(24), dp(20), dp(8));
        return view;
    }

    private View idRow(String title, final String value) {
        LinearLayout row = row();
        row.addView(icon("fingerprint"));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(title));

        TextView shown = detail(value == null ? Text.ACCOUNT_UNKNOWN : shorten(value));
        if (value != null) shown.setTextColor(skin.text);
        text.addView(shown);
        row.addView(text, grow());

        if (value != null) {
            row.addView(away());
            row.setOnClickListener(v -> copy(title, value));
        }
        return sized(row, 60);
    }

    private static String shorten(String value) {
        if (value.length() <= 26) return value;
        return value.substring(0, 14) + "…" + value.substring(value.length() - 8);
    }

    // ----------------------------------------------------------- the plugins

    private void showPluginAdd(){
        Panel panel=Panel.with(this,skin,Local.of("Добавить плагин"));
        panel.primary(Local.of("Создать из кнопок"),()->ScriptPlugins.edit(this,ScriptPlugins.SAMPLE,this::rebuild));
        panel.quiet(Local.of("Вставить JSON"),()->ScriptPlugins.edit(this,"",this::rebuild));
        panel.quiet(Local.of("Установить файл .mtp"),this::pickPlugin);
        panel.quiet(Local.of("Магазин"),()->startActivity(new Intent(this,StoreActivity.class)));
        panel.quiet(Local.of("Документация"),()->startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(DOCS_PLUGINS))));
        panel.quiet(Text.CLOSE,null);panel.show();
    }

    private static final int PICK_PLUGIN = 0x4D50;  // "MP"

    /**
     * What plugins put into the settings: one block per switched-on plugin,
     * under its own name, in the same rows the mod's own settings use.
     */


    private View pluginSettingRow(final Plugins.Row item,
                                  final android.content.SharedPreferences store) {
        switch (item.kind) {
            case Plugins.Row.SECTION:
                return caption(item.title);
            case Plugins.Row.TOGGLE:
                return toggleRow("extension", item.title,
                        store.getBoolean(item.key, item.def != 0),
                        on -> {store.edit().putBoolean(item.key, on).apply();Plugins.settingsChanged(item.plugin,item.key);});
            case Plugins.Row.CHOICE: {
                final String[] options = item.options;
                if (options == null || options.length == 0) return null;
                int now = Math.max(0, Math.min(options.length - 1,
                        store.getInt(item.key, item.def)));
                return actionRow("tune", item.title, options[now], () ->
                        new ModDialog.Builder(this, skin)
                                .setTitle(item.title)
                                .setSingleChoiceItems(options,
                                        Math.max(0, Math.min(options.length - 1,
                                                store.getInt(item.key, item.def))),
                                        (dialog, which) -> {
                                            store.edit().putInt(item.key, which).apply();
                                            Plugins.settingsChanged(item.plugin,item.key);
                                            markChanged();
                                            dialog.dismiss();
                                            rebuild();
                                        })
                                .show());
            }
            case Plugins.Row.SLIDER: {
                int now = Math.max(item.min, Math.min(item.max,
                        store.getInt(item.key, item.def)));
                return slider(item.title, now - item.min, item.max - item.min, item.min, "",
                        value -> {
                            store.edit().putInt(item.key, value + item.min).apply();
                            Plugins.settingsChanged(item.plugin,item.key);
                            markChanged();
                        });
            }
            default:
                return actionRow("extension", item.title, item.detail, () -> {
                    try {
                        if (item.action != null) item.action.tapped();
                    } catch (Throwable error) {
                        Diary.note("plugin " + item.plugin + ": " + error);
                    }
                });
        }
    }

    private View installRow() {
        LinearLayout row = row();
        row.addView(icon("extension"));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(Text.PLUGIN_INSTALL));
        text.addView(detail(Text.PLUGIN_INSTALL_NOTE));
        row.addView(text, grow());

        TextView plus = new TextView(this);
        plus.setText("+");
        plus.setTextColor(Accent.colour());
        plus.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        plus.setPadding(dp(12), 0, 0, 0);
        row.addView(plus);

        row.setOnClickListener(v -> pickPlugin());
        return sized(row, 60);
    }

    /**
     * One installed plugin: what it says about itself, and a switch.
     *
     * Not `sized()` like the other rows -- a description is as tall as it is,
     * and a plugin whose author wrote two sentences should not have the second
     * one clipped.
     */
    private View pluginRow(final Plugins.Info info) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12), dp(8), dp(12), dp(8));

        Bitmap icon = info.icon();
        if (icon != null) {
            ImageView view = new ImageView(this);
            view.setImageBitmap(icon);
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams size =
                    new LinearLayout.LayoutParams(dp(40), dp(40));
            size.rightMargin = dp(14);
            row.addView(view, size);
        } else {
            LinearLayout.LayoutParams size =
                    new LinearLayout.LayoutParams(dp(40), dp(40));
            size.rightMargin = dp(14);
            row.addView(new Dot(this, Accent.colour(), false), size);
        }

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(info.name + "  " + info.version));

        String by = info.author;
        if (!info.description.isEmpty()) by = by + "  ·  " + info.description;
        text.addView(detail(by));
        if (info.trouble != null) text.addView(detail(info.trouble));
        long stalled = Lag.cost(info.id);
        if (stalled >= 1000L) {
            TextView slow = detail(Local.of("Тормозит приложение: подвисаний за этот запуск") + " " + (stalled + 500L) / 1000L + " " + Local.of("с"));
            slow.setTextColor(0xFFE57373);
            text.addView(slow);
        }
        if(info.safety!=null&&!info.safety.isEmpty())text.addView(detail(Local.of("Удерживайте для действий")));
        row.addView(text, grow());

        final M3Switch toggle = new M3Switch(this);
        toggle.colours(Accent.colour(), skin.muted(), skin.card);
        toggle.setChecked(Plugins.isEnabled(info.id));
        // a plugin that failed to start can still be switched off, and tried again
        toggle.setEnabled(true);
        toggle.setOnChanged(checked -> {
            activatePlugin(info,checked);
        });
        row.addView(toggle);

        row.setOnClickListener(v -> openPluginSettings(info));
        Motion.press(row);
        row.setOnLongClickListener(v -> {
            Panel actions=Panel.with(this,skin,info.name).compact();
            actions.primary(Local.of("Редактировать"),()->PluginEditorActivity.binary(this,info.id));
            actions.quiet(Local.of("Удалить с устройства"),()->askToRemove(info));
            if(AdminAccess.current())actions.quiet(Local.of("Управление магазином"),()->PluginAdmin.show(this));
            actions.quiet(Text.CLOSE,null);actions.show();
            return true;
        });
        return row;
    }

    private void activatePlugin(final Plugins.Info info,boolean enabled){
        // A plugin's hooks are in TikTok from the moment it starts, and stay there after it is told to
        // stop: on or off, it only takes hold with a restart. The plugins said so themselves, in a line
        // of text; this offers the same button every other such setting does.
        if(!enabled){Net.away("plugin stop",()->{Plugins.setEnabled(info.id,false);runOnUiThread(()->{if(!isFinishing()){markChanged();rebuild();}});});return;}
        // on is on: what the plugin reaches for was shown when it was installed, and is one tap away
        Net.away("plugin start",()->{Plugins.setEnabled(info.id,true);runOnUiThread(()->{if(!isFinishing()){markChanged();rebuild();}});});
    }

    private void openPluginSettings(final Plugins.Info info) {
        if(Plugins.isEnabled(info.id) && Plugins.openSettings(info.id,this))return;
        Panel panel=Panel.with(this,skin,info.name);
        if(info.safety!=null&&!info.safety.isEmpty())panel.text(info.safety);
        LinearLayout body=new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        android.content.SharedPreferences store=getSharedPreferences("kitsunet_plugin_"+info.id,MODE_PRIVATE);
        int count=0;
        if(Plugins.isEnabled(info.id)) for(Plugins.Row item:Plugins.rows()) {
            if(!info.id.equals(item.plugin))continue;
            try { View control=pluginSettingRow(item,store); if(control!=null){body.addView(control);count++;} }
            catch(Throwable error){Diary.note("plugin settings "+info.id+": "+error);}
        }
        if(count==0){
            if(!Plugins.isEnabled(info.id))panel.text(Local.of("Включите плагин, чтобы открыть его настройки."));
            else if(Plugins.isRunning(info.id))panel.text(Local.of("Плагин не предоставил настройки. Версия ")+info.version);
            else{
                String why=Plugins.problem(info.id);
                panel.text(why!=null?Local.of("Плагин включён, но не запущен: ")+why:Local.of("Плагин включён, но ещё не запущен в этом сеансе."));
                panel.primary(Local.of("Запустить заново"),()->Net.away("plugin revive",()->{
                    final boolean ok=Plugins.revive(info.id);
                    runOnUiThread(()->{if(isFinishing())return;rebuild();if(ok)openPluginSettings(info);});
                }));
            }
        }else panel.view(body);
        panel.quiet(Local.of("Назад"),null).show();
    }

    private void pickPlugin() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            // .mtp is nobody's registered type, so the picker is shown everything
            intent.setType("*/*");
            startActivityForResult(intent, PICK_PLUGIN);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null) return;
        Uri source = data.getData();
        if (source == null) return;

        if (request == CREATE_BACKUP) {
            Screen.progress(Text.BACKUP_WRITING, 0);
            Net.away("backup", () -> {
                boolean done = Backup.write(this, source);
                if (done) Screen.progressDone(); else Screen.progressGone();
                runOnUiThread(() -> Screen.say(done ? Text.BACKUP_DONE : Text.BACKUP_FAILED));
            });
            return;
        }
        if (request == PICK_BACKUP) {
            reviewBackup(source);
            return;
        }
        if (request == PICK_TILCAYO) {
            Net.away("tilcayo picture", () -> {
                boolean done = TilcayoRun.takeCustom(getApplicationContext(), source);
                runOnUiThread(() -> {
                    if (!done) Toast.makeText(this, Local.of("Не получилось открыть картинку"), Toast.LENGTH_LONG).show();
                    markChanged();
                    rebuild();
                });
            });
            return;
        }
        if (request == PICK_STYLE) {
            reviewStyle(source);
            return;
        }
        if (request == PICK_LAYOUT) {
            Net.away("ktlayout read", () -> {
                int got = -1;
                try (java.io.InputStream in = getContentResolver().openInputStream(source)) {
                    java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                    byte[] chunk = new byte[8192];
                    for (int n; in != null && (n = in.read(chunk)) > 0 && out.size() <= 512 * 1024; ) out.write(chunk, 0, n);
                    got = ViewEditor.importLayout(out.toString("UTF-8"));
                } catch (Throwable error) {
                    Diary.note("ktlayout read: " + error);
                }
                final int read = got;
                runOnUiThread(() -> {
                    Screen.say(read < 0 ? Local.of("Файл .ktlayout не читается")
                            : Local.of("Правок загружено: ") + read);
                    rebuild();
                });
            });
            return;
        }
        if (request == CREATE_LAYOUT) {
            final String layout = ViewEditor.exportLayout();
            Net.away("ktlayout save", () -> {
                boolean done = false;
                if (layout != null) try (java.io.OutputStream out = getContentResolver().openOutputStream(source)) {
                    if (out != null) { out.write(layout.getBytes("UTF-8")); done = true; }
                } catch (Throwable error) {
                    Diary.note("ktlayout save: " + error);
                }
                final boolean saved = done;
                runOnUiThread(() -> Screen.say(saved ? Text.UI_FILE_SAVED : Text.UI_FILE_SAVE_FAILED));
            });
            return;
        }
        if (request == CREATE_STYLE) {
            final String json = Design.style().json();
            Net.away("style save", () -> {
                boolean done = false;
                if (json != null) try (java.io.OutputStream out = getContentResolver().openOutputStream(source)) {
                    if (out != null) { out.write(json.getBytes("UTF-8")); done = true; }
                } catch (Throwable error) {
                    Diary.note("style save: " + error);
                }
                final boolean saved = done;
                runOnUiThread(() -> Screen.say(saved ? Text.UI_FILE_SAVED : Text.UI_FILE_SAVE_FAILED));
            });
            return;
        }
        if (request == PICK_FONT || request == PICK_EMOJI) {
            if (Fonts.take(this, source, request == PICK_EMOJI)) markChanged();
            else Toast.makeText(this, Text.FONT_FAILED, Toast.LENGTH_LONG).show();
            rebuild();
            return;
        }
        if (request == CustomIcon.PICK) {
            CustomIcon.offer(this, source);
            return;
        }
        if (request != PICK_PLUGIN) return;
        reviewPlugin(source);
    }
    private void reviewPlugin(final Uri source){
        Net.away("plugin inspection",()->{
            try {final PluginAudit.Report report=Plugins.inspect(this,source);
                runOnUiThread(()->{
                    if(isFinishing())return;
                    Panel panel=Panel.with(this,skin,Text.PLUGIN_REVIEW).text(report.summary());
                    panel.primary(Text.PLUGIN_INSTALL,()->Net.away("plugin install",()->{
                        try {Plugins.install(this,source,report.digest);runOnUiThread(()->{if(!isFinishing()){markChanged();rebuild();}});Screen.say(Text.PLUGIN_INSTALLED);}
                        catch(Throwable error){Screen.say(String.valueOf(error.getMessage()));}
                    }));
                    panel.quiet(Local.of("Назад"),null).show();
                });
            }catch(Throwable error){runOnUiThread(()->{if(!isFinishing())Panel.with(this,skin,Local.of("Плагин не принят")).text(String.valueOf(error.getMessage())).quiet(Local.of("Назад"),null).show();});}
        });
    }

    private void askToRemove(final Plugins.Info info) {
        try {
            new ModDialog.Builder(this, skin)
                    .setTitle(Text.PLUGIN_REMOVE_ASK)
                    .setMessage(info.name + "  " + info.version)
                    .setNegativeButton(Text.CANCEL, null)
                    .setPositiveButton(Text.PLUGIN_REMOVE, (dialog, which) -> {
                        Plugins.uninstall(this, info.id);
                        markChanged();
                        rebuild();
                    })
                    .show();
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    // ------------------------------------------------------------- the links

    private View linkRow(String picture, String title, String handle, final String url) {
        LinearLayout row = row();
        row.addView(icon(picture));

        LinearLayout text = new LinearLayout(this);
        text.setOrientation(LinearLayout.VERTICAL);
        text.addView(label(title));
        text.addView(detail(handle));
        row.addView(text, grow());
        row.addView(away());

        row.setOnClickListener(v -> open(url));
        return sized(row, 60);
    }

    /** The channel card: the whole card is a button to the mod's Telegram channel. */
    private View channelBanner() {
        ChannelBanner banner = new ChannelBanner(this);
        banner.setOnClickListener(v -> open(ChannelBanner.URL));
        LinearLayout box = new LinearLayout(this);
        box.setPadding(edge(), dp(2), edge(), dp(10));
        box.addView(banner, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }



    /**
     * The thanks as a piece of space (ThanksSpace): the names in chalk, each
     * with something of its own on a tap and its link on a hold, and the ways
     * to support drifting through the lower sky.
     */
    private View space() {
        java.util.List<ThanksSpace.Person> people = new java.util.ArrayList<>();
        people.add(new ThanksSpace.Person("@gdnurbek555", Text.THANKS_OWNER, ThanksSpace.EGG_HEART, this::modOwnerLinks));
        people.add(new ThanksSpace.Person("@narezany", Local.of("Создатель MargyT. KitsuneT изменён и выпускается не им"), ThanksSpace.EGG_TILCAYO, this::ownerLinks));
        people.add(new ThanksSpace.Person("Claude Sonnet 5.5", Local.of("Программист"), ThanksSpace.EGG_CONSTELLATION, null));
        java.util.List<ThanksSpace.Planet> planets = new java.util.ArrayList<>();
        return new ThanksSpace(this, people, planets,
                Local.of("нажми на имя · зажми, чтобы открыть ссылку"), "");
    }

    /** The thanks over the whole screen, edge to edge, closed with back or the cross. */
    private void showThanks() {
        final android.app.Dialog sky = new android.app.Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        android.widget.FrameLayout frame = new android.widget.FrameLayout(this);
        final ThanksSpace space = (ThanksSpace) space();
        frame.addView(space, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView close = new TextView(this);
        close.setText("\u2715");
        close.setTextColor(0xDDFFFFFF);
        close.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription(Text.CLOSE);
        close.setOnClickListener(v -> sky.dismiss());
        android.widget.FrameLayout.LayoutParams corner = new android.widget.FrameLayout.LayoutParams(dp(56), dp(56), Gravity.TOP | Gravity.END);
        frame.addView(close, corner);
        frame.setOnApplyWindowInsetsListener((v, insets) -> {
            int top = insets.getSystemWindowInsetTop();
            corner.topMargin = top;
            close.setLayoutParams(corner);
            space.setTopInset(top + dp(40));
            return insets;
        });
        sky.setContentView(frame);
        android.view.Window window = sky.getWindow();
        if (window != null) {
            window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            window.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(0xFF070A16));
            window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            window.setStatusBarColor(0);
            window.setNavigationBarColor(0);
        }
        sky.show();
    }

    /** KitsuneT's owner: TikTok or Telegram, asked on holding the name. */
    private void modOwnerLinks() {
        final String tiktok = "https://www.tiktok.com/@gdnurbek555", telegram = "https://t.me/nurbek555gd";
        try {
            new ModDialog.Builder(this, skin)
                    .setTitle("@gdnurbek555")
                    .setItems(new CharSequence[]{"TikTok", "Telegram"}, (dialog, which) ->
                            open(which == 0 ? tiktok : telegram))
                    .setNegativeButton(Text.CANCEL, null)
                    .show();
        } catch (Throwable error) {
            open(tiktok);
        }
    }

    /** Where @narezany is: the two places, so it asks which. */
    private void ownerLinks() {
        try {
            new ModDialog.Builder(this, skin)
                    .setTitle("@narezany")
                    .setItems(new CharSequence[]{"Telegram", "TikTok"}, (dialog, which) ->
                            open(which == 0 ? OWNER_TELEGRAM : OWNER_TIKTOK))
                    .setNegativeButton(Text.CANCEL, null)
                    .show();
        } catch (Throwable error) {
            open(OWNER_TELEGRAM);
        }
    }



    /** The mark on a row that leaves the app. */
    private View away() {
        // Material 3 lists have no arrow at the end of a row that opens a page
        if (!Design.frosted()) { View none = new View(this); none.setVisibility(View.GONE); return none; }
        Chevron arrow=new Chevron(this,skin.muted(),false,false);
        arrow.setRotation(-90f);
        return arrow;
    }

    /** A paragraph that is there to be read once and then ignored. */
    private TextView quiet(String message) {
        TextView view = new TextView(this);
        view.setText(message);
        view.setTag(CAPTION, message);
        view.setTextColor(skin.muted());
        if (Design.frosted()) view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        else M3Type.bodySmall(view);
        view.setPadding(dp(16), dp(2), dp(16), dp(8));
        return view;
    }

    /** A card number is read off the screen by a person, so it is grouped. */


    private void open(String url) {
        // a tiktok.com link belongs to the app this is running inside, so it is
        // offered there first: without this the browser opens, recognises the
        // link and hands it straight back, which is two screens for nothing
        url = inApp(url);
        if (url.contains("tiktok.com") && openWith(url, getPackageName())) return;
        if (openWith(url, null)) return;
        Toast.makeText(this, Text.NO_BROWSER, Toast.LENGTH_SHORT).show();
    }

    /**
     * The spelling of a link the app answers to.
     *
     * TikTok claims `www.tiktok.com` and a dozen others in its manifest, and
     * does not claim the bare domain -- so a link written without the `www`
     * resolves to nothing in the app, falls through to the browser, and the
     * browser hands it straight back. One prefix is the whole difference.
     */
    private static String inApp(String url) {
        if (url.startsWith("https://tiktok.com/")) {
            return "https://www.tiktok.com/" + url.substring("https://tiktok.com/".length());
        }
        return url;
    }

    private boolean openWith(String url, String packageName) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            if (packageName != null) intent.setPackage(packageName);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void copy(String what, String text) {
        try {
            ClipboardManager clipboard =
                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText(what, text));
            Toast.makeText(this, Text.COPIED, Toast.LENGTH_SHORT).show();
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    /** Five taps in a row on the heading switch the developer tools on. */
    private void developerTap() {
        if (!DevMode.tapped()) return;
        if (DevMode.isOn()) {
            Toast.makeText(this, Text.DEV_ALREADY, Toast.LENGTH_SHORT).show();
            return;
        }
        DevMode.set(true);
        Diary.note("developer mode on");
        Toast.makeText(this, Text.DEV_ON, Toast.LENGTH_SHORT).show();
        rebuild();
    }

    /** Under the diary: the full report to copy, TikTok's flags, and the way back out. */
    private void addDeveloperRows(LinearLayout into) {
        into.addView(line());
        into.addView(actionRow("tune", Text.DEV_FLAGS, Text.DEV_FLAGS_NOTE, this::showFlags));
        into.addView(line());
        into.addView(actionRow("article", Text.DEV_FULL_REPORT, Text.DEV_FULL_NOTE,
                () -> copy("KitsuneT full report", Diagnostics.fullReport())));
        into.addView(line());
        into.addView(toggleRow("tune", Text.DEV_SWITCH, true, on -> {
            if (!on) {
                DevMode.set(false);
                rebuildAfterSwitchAnimation();
            }
        }));
    }

    /** Every shape as a picture of itself, four to a row. */
    private void chooseAvatarShape() {
        final Panel panel = Panel.with(this, skin, Text.AVATAR_SHAPE);
        LinearLayout grid = new LinearLayout(this);
        grid.setOrientation(LinearLayout.VERTICAL);
        final String now = AvatarShape.chosen();
        LinearLayout line = null;
        for (int i = 0; i < AvatarShape.ALL.length; i++) {
            final String shape = AvatarShape.ALL[i];
            if (i % 4 == 0) {
                line = new LinearLayout(this);
                grid.addView(line, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            }
            LinearLayout tile = Panel.tile(this, skin, AvatarShape.picture(shape, dp(36), 0xFFFFFFFF),
                    shape.equals(now) ? Accent.colour() : skin.text, AvatarShape.nameOf(shape),
                    shape.equals(now));
            tile.setOnClickListener(v -> {
                panel.close();
                if (shape.equals(now)) return;
                AvatarShape.choose(this, shape);
                // a picture already cut keeps its shape until it is cut again
                markChanged();
                rebuild();
            });
            Motion.press(tile);
            LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(0,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            place.setMargins(dp(3), dp(3), dp(3), dp(3));
            line.addView(tile, place);
        }
        // the last row is not full: keep its tiles the width of the others
        for (int i = AvatarShape.ALL.length; i % 4 != 0; i++) {
            line.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            ((LinearLayout.LayoutParams) line.getChildAt(line.getChildCount() - 1).getLayoutParams())
                    .setMargins(dp(3), dp(3), dp(3), dp(3));
        }
        panel.view(grid);
        panel.quiet(Text.CLOSE, null);
        panel.show();
    }

    // ------------------------------------------------------ TikTok's flags

    private static final int COUNTRY_PAGE = 97;
    private int countryFromGroup;
    private String countryFromPage;
    private String countryQuery = "";

    private void showCountries() {
        if (navigating) return;
        countryFromGroup = settingsGroup;
        countryFromPage = settingsPage;
        navigating = true;
        Motion.navigate(column, 1f, () -> {
            settingsGroup = COUNTRY_PAGE;
            settingsPage = null;
            searchQuery = "";
            countryQuery = "";
            rebuildAt(0);
            navigating = false;
        });
    }

    /** Every country, by name, with a field that narrows them as it is typed into. */
    private void countriesPage() {
        LinearLayout field = new LinearLayout(this);
        field.setOrientation(LinearLayout.HORIZONTAL);
        field.setGravity(Gravity.CENTER_VERTICAL);
        field.setPadding(dp(16), dp(4), dp(16), dp(4));
        GradientDrawable fieldBack = new GradientDrawable();
        fieldBack.setColor(skin.card);
        fieldBack.setCornerRadius(dp(28));
        field.setBackground(fieldBack);
        ImageView glass = new ImageView(this);
        glass.setImageDrawable(new Expressive.Magnifier(skin.muted()));
        LinearLayout.LayoutParams glassSize = new LinearLayout.LayoutParams(dp(24), dp(24));
        glassSize.rightMargin = dp(16);
        field.addView(glass, glassSize);
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(Local.of("Поиск страны"));
        input.setHintTextColor(skin.muted());
        input.setTextColor(skin.text);
        M3Type.line(input, 16, 0.5f);
        input.setBackgroundColor(Color.TRANSPARENT);
        field.addView(input, grow());
        LinearLayout box = new LinearLayout(this);
        box.setPadding(edge(), dp(4), edge(), dp(8));
        box.addView(sized(field, 56));
        column.addView(box);

        // the chosen one first, the rest by their names
        java.util.List<String[]> all = new java.util.ArrayList<>(java.util.Arrays.asList(Kitsune.COUNTRIES));
        final java.text.Collator order = java.text.Collator.getInstance();
        final String chosen = Kitsune.iso();
        java.util.Collections.sort(all, (a, b) -> {
            if (a[Kitsune.ISO].equals(chosen) != b[Kitsune.ISO].equals(chosen)) return a[Kitsune.ISO].equals(chosen) ? -1 : 1;
            return order.compare(Kitsune.name(a), Kitsune.name(b));
        });
        final LinearLayout list = card();
        final java.util.List<View> rows = new java.util.ArrayList<>();
        final java.util.List<String> keys = new java.util.ArrayList<>();
        for (String[] country : all) {
            View row = countryRow(country);
            rows.add(row);
            keys.add((Kitsune.name(country) + " " + country[Kitsune.LABEL] + " " + country[Kitsune.ISO] + " "
                    + country[Kitsune.CARRIER]).toLowerCase(Locale.ROOT).replace('ё', 'е'));
            list.addView(row);
        }
        column.addView(wrap(list));
        final TextView none = quiet(Local.of("Ничего не нашлось"));
        none.setVisibility(View.GONE);
        none.setGravity(Gravity.CENTER);
        column.addView(none);
        input.addTextChangedListener(new android.text.TextWatcher() {
            @Override public void beforeTextChanged(CharSequence t, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence t, int a, int b, int c) {}
            @Override public void afterTextChanged(android.text.Editable text) {
                countryQuery = text.toString().trim().toLowerCase(Locale.ROOT).replace('ё', 'е');
                int shown = 0;
                for (int i = 0; i < rows.size(); i++) {
                    boolean hit = countryQuery.length() == 0 || keys.get(i).contains(countryQuery);
                    rows.get(i).setVisibility(hit ? View.VISIBLE : View.GONE);
                    if (hit) shown++;
                }
                none.setVisibility(shown == 0 ? View.VISIBLE : View.GONE);
            }
        });
    }

    private static final int FLAGS_PAGE = 98;
    /** How many rows a search shows. There are twenty thousand flags and a row is a view. */
    private static final int FLAG_ROWS = 60;

    private String flagQuery = "";
    private java.util.List<Flags.Known> flagList;
    private boolean flagsLoading;

    private void showFlags() {
        settingsGroup = FLAGS_PAGE;
        searchQuery = "";
        flagQuery = "";
        rebuildAt(0);
    }

    /**
     * Every flag TikTok declares, to look up and to answer differently.
     *
     * Nothing is listed until something is typed, bar what has already been
     * changed: the list is twenty thousand names long, and the one somebody
     * came for is found by a piece of its name or not at all.
     */
    private void flagsPage() {
        LinearLayout warning = card();
        warning.addView(quiet(Text.FLAGS_WARNING));
        column.addView(wrap(warning));

        final java.util.Map<String, Object> mine = Flags.overrides();
        if (FlagGuard.heldBack() && !mine.isEmpty()) {
            LinearLayout held = card();
            held.addView(quiet(Text.FLAGS_HELD));
            held.addView(actionRow("restore", Text.FLAGS_AGAIN, null, () -> {
                FlagGuard.again();
                Flags.forget();
                restartOwed();
                rebuild();
            }));
            column.addView(wrap(held));
        }

        if (flagList == null) {
            LinearLayout wait = card();
            wait.addView(quiet(Text.FLAGS_LOADING));
            column.addView(wrap(wait));
            if (flagsLoading) return;
            flagsLoading = true;
            // the list is built by a class initialiser the size of a small
            // book, and that is not something to wait for with a finger down
            new Thread(() -> {
                final java.util.List<Flags.Known> all = Flags.catalogue();
                runOnUiThread(() -> {
                    flagList = all;
                    flagsLoading = false;
                    if (settingsGroup == FLAGS_PAGE && !isFinishing()) rebuild();
                });
            }, "kitsunet-flags").start();
            return;
        }

        column.addView(flagSearch());

        java.util.List<Flags.Known> shown = new java.util.ArrayList<Flags.Known>();
        int found = 0;
        for (Flags.Known flag : flagList) {
            boolean wanted = flagQuery.length() == 0 ? mine.containsKey(flag.key)
                    : flag.key.toLowerCase(Locale.ROOT).contains(flagQuery);
            if (!wanted) continue;
            found++;
            if (shown.size() < FLAG_ROWS) shown.add(flag);
        }

        column.addView(section(flagQuery.length() == 0 ? Text.FLAGS_CHANGED
                : String.format(Locale.ROOT, Text.FLAGS_FOUND, found)));
        LinearLayout list = card();
        if (flagList.isEmpty()) list.addView(quiet(Text.FLAGS_NO_LIST));
        else if (shown.isEmpty()) list.addView(quiet(flagQuery.length() == 0
                ? String.format(Locale.ROOT, Text.FLAGS_NONE_CHANGED, flagList.size())
                : Text.NOTHING_FOUND));
        for (int i = 0; i < shown.size(); i++) {
            if (i > 0) list.addView(line());
            list.addView(flagRow(shown.get(i), mine.get(shown.get(i).key)));
        }
        if (found > shown.size()) {
            list.addView(quiet(String.format(Locale.ROOT, Text.FLAGS_MORE, shown.size())));
        }
        column.addView(wrap(list));

        if (!mine.isEmpty()) {
            column.addView(wrap(actionRow("restore", Text.FLAGS_RESET_ALL, null, () -> {
                Flags.clearOverrides();
                restartOwed();
                rebuild();
            })));
        }
    }

    private View flagSearch() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(20), dp(4), dp(8), dp(4));
        GradientDrawable background = new GradientDrawable();
        background.setColor(skin.card);
        background.setCornerRadius(dp(28));
        row.setBackground(background);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(flagQuery);
        input.setHint(Text.FLAGS_SEARCH);
        input.setHintTextColor(skin.muted());
        input.setTextColor(skin.text);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        input.setTypeface(Typeface.MONOSPACE);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT
                | android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        final Runnable look = () -> {
            flagQuery = input.getText().toString().trim().toLowerCase(Locale.ROOT);
            rebuildAt(0);
        };
        input.setOnEditorActionListener((view, action, event) -> {
            if (action != EditorInfo.IME_ACTION_SEARCH) return false;
            look.run();
            return true;
        });
        row.addView(input, grow());

        TextView go = label(flagQuery.length() == 0 ? Text.SEARCH : Text.SEARCH_CLEAR);
        go.setTextColor(accentInk());
        go.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        go.setGravity(Gravity.CENTER);
        go.setPadding(dp(16), 0, dp(16), 0);
        go.setBackground(Expressive.tile(this, accentTonal(), (Accent.colour() & 0xFFFFFF) | 0x33000000,
                dp(20), dp(20), dp(10)));
        go.setOnClickListener(v -> {
            if (flagQuery.length() > 0) input.setText("");
            look.run();
        });
        row.addView(go, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        LinearLayout box = new LinearLayout(this);
        box.setPadding(edge(), dp(4), edge(), dp(8));
        box.addView(sized(row, 56));
        return box;
    }

    /** A flag: its name, its type, what TikTok says and, if it differs, what is said here. */
    private View flagRow(final Flags.Known flag, final Object mine) {
        LinearLayout row = row();
        row.setPadding(dp(16), dp(10), dp(16), dp(10));
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView name = label(flag.key);
        name.setTypeface(Typeface.MONOSPACE);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        words.addView(name);

        final Object own = flag.settable() ? Flags.own(flag) : null;
        final Object theirs = own != null ? own : flag.fallback;
        String says = flag.type.toLowerCase(Locale.ROOT) + "  ·  TikTok: " + flagValue(theirs);
        if (mine != null) says += "  ·  " + Text.FLAGS_HERE + ": " + flagValue(mine);
        TextView about = detail(says);
        about.setPadding(0, dp(4), 0, 0);
        if (mine != null) about.setTextColor(accentInk());
        words.addView(about);
        row.addView(words, grow());
        row.setOnClickListener(v -> editFlag(flag, theirs, mine));
        return sized(row, 56);
    }

    private static String flagValue(Object value) {
        if (value == null) return "—";
        String text = value instanceof Object[] ? java.util.Arrays.toString((Object[]) value)
                : String.valueOf(value);
        if (value instanceof String) text = '"' + text + '"';
        return text.length() > 48 ? text.substring(0, 48) + "…" : text;
    }

    private void editFlag(final Flags.Known flag, Object theirs, Object mine) {
        if (!flag.settable()) {
            Toast.makeText(this, Text.FLAGS_FIXED, Toast.LENGTH_SHORT).show();
            return;
        }
        final Panel panel = Panel.with(this, skin, flag.key);
        if (flag.type.equals("BOOLEAN")) {
            panel.option(Text.FLAGS_AS_TIKTOK + " (" + flagValue(theirs) + ")", mine == null, false,
                    () -> answerFlag(flag, null));
            panel.option(Text.FLAGS_ON, Boolean.TRUE.equals(mine), false,
                    () -> answerFlag(flag, Boolean.TRUE));
            panel.option(Text.FLAGS_OFF, Boolean.FALSE.equals(mine), false,
                    () -> answerFlag(flag, Boolean.FALSE));
            panel.quiet(Text.CLOSE, null);
            panel.show();
            return;
        }
        panel.text(flag.type.toLowerCase(Locale.ROOT) + "  ·  TikTok: " + flagValue(theirs));
        final EditText input = panel.field(String.valueOf(theirs));
        Object now = mine != null ? mine : theirs;
        if (now != null) input.setText(String.valueOf(now));
        if (!flag.type.equals("STRING")) {
            input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER
                    | android.text.InputType.TYPE_NUMBER_FLAG_SIGNED
                    | (flag.type.equals("FLOAT") || flag.type.equals("DOUBLE")
                            ? android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL : 0));
        }
        panel.primaryKeepOpen(Text.APPLY, () -> {
            Object value = Flags.parse(flag, input.getText().toString());
            if (value == null) {
                Screen.say(Text.FLAGS_BAD);
                return;
            }
            panel.close();
            answerFlag(flag, value);
        });
        if (mine != null) panel.quiet(Text.FLAGS_RESET, () -> answerFlag(flag, null));
        panel.quiet(Text.CLOSE, null);
        panel.show();
    }

    private void answerFlag(Flags.Known flag, Object value) {
        Flags.override(flag, value);
        Diary.note("flag " + flag.key + " = " + (value == null ? "TikTok's own" : value));
        // nearly every flag is read once and remembered, so it takes a restart
        restartOwed();
        rebuild();
    }

    /** The whole report, monospaced, so columns line up and it reads like a log. */
    private View fullReportView() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(12));
        TextView view = new TextView(this);
        view.setText(Diagnostics.fullReport());
        view.setTextColor(skin.muted());
        view.setTypeface(Typeface.MONOSPACE);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        view.setTextIsSelectable(true);
        box.addView(view);
        return box;
    }

    private View diaryHead() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);

        // The title gets the whole row; the two actions sit on a line of their own,
        // otherwise the long words squeeze the title down to one letter per line.
        LinearLayout row = row();
        row.addView(icon("article"));
        TextView title = label(Text.DIARY_TITLE);
        title.setSingleLine(true);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        row.addView(title, grow());
        row.addView(disclosure(diaryOpen,"diaryOpen"));
        row.setOnClickListener(v -> {
            disclosureKey = "diaryOpen";
            diaryOpen = !diaryOpen;
            rebuildAfterReveal(diaryOpen);
        });
        box.addView(sized(row, 52));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setPadding(dp(16), 0, dp(16), dp(8));

        TextView copy = diaryAction(Text.COPY);
        copy.setOnClickListener(v -> copyDiary());
        actions.addView(copy, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));

        TextView clear = diaryAction(Text.CLEAR);
        clear.setOnClickListener(v -> {
            Diary.clear();
            Toast.makeText(this, Text.CLEARED, Toast.LENGTH_SHORT).show();
            rebuild();
        });
        LinearLayout.LayoutParams clearWhere = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        clearWhere.leftMargin = dp(8);
        actions.addView(clear, clearWhere);
        box.addView(actions, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    private TextView diaryAction(String text) {
        TextView action = new TextView(this);
        action.setText(text);
        action.setTextColor(Accent.colour());
        action.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        action.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        action.setGravity(Gravity.CENTER);
        action.setSingleLine(true);
        action.setEllipsize(android.text.TextUtils.TruncateAt.END);
        action.setPadding(dp(12), dp(10), dp(12), dp(10));
        action.setMinHeight(dp(44));
        action.setClickable(true);
        action.setFocusable(true);
        GradientDrawable pill = new GradientDrawable();
        pill.setCornerRadius(dp(22));
        pill.setColor((Accent.colour() & 0xFFFFFF) | 0x1F000000);
        action.setBackground(pill);
        Motion.press(action);
        return action;
    }

    private View diaryLines() {
        if (DevMode.isOn()) return fullReportView();
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(16), dp(8), dp(16), dp(12));
        for (String entry : Diary.lines()) {
            TextView view = new TextView(this);
            view.setText(entry);
            view.setTextColor(skin.muted());
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
            view.setPadding(0, dp(2), 0, 0);
            box.addView(view);
        }
        return box;
    }

    /**
     * Start TikTok over, so everything is drawn again in the new colour.
     *
     * The launcher's own intent, then out: what comes back is a fresh process
     * with nothing of the old one's colours cached in it.
     */
    private void restartTikTok() {
        try {
            android.content.Intent intent = getPackageManager()
                    .getLaunchIntentForPackage(getPackageName());
            if (intent == null) return;
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK
                    | android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            finish();
            Runtime.getRuntime().exit(0);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    private void copyDiary() {
        try {
            StringBuilder out = new StringBuilder("KitsuneT\n");
            if (DevMode.isOn()) out.append(Diagnostics.fullReport());
            else for (String line : Diary.lines()) out.append(line).append('\n');
            ClipboardManager clipboard =
                    (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            clipboard.setPrimaryClip(ClipData.newPlainText("KitsuneT", out.toString()));
            Toast.makeText(this, Text.COPIED, Toast.LENGTH_SHORT).show();
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    // ---------------------------------------------------------- the parts

    private View backArrow() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        boolean m3 = !Design.frosted();
        if (m3) {
            bar.setPadding(dp(4), 0, dp(16), 0);
            bar.setMinimumHeight(dp(64));
        } else {
            bar.setPadding(dp(12), dp(8), dp(16), dp(4));
        }
        // a round tonal button that turns into a rounded square under the finger
        View button = Expressive.roundButton(this, SettingsGlyph.make("arrow_forward", skin.text),
                skin.card, (Accent.colour() & 0xFFFFFF) | 0x33000000, skin.text, m3 ? 40 : 48);
        ((ViewGroup) button).getChildAt(0).setScaleX(-1f);
        if (m3) {
            // the app bar's navigation icon: the words of where it goes are an iOS habit
            ((LinearLayout.LayoutParams) button.getLayoutParams()).setMargins(dp(4), dp(4), dp(4), dp(4));
            bar.addView(button);
            topBar = bar;
            bar.setContentDescription(settingsGroup == 0 ? "TikTok" : Local.of("Настройки"));
            bar.setOnClickListener(v -> goBack());
            return bar;
        }
        bar.addView(button);
        TextView name = new TextView(this);
        name.setText(settingsGroup == 0 ? "TikTok" : Local.of("Настройки"));
        name.setTextColor(skin.muted());
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setPadding(dp(12), 0, 0, 0);
        bar.addView(name);
        if (settingsGroup == 0 && !Version.LITE) {
            // the mailbox, at the far end of the bar
            bar.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
            if (Goodies.on()) bar.addView(CoinsScreen.button(this, skin.text, dp(48)), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
            bar.addView(Mailbox.button(this, skin.text, dp(48)), new LinearLayout.LayoutParams(dp(48), dp(48)));
        }
        bar.setContentDescription(settingsGroup == 0 ? "TikTok" : Local.of("Настройки"));
        bar.setOnClickListener(v -> goBack());
        return bar;
    }

    private static android.graphics.Bitmap launcherIcon;

    /** KitsuneT's launcher icon at the top of the settings: the default (Vice City) one, the mint note if that is missing. */
    private android.graphics.drawable.Drawable launcherIcon() {
        if (launcherIcon == null) {
            int size = dp(32);
            android.graphics.Bitmap out = android.graphics.Bitmap.createBitmap(size, size, android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(out);
            android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG | android.graphics.Paint.FILTER_BITMAP_FLAG);
            android.graphics.RectF whole = new android.graphics.RectF(0, 0, size, size);
            // the icon a fresh install has: the Vice City one, cut to the same rounded square
            android.graphics.Bitmap vice = Launcher.preview(Launcher.DEFAULT);
            if (vice != null) {
                android.graphics.Path round = new android.graphics.Path();
                round.addRoundRect(whole, size * 0.28f, size * 0.28f, android.graphics.Path.Direction.CW);
                canvas.clipPath(round);
                canvas.drawBitmap(vice, null, whole, paint);
                launcherIcon = out;
                return new android.graphics.drawable.BitmapDrawable(getResources(), launcherIcon);
            }
            paint.setColor(0xFF8DD1B0);
            canvas.drawRoundRect(whole, size * 0.28f, size * 0.28f, paint);
            try {
                byte[] png = android.util.Base64.decode(Emblem.PNG, android.util.Base64.DEFAULT);
                android.graphics.Bitmap note = android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length);
                // an adaptive foreground: the drawing is the middle two thirds of it
                float grow = 1.5f, side = size * grow, at = (size - side) / 2f;
                canvas.drawBitmap(note, null, new android.graphics.RectF(at, at, at + side, at + side), paint);
            } catch (Throwable ignored) {
            }
            launcherIcon = out;
        }
        return new android.graphics.drawable.BitmapDrawable(getResources(), launcherIcon);
    }

    /** Material 3: the top app bar (back, the page's name, search), filled in by title() and searchBox(). */
    private LinearLayout topBar;
    /** The search field is behind the magnifier in the bar until it is tapped. */
    private boolean searchOpen;

    private View title(String text) {
        final TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(skin.text);
        if (!Design.frosted() && topBar != null && topBar.getParent() == column) {
            // the name sits in the app bar next to the arrow, at the very top
            M3Type.titleLarge(view);
            view.setSingleLine(true);
            view.setEllipsize(android.text.TextUtils.TruncateAt.END);
            view.setPadding(dp(4), 0, dp(8), 0);
            view.setOnClickListener(v -> { Cats.tapped(view); developerTap(); });
            if (settingsGroup == 0) {
                // the app's own icon in colour before its name, as on the launcher
                ImageView mark = new ImageView(this);
                mark.setImageDrawable(launcherIcon());
                LinearLayout.LayoutParams markSize = new LinearLayout.LayoutParams(dp(32), dp(32));
                markSize.leftMargin = dp(4);
                markSize.rightMargin = dp(8);
                topBar.addView(mark, markSize);
            }
            topBar.addView(view, grow());
            if (settingsGroup == 0 && Goodies.on()) topBar.addView(CoinsScreen.button(this, skin.text, dp(48)), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(48)));
            if (settingsGroup == 0 && !Version.LITE) topBar.addView(Mailbox.button(this, skin.text, dp(48)), new LinearLayout.LayoutParams(dp(48), dp(48)));
            View none = new View(this); none.setVisibility(View.GONE);
            return none;
        }
        if (Design.fluent() && settingsGroup != 0) {
            android.text.SpannableStringBuilder crumbs = new android.text.SpannableStringBuilder("KitsuneT  ›  ");
            crumbs.setSpan(new android.text.style.ForegroundColorSpan(skin.muted()), 0, crumbs.length(), android.text.Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            crumbs.append(text);
            view.setText(crumbs);
        }
        if (Design.frosted()) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Design.fluent()?(settingsGroup==0?28:24):34);
            view.setTypeface(Typeface.create(Design.glass() ? "sans-serif" : "sans-serif-medium", Design.glass() ? Typeface.BOLD : Typeface.NORMAL));
            view.setPadding(dp(28), dp(8), dp(24), dp(16));
        } else {
            if (settingsGroup == 0) M3Type.displaySmall(view);
            else M3Type.headlineMedium(view);
            view.setPadding(dp(32), dp(12), dp(24), dp(20));
        }
        // five taps in a row and a cat turns up; one by accident does nothing
        view.setOnClickListener(v -> {
            Cats.tapped(view);
            developerTap();
        });
        return view;
    }

    /**
     * Search is an explicit action rather than a TextWatcher rebuilding the
     * entire settings tree for every keystroke. The keyboard stays stable,
     * and the results are real shortcuts into matching setting groups.
     */
    private View searchBox() {
        if (!Design.frosted() && topBar != null && topBar.getParent() == column) {
            final boolean open = searchOpen || searchQuery.length() > 0;
            ImageView button = new ImageView(this);
            button.setImageDrawable(open ? SettingsGlyph.make("close", skin.text) : new Expressive.Magnifier(skin.text));
            button.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            button.setPadding(dp(12), dp(12), dp(12), dp(12));
            GradientDrawable round = new GradientDrawable();
            round.setShape(GradientDrawable.OVAL);
            round.setColor(0xFFFFFFFF);
            button.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf((skin.text & 0xFFFFFF) | 0x22000000), null, round));
            button.setContentDescription(Text.SEARCH);
            button.setOnClickListener(v -> {
                if (open) { searchOpen = false; hideKeyboard(); runSearch(""); }
                else { searchOpen = true; rebuild(); }
            });
            topBar.addView(button, new LinearLayout.LayoutParams(dp(48), dp(48)));
            if (!open) { View none = new View(this); none.setVisibility(View.GONE); return none; }
            View box = searchField();
            if (searchQuery.length() == 0) {
                // opened by the magnifier: the keyboard comes with it
                final EditText field = findEditText(box);
                if (field != null) field.post(() -> {
                    field.requestFocus();
                    android.view.inputmethod.InputMethodManager keys = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                    if (keys != null) keys.showSoftInput(field, 0);
                });
            }
            return box;
        }
        return searchField();
    }

    private static EditText findEditText(View view) {
        if (view instanceof EditText) return (EditText) view;
        if (!(view instanceof ViewGroup)) return null;
        for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
            EditText found = findEditText(((ViewGroup) view).getChildAt(i));
            if (found != null) return found;
        }
        return null;
    }

    private void hideKeyboard() {
        android.view.inputmethod.InputMethodManager keys = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        View focus = getCurrentFocus();
        if (keys != null && focus != null) keys.hideSoftInputFromWindow(focus.getWindowToken(), 0);
    }

    private View searchField() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(Design.frosted() ? 20 : 16), dp(4), dp(8), dp(4));
        GradientDrawable background = new Design.FixedGradient();
        background.setColor(Design.fluent() ? Expressive.mix(skin.card, skin.text, 0.04f) : skin.card);
        background.setCornerRadius(dp(Design.fluent() ? 5 : 28));
        if (Design.fluent()) background.setStroke(Math.max(1, dp(1)), (skin.text & 0xFFFFFF) | 0x1A000000);
        row.setBackground(background);

        ImageView glass = new ImageView(this);
        glass.setImageDrawable(new Expressive.Magnifier(skin.muted()));
        LinearLayout.LayoutParams glassSize = new LinearLayout.LayoutParams(dp(24), dp(24));
        glassSize.rightMargin = dp(Design.frosted() ? 12 : 16);
        row.addView(glass, glassSize);

        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(searchQuery);
        input.setSelectAllOnFocus(false);
        input.setHint(Text.SEARCH_HINT);
        input.setHintTextColor(skin.muted());
        input.setTextColor(skin.text);
        if (Design.frosted()) input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        else M3Type.line(input, 16, 0.5f);
        input.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((view, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                runSearch(input.getText().toString());
                return true;
            }
            return false;
        });
        row.addView(input, grow());

        TextView go = label(searchQuery.length() == 0 ? Text.SEARCH : Text.SEARCH_CLEAR);
        go.setTextColor(accentInk());
        go.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        if (!Design.frosted()) M3Type.line(go, 14, 0.1f);
        go.setGravity(Gravity.CENTER);
        go.setPadding(dp(16), 0, dp(16), 0);
        go.setBackground(Expressive.tile(this, accentTonal(), (Accent.colour() & 0xFFFFFF) | 0x33000000,
                dp(20), dp(20), dp(Design.frosted() ? 10 : 8)));
        go.setOnClickListener(v -> {
            if (searchQuery.length() > 0) runSearch("");
            else runSearch(input.getText().toString());
        });
        row.addView(go, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)));
        if (Design.fluent()) {
            go.setVisibility(View.GONE);
            row.removeView(glass);
            row.addView(glass);
            input.setHint(Local.of("Найти параметр"));
        }
        LinearLayout box = new LinearLayout(this);
        box.setPadding(edge(), dp(4), edge(), dp(8));
        box.addView(sized(row, Design.fluent() ? 44 : 56));
        return box;
    }

    private void runSearch(String words) {
        searchQuery = words == null ? "" : words.trim().toLowerCase(Locale.ROOT);
        rebuildAt(0);
    }


    private void chooseSeekStep(){
        new ModDialog.Builder(this).setItems(new String[]{"5","10","15","30","60",Text.CUSTOM_SPEED},(dialog,index)->{
            if(index<5){AccountAppearance.prefs(this).edit().putInt(PlayerTools.STEP,new int[]{5,10,15,30,60}[index]).apply();rebuild();return;}
            Panel panel=Panel.with(this,skin,Text.SEEK_STEP);android.widget.EditText input=panel.field("1–60");input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);input.setText(Integer.toString(PlayerTools.step()));
            panel.primaryKeepOpen(Text.APPLY,()->{try{int value=Integer.parseInt(input.getText().toString());if(value<1 || value>60){Screen.say("1–60");return;}AccountAppearance.prefs(this).edit().putInt(PlayerTools.STEP,value).apply();panel.close();rebuild();}catch(Throwable ignored){Screen.say("1–60");}});panel.quiet(Text.CLOSE,null);panel.show();
        }).show();
    }
    private void showHiddenItems() {
        Panel panel=Panel.with(this,skin,Text.HIDDEN_ITEMS);
        LinearLayout rows=new LinearLayout(this);rows.setOrientation(LinearLayout.VERTICAL);
        String[] keys={Feed.KEY,Feed.KEY_LIVE,Feed.KEY_PHOTOS,Feed.KEY_STORIES,Feed.KEY_SUGGESTIONS};
        String[] labels={Text.HIDE_ADS,Text.HIDE_LIVE,Text.HIDE_PHOTOS,Text.HIDE_STORIES,Text.HIDE_SUGGESTIONS};
        int count=0;
        for(int i=0;i<keys.length;i++){
            final String key=keys[i];
            if(!(key.equals(Feed.KEY)?Feed.isEnabled():Feed.hides(key)))continue;
            count++;
            rows.addView(actionRow("visibility_off",labels[i],Text.HIDDEN_RESTORE,()->{
                if(key.equals(Feed.KEY))Feed.setEnabled(false);else Feed.setHides(key,false);
                panel.close();rebuild();Screen.say(Text.HIDDEN_NEXT_PAGE);
            }));
        }
        String[] railNames={Text.RAIL_LIKE,Text.RAIL_COMMENT,Text.RAIL_FAV,Text.RAIL_SHARE};
        for(int i=0;i<4;i++)if(!FeedRail.shown(i)){
            final int kind=i;count++;
            rows.addView(actionRow("visibility_off",railNames[i],Text.HIDDEN_RESTORE,()->{
                FeedRail.setShown(kind,true);panel.close();rebuild();
            }));
        }
        for(java.util.Map.Entry<Integer,String> card:FeedBlacklist.cards().entrySet()){
            final int type=card.getKey();count++;
            rows.addView(actionRow("group",card.getValue(),Text.HIDDEN_RESTORE,()->{FeedBlacklist.removeCard(type);panel.close();rebuild();}));
        }
        for(java.util.Map.Entry<String,String> author:FeedBlacklist.items().entrySet()){
            final String uid=author.getKey();count++;
            rows.addView(actionRow("group",author.getValue(),Text.HIDDEN_RESTORE,()->{FeedBlacklist.remove(uid);panel.close();rebuild();}));
        }
        if(count==0)rows.addView(caption(Text.HIDDEN_EMPTY));
        else {
            rows.addView(caption(Text.HIDDEN_NEXT_PAGE));
            panel.primary(Text.HIDDEN_RESTORE_ALL,()->{
                Feed.setEnabled(false);Feed.setHides(Feed.KEY_LIVE,false);Feed.setHides(Feed.KEY_PHOTOS,false);
                Feed.setHides(Feed.KEY_STORIES,false);Feed.setHides(Feed.KEY_SUGGESTIONS,false);FeedBlacklist.clear();
                for(int i=0;i<4;i++)FeedRail.setShown(i,true);
                rebuild();
            });
        }
        panel.view(rows);panel.quiet(Text.CLOSE,null);panel.show();
    }

    /** One thing on a settings page that a search can lead to: a row, or a line of text. */
    private static final class Found {
        final String section, title, words;
        Found(String section, String title, String words) { this.section = section; this.title = title; this.words = words; }
    }

    /** Everything on the pages just built, row by row, with the words under each (i) too. */
    private java.util.List<Found> harvest(int from) {
        java.util.List<Found> out = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        String section = null;
        for (int i = from; i < column.getChildCount(); i++) {
            View item = column.getChildAt(i);
            if (item instanceof TextView && sectionTargets.containsValue(item)) {
                section = String.valueOf(((TextView) item).getText());
                continue;
            }
            if (section == null || (Version.LITE && !inLite(section)) || !searchable(section)) continue;
            collect(item, section, out, seen);
        }
        return out;
    }

    private boolean searchableShelf(Shelf shelf) {
        if (shelf == null) return false;
        if (shelf.id.equals("party") && !Party.open()) return false;
        if (shelf.group == 4) return false;
        if (!hiddenShelf(shelf.id)) return true;
        return shelf.id.equals("sponsor") || shelf.id.equals("burn") || shelf.id.equals("style")
                || shelf.id.equals("region");
    }

    private boolean searchable(String section) {
        return searchableShelf(shelfOfSection(section));
    }

    private void collect(View view, String section, java.util.List<Found> out, java.util.Set<String> seen) {
        if (view == null || view.getVisibility() == View.GONE) return;
        LinearLayout row = functionRow(view);
        if (row != null) {
            String title = String.valueOf(firstText(row).getText()).trim();
            StringBuilder words = new StringBuilder();
            texts(row, words);
            Object note = row.getTag(INFO);
            if (note instanceof String[]) words.append(' ').append(((String[]) note)[0]);
            if (title.length() > 1 && seen.add(section + "\n" + title)) out.add(new Found(section, title, words.toString()));
            return;
        }
        if (view instanceof TextView) {
            String text = String.valueOf(((TextView) view).getText()).trim();
            if (text.length() > 2 && seen.add(section + "\n" + text)) out.add(new Found(section, text, text));
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) collect(group.getChildAt(i), section, out, seen);
        }
    }

    private static void texts(View view, StringBuilder into) {
        if (view instanceof TextView) into.append(' ').append(((TextView) view).getText());
        else if (view instanceof ViewGroup)
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) texts(((ViewGroup) view).getChildAt(i), into);
    }

    /** Lower case, ё as е: what people type and what the pages say should meet. */
    private static String plain(String words) {
        return words == null ? "" : words.toLowerCase(Locale.ROOT).replace('ё', 'е');
    }

    /** Every word of the query is somewhere in it; a long word may differ in its ending. */
    private boolean matches(String haystack) {
        String hay = plain(haystack);
        for (String word : plain(searchQuery).split("\\s+")) {
            if (word.length() == 0) continue;
            if (hay.contains(word)) continue;
            if (word.length() > 5 && hay.contains(word.substring(0, word.length() - 2))) continue;
            return false;
        }
        return true;
    }

    private void searchResults(java.util.List<Found> index) {
        column.addView(section(Text.SEARCH_RESULTS));
        LinearLayout results = card();
        int found = 0;
        // whole pages first, by their names and what they are for
        for (Shelf shelf : shelves()) {
            if (!searchableShelf(shelf)) continue;
            if (Version.LITE && shelf.sections.length > 0 && !inLite(shelf.sections[0])) continue;
            if (!matches(shelf.title + " " + shelf.note)) continue;
            final Shelf to = shelf;
            results.addView(actionRow(shelf.icon, shelf.title, groupName(shelf.group), () -> {
                searchQuery = "";
                settingsGroup = to.group;
                settingsPage = to.id;
                navigate();
            }));
            found++;
        }
        // then the rows: a name that matches before a row that only mentions it
        java.util.List<Found> named = new java.util.ArrayList<>(), mentioned = new java.util.ArrayList<>();
        for (Found one : index) {
            if (matches(one.title)) named.add(one);
            else if (matches(one.title + " " + one.words + " " + one.section)) mentioned.add(one);
        }
        named.addAll(mentioned);
        for (int i = 0; i < named.size() && i < 40; i++) {
            final Found one = named.get(i);
            Shelf home = shelfOfSection(one.section);
            String where = home == null ? one.section : home.title.equals(one.section) ? home.title : home.title + " · " + one.section;
            String title = one.title.length() > 70 ? one.title.substring(0, 68).trim() + "…" : one.title;
            results.addView(actionRow("search", title, where, () -> openFound(one)));
            found++;
        }
        if (found == 0) {
            found += searchHit(results, Text.REGION, Text.SEARCH_REGION, () -> { });
            found += searchHit(results, Text.THEME, Text.SEARCH_ACCENT, () -> { themeColoursOpen = true; });
            found += searchHit(results, Text.THEME, Text.SEARCH_THEME, () -> { themeColoursOpen = true; });
            found += searchHit(results, Text.FEED, Text.SEARCH_FEED, () -> { });
            found += searchHit(results, Text.FONT, Text.SEARCH_FONT, () -> { fontOpen = true; });
            found += searchHit(results, Text.BADGES, Text.SEARCH_BADGES, () -> { mineOpen = true; });
        }
        if (found == 0) results.addView(caption(Text.SEARCH_NONE));
        column.addView(wrap(results));
    }

    /** Opens the page a found row is on and brings the row into view. */
    private void openFound(Found one) {
        searchQuery = "";
        settingsGroup = groupOf(one.section);
        Shelf to = shelfOfSection(one.section);
        settingsPage = to == null ? null : to.id;
        navigate();
        page.post(() -> {
            View target = shown(column, one.title);
            if (target == null) target = sectionTargets.get(one.section);
            if (target == null) return;
            View row = target.getParent() instanceof LinearLayout ? (View) target.getParent() : target;
            int offset = 0;
            View cursor = target;
            while (cursor != column && cursor != null) {
                offset += cursor.getTop();
                if (!(cursor.getParent() instanceof View)) break;
                cursor = (View) cursor.getParent();
            }
            page.smoothScrollTo(0, Math.max(0, offset - dp(96)));
            Motion.change(row);
        });
    }

    /** The visible text on the page that says exactly this. */
    private static View shown(View view, String text) {
        if (view == null || view.getVisibility() != View.VISIBLE) return null;
        if (view instanceof TextView) return text.equals(String.valueOf(((TextView) view).getText()).trim()) ? view : null;
        if (view instanceof ViewGroup)
            for (int i = 0; i < ((ViewGroup) view).getChildCount(); i++) {
                View hit = shown(((ViewGroup) view).getChildAt(i), text);
                if (hit != null) return hit;
            }
        return null;
    }

    private int searchHit(LinearLayout into, String title, String words, final Runnable open) {
        if (!matchesSearch(title + " " + words)) return 0;
        if (into.getChildCount() > 0) into.addView(line());
        into.addView(actionRow("search", title, currentValue(title), () -> {
            open.run();
            searchQuery = "";
            settingsGroup = groupOf(title);
            Shelf to = shelfOfSection(title);
            settingsPage = to == null ? null : to.id;
            rebuildAt(0);
            final View target = sectionTargets.get(title);
            if (target != null) page.post(() -> page.smoothScrollTo(0, target.getTop()));
        }));
        return 1;
    }

    private String currentValue(String title){
        if(title.equals(Text.ACCENT))return String.format(Locale.US,"#%06X",Accent.colour()&0xFFFFFF);
        if(title.equals(Text.THEME))return Themes.isEnabled()?Local.of("Включена"):Local.of("Выключена");
        if(title.equals(Text.FEED))return Feed.isEnabled()?Local.of("Реклама скрыта"):Local.of("Реклама разрешена");
        if(title.equals(Text.DOWNLOADS))return Download.isEnabled()?Local.of("Без водяного знака"):Local.of("Обычное сохранение");
        if(title.equals(Text.PROFILE_STYLE))return Account.profileHandle()==null?Local.of("Откройте свой профиль"):"@"+Account.profileHandle();
        return Local.of("Открыть настройки");
    }
    private boolean matchesSearch(String words) {
        return words.toLowerCase(Locale.ROOT).contains(searchQuery);
    }

    private View section(String text) {
        renderDisclosureKey=null;
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(accentInk());
        if (Design.glass()) {
            view.setAllCaps(true);
            view.setTextColor(skin.muted());
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            view.setLetterSpacing(0.02f);
            view.setPadding(dp(30), dp(22), dp(16), dp(7));
        } else if (Design.frosted()) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
            view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            view.setLetterSpacing(0.04f);
            view.setPadding(dp(28), dp(24), dp(16), dp(8));
        } else {
            M3Type.titleSmall(view);
            view.setPadding(dp(32), dp(20), dp(16), dp(8));
        }
        sectionTargets.put(text, view);
        return view;
    }

    private String groupName(int group) {
        switch (group) {
            case 1: return Local.of("Оформление");
            case 2: return Local.of("Профиль");
            case 3: return Local.of("Лента и видео");
            case 4: return Local.of("Инструменты");
            case 5: return Local.of("О проекте");
            case 6: return Local.of("Плагины");
            case 7: return Local.of("Чаты, серии, уведомления");
            case 8: return Text.FUN;
            case 9: return Local.of("Приватность");
            default: return "KitsuneT";
        }
    }

    private void showSectionHelp() {
        String[] notes = {"", Local.of("Акцент меняет цвет кнопок и вкладок. Тема и шрифты отдельно."),
                Local.of("Значки и градиент на ник. Сначала надо один раз подтвердить аккаунт."),
                Local.of("Удержание «Отправить» открывает скачивание и перемотку, удержание края видео ускоряет его."),
                Local.of("Скачивание, копии настроек, диагностика и журнал."),
                Local.of("Здесь находятся версия мода, обновления, журнал и участники."), Local.of("Магазин и настройки плагинов. Ставь только те, которым доверяешь."),
                Local.of("Автопродление серий и уведомления мода."),
                Text.FUN_HELP,
                Local.of("Что TikTok узнаёт о вас: призрак, замок на вход и ссылки без меток слежки.")};
        Panel.with(this,skin,Local.of("Подсказки")).text(notes[Math.max(0,Math.min(notes.length-1,settingsGroup))])
                .quiet(Local.of("Обучение"),() -> Tutorial.show(this)).primary(Local.of("Понятно"),null).show();
    }

    /** The system bars over the black home page, and back to the theme's own anywhere else. */
    private void monoWindow(boolean mono) {
        try {
            if (mono) {
                getWindow().setStatusBarColor(MonoHome.PAGE);
                getWindow().setNavigationBarColor(MonoHome.PAGE);
                getWindow().getDecorView().setSystemUiVisibility(0);
            } else dressTheWindow();
        } catch (Throwable ignored) {
        }
    }

    /**
     * The home page. Every section the mod has is reached from here: the four tiles and the four
     * rows of the design, and under «Ещё разделы» the ones the design has no place for.
     */
    private void monoHome() {
        column.setBackgroundColor(MonoHome.PAGE);
        root.setBackgroundColor(MonoHome.PAGE);
        fromModules = false;
        final MonoHome home = new MonoHome(this);
        home.header(this::goBack, () -> { searchOpen = !searchOpen; if (!searchOpen) hideKeyboard(); rebuild(); });
        column.addView(home.root);
        if (searchOpen) {
            View search = heroSearch();
            search.setBackgroundColor(skin.page);
            home.root.addView(search);
        }
        home.version(Version.NAME.length() > 0 ? Version.MOD + " · " + Version.NAME : Version.MOD, Updater.newer(), () -> Updater.check(this, true));
        if (FoxAdmin.allowed()) home.row("verified", Local.of("Админка KitsuneT"), null, () -> FoxAdmin.open(this));

        home.section("tune", Local.of("Основные настройки"));
        home.tile("palette", Local.of("Оформление"), Local.of("Темы, дизайн и стиль"), () -> openGroup(1));
        home.tile("extension", Local.of("Интерфейс"), Local.of("Изменение интерфейса"), () -> openShelf("editor"));
        home.tile("speed", Local.of("Производительность"), Local.of("Больше FPS и плавности"), () ->
                home.askSwitch(Local.of("Режим производительности"),
                        Local.of("Облегчает мод для слабых телефонов. Часть изменений применится после перезапуска."),
                        DevicePerformance.light(), DevicePerformance::setLight));
        home.tile("notifications", Text.NOTIFICATIONS, Local.of("Настройка уведомлений"), () -> openShelf("notifications"));

        home.section("star", Local.of("Дополнительные функции"));
        home.row("extension", Local.of("Модули"), Local.of("Все функции мода"), () -> openPage(MODULES_PAGE));
        home.row("tune", Local.of("Экспериментальные функции"), Local.of("Градиент ника, редактор интерфейса, флаги"), () -> openPage(EXPERIMENT_PAGE));
        home.row("lock", Local.of("Конфиденциальность"), Local.of("Управление данными и разрешениями"), () -> openGroup(9));
        home.row("info", Local.of("О моде"), Local.of("Полезная информация и ссылки"), () -> openGroup(5));

        home.section("view_compact", Local.of("Все разделы"));
        String[] marks = {"palette", "account_circle", "view_compact", "download", "info", "extension", "chat", "star", "lock"};
        for (int group = 1; group <= 9; group++) {
            final int to = group;
            home.row(marks[group - 1], groupName(group), null, () -> openGroup(to));
        }
        home.row("play_circle", Local.of("Радио"), null, () -> Radio.choose(this));
        home.row("group", Local.of("Смотреть вместе"), null, () -> Rooms.choose(this));
        home.row("bookmark", Local.of("Клипы"), null, () -> Clips.list(this));
        if (Goodies.on()) home.row("flare", Local.of("Китсу-коины"), null, this::openCoins);

        home.outline(Local.of("Сбросить настройки"), () -> home.askReset(() -> {
            Backup.reset(this, 4);
            markChanged();
            rebuild();
        }));
    }

    private void homePage() {
        column.addView(heroCard());
        if (searchOpen) column.addView(heroSearch());
        View letter = Party.letter(this, null);
        if (letter != null) column.addView(letter);
        if (Badges.freeStillOpen() && !Mine.hasFree()) column.addView(freeBanner());
        boolean asking = !donateClosed && (!supporter() || bannerAlways());

        column.addView(quickChips(asking && !Design.frosted()));
        dock = buildDock();
        FrameLayout.LayoutParams dockAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(52), Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        dockAt.topMargin = statusBar() + dp(8);
        root.addView(dock, dockAt);
        column.post(() -> updateDock(false));
        column.addView(bento());
        column.addView(updateCard());
        if (homeEnter) { homeEnter = false; rise(); }
    }

    private boolean homeEnter = true;

    private void rise() {
        if (!Motion.enabled(this)) return;
        float shift = dp(14);
        for (int i = 1; i < column.getChildCount(); i++) {
            View one = column.getChildAt(i);
            one.setAlpha(0f);
            one.setTranslationY(shift);
            one.animate().alpha(1f).translationY(0f).setStartDelay(25L * Math.min(i, 8)).setDuration(320L)
                    .setInterpolator(Motion.EMPHASIZED).start();
        }
    }

    private void openShelf(final String id) {
        final Shelf one = shelf(id);
        if (one == null || navigating) return;
        navigating = true;
        Motion.navigate(column, 1f, () -> { settingsGroup = one.group; settingsPage = one.id; navigate(); navigating = false; });
    }

    private static boolean hiddenShelf(String id) {
        return id != null && (id.equals("downloads") || id.equals("backup") || id.equals("sponsor")
                || id.equals("burn") || id.equals("ghost") || id.equals("cleanlinks")
                || id.equals("video") || id.equals("region") || id.equals("motion") || id.equals("style"));
    }

    private static boolean flatGroup(int group) {
        return group == 5 || group == 7;
    }

    private View updateCard() {
        final boolean md3 = !Design.frosted();

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(18), dp(14), dp(12), dp(14));
        float cardSmall = md3 ? dp(6) : tileRadius();
        card.setBackground(plateCorners(surface(), new float[] {cardSmall, cardSmall, cardSmall, cardSmall, cardSmall, cardSmall, cardSmall, cardSmall}));
        LinearLayout lines = new LinearLayout(this);
        lines.setOrientation(LinearLayout.VERTICAL);
        TextView number = new TextView(this);
        number.setText((Version.LITE ? "KitsuneT Lite " : "KitsuneT ") + Version.MOD);
        number.setTextColor(skin.text);
        number.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        number.setTypeface(Typeface.create("sans-serif", md3 ? Typeface.BOLD : Typeface.NORMAL));
        lines.addView(number);
        if (Version.NAME.length() > 0) {
            TextView name = new TextView(this);
            name.setText(Version.NAME);
            name.setTextColor(skin.muted());
            name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            lines.addView(name);
        }
        card.addView(lines, grow());
        ImageView about = glyphView(SettingsGlyph.make("info", skin.muted()));
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(0xFFFFFFFF);
        about.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple()), null, round));
        about.setContentDescription(Local.of("О версии"));
        about.setOnClickListener(v -> aboutPanel());
        card.addView(about, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout update = new LinearLayout(this);
        update.setOrientation(LinearLayout.HORIZONTAL);
        update.setGravity(Gravity.CENTER);
        update.setPadding(dp(14), 0, dp(16), 0);
        update.setMinimumHeight(dp(42));
        int btnBg = Accent.colour();
        int btnInk = onAccent();
        update.setBackground(plateSolid(btnBg, dp(Design.fluent() ? 6 : 21)));
        ImageView turn = new ImageView(this);
        turn.setImageDrawable(SettingsGlyph.make("update", btnInk));
        update.addView(turn, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView check = new TextView(this);
        check.setText(Local.of("Проверить"));
        check.setTextColor(btnInk);
        check.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        check.setTypeface(Typeface.create("sans-serif", md3 ? Typeface.BOLD : Typeface.NORMAL));
        check.setPadding(dp(8), 0, 0, 0);
        update.addView(check);
        update.setContentDescription(Local.of("Проверить обновления"));
        Motion.touch(update);
        update.setOnClickListener(v -> Updater.check(this, true));
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.leftMargin = dp(6);
        card.addView(update, at);

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(edge(), dp(12), edge(), dp(12));

        LinearLayout thanks = new LinearLayout(this);
        thanks.setOrientation(LinearLayout.HORIZONTAL);
        thanks.setGravity(Gravity.CENTER_VERTICAL);
        thanks.setPadding(dp(18), 0, dp(16), 0);
        thanks.setMinimumHeight(dp(58));
        float thanksBig = md3 ? dp(28) : tileRadius(), thanksSmall = md3 ? dp(6) : tileRadius();
        thanks.setBackground(plateCorners(surface(), new float[] {thanksBig, thanksBig, thanksBig, thanksBig, thanksSmall, thanksSmall, thanksSmall, thanksSmall}));
        ImageView heart = new ImageView(this);
        heart.setImageDrawable(SettingsGlyph.make("favorite_border", accentInk()));
        thanks.addView(heart, new LinearLayout.LayoutParams(dp(22), dp(22)));
        TextView thanksName = new TextView(this);
        thanksName.setText(Text.THANKS);
        thanksName.setTextColor(skin.text);
        thanksName.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        thanksName.setTypeface(Typeface.create("sans-serif", md3 ? Typeface.BOLD : Typeface.NORMAL));
        thanksName.setPadding(dp(14), 0, 0, 0);
        thanks.addView(thanksName, grow());
        thanks.setContentDescription(Text.THANKS);
        Motion.touch(thanks);
        thanks.setOnClickListener(v -> showThanks());
        box.addView(thanks, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams cardAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cardAt.topMargin = dp(md3 ? 3 : 8);
        box.addView(card, cardAt);
        LinearLayout copies = new LinearLayout(this);
        copies.setOrientation(LinearLayout.HORIZONTAL);
        copies.addView(copyButton("upload", Local.of("Экспорт настроек"), this::createBackup));
        copies.addView(copyButton("download", Local.of("Импорт настроек"), this::pickBackup));
        LinearLayout.LayoutParams copiesAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        copiesAt.topMargin = dp(md3 ? 3 : 8);
        box.addView(copies, copiesAt);
        return box;
    }

    private View copyButton(String picture, String title, final Runnable action) {
        final boolean md3 = !Design.frosted();
        boolean first = !(title.startsWith(Local.of("Импорт")));
        LinearLayout button = new LinearLayout(this);
        button.setOrientation(LinearLayout.HORIZONTAL);
        button.setGravity(Gravity.CENTER);
        button.setMinimumHeight(dp(52));
        float big = Design.fluent() ? dp(6) : Design.frosted() ? tileRadius() : dp(28), small = Design.frosted() ? big : dp(6);
        float[] corners = first ? new float[] {small, small, small, small, small, small, big, big}
                : new float[] {small, small, small, small, big, big, small, small};
        if (Design.frosted()) java.util.Arrays.fill(corners, big);
        button.setBackground(plateCorners(surface(), corners));
        ImageView icon = new ImageView(this);
        icon.setImageDrawable(SettingsGlyph.make(picture, accentInk()));
        button.addView(icon, new LinearLayout.LayoutParams(dp(18), dp(18)));
        TextView name = new TextView(this);
        name.setText(title);
        name.setTextColor(skin.text);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        name.setTypeface(Typeface.create("sans-serif", md3 ? Typeface.BOLD : Typeface.NORMAL));
        name.setPadding(dp(8), 0, 0, 0);
        button.addView(name);
        button.setContentDescription(title);
        Motion.touch(button);
        button.setOnClickListener(v -> action.run());
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        if (!first) at.leftMargin = dp(md3 ? 3 : 8);
        button.setLayoutParams(at);
        return button;
    }

    private View heroSearch() {
        View box = searchField();
        if (searchQuery.length() == 0) {
            final EditText field = findEditText(box);
            if (field != null) field.post(() -> {
                field.requestFocus();
                android.view.inputmethod.InputMethodManager keys = (android.view.inputmethod.InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
                if (keys != null) keys.showSoftInput(field, 0);
            });
        }
        if (box.getLayoutParams() == null) box.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.setPadding(edge(), dp(10), edge(), dp(2));
        return box;
    }

    private void openGroup(final int chosen) {
        if (navigating) return;
        navigating = true;
        Motion.navigate(column, 1f, () -> { settingsGroup = chosen; settingsPage = null; navigate(); navigating = false; });
    }

    private int ripple() {
        return (Accent.colour() & 0xFFFFFF) | 0x33000000;
    }

    private int tileRadius() {
        return dp(Design.fluent() ? 8 : Design.glass() ? 26 : 28);
    }

    private int surface() {
        if (Design.glass()) return skin.card;
        return Design.frosted() ? Design.cardColour(this) : skin.card;
    }

    private android.graphics.drawable.Drawable plate(int fill, float radius) {
        boolean glass = Design.glass();
        GradientDrawable shape;
        if (glass) {
            shape = new Design.FixedGradient();
            shape.setColor(fill);
        } else if (Design.fluent()) {
            shape = new Design.FixedGradient(GradientDrawable.Orientation.TOP_BOTTOM, new int[] {fill, fill});
        } else {
            shape = new Design.FixedGradient();
            shape.setColor(fill);
        }
        shape.setCornerRadius(radius);
        if (Design.fluent()) shape.setStroke(Math.max(1, dp(1)), Expressive.mix(fill, skin.text, 0.12f));
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(radius);
        mask.setColor(0xFFFFFFFF);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple()), shape, mask);
    }

    private void lift(TextView view, int ink) {
        boolean light = NavBar.bright(ink) > 0.5f;
        view.setShadowLayer(dp(4), 0, dp(1), light ? 0x59000000 : 0x40FFFFFF);
    }

    private void paintName(TextView view, String text) {
        Object[] args = {text, null};
        Badge.art(view, args);
        boolean[] inside = ArtHooks.inside();
        boolean was = inside[0];
        inside[0] = true;
        try {
            view.setText((CharSequence) args[0], TextView.BufferType.SPANNABLE);
        } finally {
            inside[0] = was;
        }
    }

    private String ownName() {
        String name = Account.profileName();
        if (name == null || name.trim().length() == 0) return "KitsuneT";
        String uid = Account.id();
        if (uid == null) return name;
        try {
            return name + Badges.marksFor(uid) + Looks.mark(uid);
        } catch (Throwable error) {
            return name;
        }
    }

    private static Bitmap heroFace;
    private static String heroFaceOf;

    private View avatar(int sizeDp, int fallback) {
        final ImageView view = new ImageView(this);
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline outline) { outline.setOval(0, 0, v.getWidth(), v.getHeight()); }
        });
        view.setClipToOutline(true);
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(fallback);
        view.setBackground(round);
        final String address = Account.profileAvatar();
        if (heroFace != null && address != null && address.equals(heroFaceOf)) view.setImageBitmap(heroFace);
        else if (address != null && address.startsWith("https://")) {
            Net.away("settings avatar", () -> {
                try {
                    byte[] raw = Net.bytes(address);
                    if (raw == null) return;
                    android.graphics.BitmapFactory.Options how = new android.graphics.BitmapFactory.Options();
                    how.inJustDecodeBounds = true;
                    android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length, how);
                    how.inSampleSize = 1;
                    while (Math.max(how.outWidth, how.outHeight) / how.inSampleSize > 320) how.inSampleSize *= 2;
                    how.inJustDecodeBounds = false;
                    final Bitmap decoded = android.graphics.BitmapFactory.decodeByteArray(raw, 0, raw.length, how);
                    if (decoded == null) return;
                    heroFace = decoded;
                    heroFaceOf = address;
                    view.post(() -> view.setImageBitmap(decoded));
                } catch (Throwable error) {
                    Diary.detail("settings avatar: " + error);
                }
            });
        } else {
            view.setImageDrawable(SettingsGlyph.make("account_circle", Expressive.mix(fallback, 0xFF000000, 0.45f)));
            view.setScaleType(ImageView.ScaleType.FIT_CENTER);
            int pad = dp(sizeDp / 6);
            view.setPadding(pad, pad, pad, pad);
        }
        view.setLayoutParams(new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)));
        return view;
    }

    private View heroButton(View inside, int ink, String said, View.OnClickListener tap) {
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor((ink & 0xFFFFFF) | 0x1F000000);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(0xFFFFFFFF);
        box.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf((ink & 0xFFFFFF) | 0x33000000), round, mask));
        android.widget.FrameLayout.LayoutParams middle = new android.widget.FrameLayout.LayoutParams(dp(44), dp(44), Gravity.CENTER);
        box.addView(inside, middle);
        if (said != null) box.setContentDescription(said);
        if (tap != null) box.setOnClickListener(tap);
        Motion.touch(box);
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(dp(48), dp(48));
        place.leftMargin = dp(6);
        box.setLayoutParams(place);
        return box;
    }

    private ImageView glyphView(android.graphics.drawable.Drawable drawable) {
        ImageView view = new ImageView(this);
        view.setImageDrawable(drawable);
        view.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        view.setPadding(dp(10), dp(10), dp(10), dp(10));
        return view;
    }

    private int md3ThemeSeed() {
        if (Themes.isEnabled() && Themes.isMaterial()) {
            int s = MaterialSeeds.seed();
            if (s != 0) return s;
            int wp = Accent.fromWallpaper();
            if (wp != 0) return wp;
        }
        return Accent.colour();
    }

    private int md3Harmonic(double turnDegrees, double chroma, double darkTone) {
        int base = md3ThemeSeed();
        double tone;
        if (skin.dark()) {
            tone = darkTone;
        } else {
            if (darkTone < 38.0) tone = darkTone + 8.0;
            else if (darkTone < 60.0) tone = darkTone + 6.0;
            else tone = Math.min(92.0, darkTone + 5.0);
        }
        double ch = skin.dark() ? chroma : chroma * 0.85;
        return MaterialSeeds.tone(base, ch, turnDegrees, tone);
    }

    private int md3Pastel(int colour) {
        double tone = skin.dark() ? 82.0 : 88.0;
        double ch = skin.dark() ? 40.0 : 32.0;
        return MaterialSeeds.tone(colour, ch, 0, tone);
    }

    private int md3TileBg(int pastel) {
        return skin.dark() ? pastel : Expressive.mix(pastel, 0xFFFFFFFF, 0.14f);
    }

    private int md3TileInk(int bg) {
        float luma = (0.299f * Color.red(bg) + 0.587f * Color.green(bg) + 0.114f * Color.blue(bg)) / 255f;
        return luma > 0.50f ? Expressive.mix(0xFF0A110C, bg, 0.15f) : Expressive.mix(0xFFFFFFFF, bg, 0.10f);
    }

    private int md3DarkPill(int accent) {
        return Expressive.mix(0xFF0A140D, accent, 0.15f);
    }

    private View md3HeroButton(View inside, int fill, int ink, int radiusDp, String said, View.OnClickListener tap) {
        FrameLayout box = new FrameLayout(this);
        GradientDrawable shape = new Design.FixedGradient();
        shape.setCornerRadius(dp(radiusDp));
        shape.setColor(fill);
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(dp(radiusDp));
        mask.setColor(0xFFFFFFFF);
        box.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((ink & 0xFFFFFF) | 0x33000000), shape, mask));
        boolean wide = "coins".equals(inside.getTag());
        box.addView(inside, new FrameLayout.LayoutParams(wide ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(42), dp(42), Gravity.CENTER));
        if (said != null) box.setContentDescription(said);
        if (tap != null) box.setOnClickListener(tap);
        Motion.touch(box);
        if (wide) box.setMinimumWidth(dp(44));
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(wide ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(44), dp(44));
        place.leftMargin = dp(6);
        box.setLayoutParams(place);
        return box;
    }

    private static final class ClipFrame extends FrameLayout {
        private final float[] radii;
        private final android.graphics.Path clip = new android.graphics.Path();
        private final android.graphics.RectF box = new android.graphics.RectF();

        ClipFrame(Context context, float[] corners) {
            super(context);
            this.radii = corners;
        }

        @Override
        protected void dispatchDraw(android.graphics.Canvas canvas) {
            box.set(0, 0, getWidth(), getHeight());
            clip.reset();
            clip.addRoundRect(box, radii, android.graphics.Path.Direction.CW);
            int save = canvas.save();
            canvas.clipPath(clip);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        }
    }

    private int[] md3WatermarkTones(int bg) {
        float luma = (0.299f * Color.red(bg) + 0.587f * Color.green(bg) + 0.114f * Color.blue(bg)) / 255f;
        if (luma > 0.50f) {
            return new int[] {0xB8FFFFFF, 0x10FFFFFF};
        }
        int tint = Expressive.mix(bg, 0xFFFFFFFF, 0.52f);
        return new int[] {(tint & 0xFFFFFF) | 0x7A000000, (tint & 0xFFFFFF) | 0x0E000000};
    }

    private View heroBlobs(final int base) {
        final int cloud = (Expressive.mix(base, 0xFFFFFFFF, 0.58f) & 0xFFFFFF) | 0x58000000;
        final int soft = (Expressive.mix(base, 0xFFFFFFFF, 0.45f) & 0xFFFFFF) | 0x38000000;
        final boolean animate = Motion.enabled(this) && !DevicePerformance.light();
        return new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Path path = new android.graphics.Path();
            private final long started = android.os.SystemClock.uptimeMillis();
            {
                setWillNotDraw(false);
                setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                float w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                float phase = animate ? (android.os.SystemClock.uptimeMillis() - started) * 0.00045f : 0f;
                float drift = (float) Math.sin(phase) * dp(5);
                paint.setStyle(android.graphics.Paint.Style.FILL);
                paint.setColor(cloud);
                Expressive.shape(path, Expressive.COOKIE9, w * 0.34f + drift * 0.4f, h * 0.23f - drift * 0.3f, w * 0.075f, 1.0f, phase * 8f);
                canvas.drawPath(path, paint);
                Expressive.shape(path, Expressive.COOKIE9, w * 0.84f - drift * 0.5f, h * 0.44f + drift * 0.3f, w * 0.125f, 1.0f, -phase * 7f);
                canvas.drawPath(path, paint);
                Expressive.shape(path, Expressive.BURST12, w * 0.16f + drift * 0.6f, h * 0.72f - drift * 0.3f, w * 0.21f, 1.15f, phase * 5f);
                canvas.drawPath(path, paint);
                paint.setColor(soft);
                canvas.drawCircle(w * 0.59f - drift * 0.3f, h * 0.66f + drift * 0.4f, w * 0.036f, paint);
                if (animate && isAttachedToWindow() && isShown()) postInvalidateOnAnimation();
            }
        };
    }

    private View heroCard() {
        final int accent = Accent.colour();
        final int heroBg = skin.dark() ? md3Harmonic(0, 44, 68) : md3Harmonic(0, 46, 56);
        final int pillBg = md3DarkPill(accent);
        final int pillInk = Expressive.mix(md3Harmonic(0, 40, 84), 0xFFFFFFFF, 0.25f);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(0, statusBar(), 0, dp(4));

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), dp(8), dp(12), 0);
        ImageView arrow = glyphView(SettingsGlyph.make("arrow_forward", pillInk));
        arrow.setScaleX(-1f);
        View back = md3HeroButton(arrow, pillBg, pillInk, 22, "TikTok", v -> goBack());
        ((LinearLayout.LayoutParams) back.getLayoutParams()).leftMargin = 0;
        bar.addView(back);

        float pillR = dp(22);
        ClipFrame whoBox = new ClipFrame(this, new float[] {pillR, pillR, pillR, pillR, pillR, pillR, pillR, pillR});
        GradientDrawable whoBg = new Design.FixedGradient();
        whoBg.setCornerRadius(pillR);
        whoBg.setColor(pillBg);
        whoBox.setBackground(whoBg);
        ImageView pillNote = new ImageView(this);
        pillNote.setImageDrawable(SettingsGlyph.gradient("music_note",
                (heroBg & 0xFFFFFF) | 0x36000000, (heroBg & 0xFFFFFF) | 0x06000000));
        pillNote.setRotation(10f);
        pillNote.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams noteAt = new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.END | Gravity.CENTER_VERTICAL);
        noteAt.rightMargin = dp(2);
        noteAt.topMargin = dp(4);
        whoBox.addView(pillNote, noteAt);

        LinearLayout who = new LinearLayout(this);
        who.setOrientation(LinearLayout.HORIZONTAL);
        who.setGravity(Gravity.CENTER_VERTICAL);
        who.setPadding(dp(6), dp(4), dp(12), dp(4));
        who.addView(avatar(32, Expressive.mix(heroBg, 0xFFFFFFFF, 0.35f)));
        final TextView nick = new TextView(this);
        nick.setTextColor(0xFFFFFFFF);
        nick.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        nick.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        nick.setIncludeFontPadding(false);
        nick.setSingleLine(true);
        nick.setEllipsize(android.text.TextUtils.TruncateAt.END);
        nick.setPadding(dp(8), 0, 0, 0);
        paintName(nick, ownName());
        nick.setOnClickListener(v -> { Cats.tapped(nick); developerTap(); });
        who.addView(nick, grow());
        whoBox.addView(who, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams whoAt = new LinearLayout.LayoutParams(0, dp(44), 1f);
        whoAt.leftMargin = dp(8);
        whoAt.rightMargin = dp(2);
        bar.addView(whoBox, whoAt);

        if (Goodies.on()) bar.addView(md3HeroButton(CoinsScreen.button(this, pillInk, dp(42)), pillBg, pillInk, 16, null, null));
        bar.addView(md3HeroButton(Mailbox.button(this, pillInk, dp(42)), pillBg, pillInk, 16, null, null));
        final boolean open = searchOpen || searchQuery.length() > 0;
        bar.addView(md3HeroButton(glyphView(open ? SettingsGlyph.make("close", pillInk) : new Expressive.Magnifier(pillInk)),
                pillBg, pillInk, 16, Text.SEARCH, v -> {
            if (open) { searchOpen = false; hideKeyboard(); runSearch(""); }
            else { searchOpen = true; rebuild(); }
        }));
        hero.addView(bar);

        LinearLayout brand = new LinearLayout(this);
        brand.setOrientation(LinearLayout.VERTICAL);
        brand.setGravity(Gravity.CENTER_HORIZONTAL);
        brand.setPadding(dp(20), dp(16), dp(20), dp(18));
        TextView word = new TextView(this);
        word.setText(Version.LITE ? "KitsuneT Lite" : "KitsuneT");
        word.setTextColor(0xFFFFFFFF);
        word.setTextSize(TypedValue.COMPLEX_UNIT_SP, 37);
        word.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        word.setLetterSpacing(-0.02f);
        word.setIncludeFontPadding(false);
        word.setGravity(Gravity.CENTER_HORIZONTAL);
        word.setShadowLayer(dp(4), 0, dp(1), 0x22000000);
        word.setOnClickListener(v -> { Cats.tapped(word); developerTap(); });
        brand.addView(word, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        TextView ver = new TextView(this);
        ver.setText("v" + Version.MOD);
        ver.setTextColor(0xECFFFFFF);
        ver.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        ver.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        ver.setIncludeFontPadding(false);
        ver.setShadowLayer(dp(3), 0, dp(1), 0x1E000000);
        LinearLayout.LayoutParams verAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        verAt.topMargin = dp(2);
        brand.addView(ver, verAt);
        hero.addView(brand);

        LinearLayout links = new LinearLayout(this);
        links.setOrientation(LinearLayout.HORIZONTAL);
        int chBg = md3Harmonic(18, 38, 30);
        int foBg = md3Harmonic(-24, 34, 48);
        int srBg = md3Harmonic(44, 42, 84);
        headerLink(links, Text.CHANNEL, "telegram_plane", CHANNEL, chBg, md3TileInk(chBg), 1.55f, true,
                new float[] {dp(28), dp(28), dp(16), dp(16), dp(16), dp(16), dp(24), dp(24)});
        headerLink(links, Text.FORUM, "group", FORUM, foBg, md3TileInk(foBg), 1.0f, false,
                new float[] {dp(18), dp(18), dp(18), dp(18), dp(18), dp(18), dp(18), dp(18)});
        headerLink(links, Text.SOURCE, "forgejo_branch", GIT, srBg, md3TileInk(srBg), 1.0f, false,
                new float[] {dp(16), dp(16), dp(28), dp(28), dp(24), dp(24), dp(16), dp(16)});
        LinearLayout.LayoutParams laneAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(86));
        laneAt.leftMargin = laneAt.rightMargin = edge();
        hero.addView(links, laneAt);

        GradientDrawable sky = new GradientDrawable();
        sky.setColor(heroBg);
        float r = dp(34);
        sky.setCornerRadii(new float[] {0, 0, 0, 0, r, r, r, r});
        FrameLayout skyBox = new FrameLayout(this);
        skyBox.setBackground(sky);
        skyBox.setOutlineProvider(android.view.ViewOutlineProvider.BACKGROUND);
        skyBox.setClipToOutline(true);
        skyBox.addView(heroBlobs(heroBg), new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        FrameLayout frame = new FrameLayout(this);
        FrameLayout.LayoutParams skyAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        skyAt.bottomMargin = dp(44);
        frame.addView(skyBox, skyAt);
        frame.addView(hero, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        place.bottomMargin = dp(4);
        frame.setLayoutParams(place);
        heroView = frame;
        return frame;
    }

    private static Bitmap brandMark;

    private Bitmap brandMark() {
        if (brandMark != null) return brandMark;
        try {
            byte[] png = android.util.Base64.decode(Emblem.PNG, android.util.Base64.DEFAULT);
            Bitmap whole = android.graphics.BitmapFactory.decodeByteArray(png, 0, png.length);
            if (whole == null) return null;
            int w = whole.getWidth(), h = whole.getHeight();
            brandMark = Bitmap.createBitmap(whole, w / 6, h / 6, w * 2 / 3, h * 2 / 3);
        } catch (Throwable error) {
            Diary.detail("settings brand: " + error);
        }
        return brandMark;
    }

    private void headerLink(LinearLayout links, String title, String glyph, String url,
                            int colour, int ink, float weight, boolean wide, float[] corners) {
        ClipFrame button = new ClipFrame(this, corners);
        GradientDrawable fill = new Design.FixedGradient();
        fill.setColor(android.content.res.ColorStateList.valueOf(colour));
        fill.setCornerRadii(corners);
        button.setBackground(fill);
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(android.content.res.ColorStateList.valueOf(Color.WHITE));
        mask.setCornerRadii(corners);
        button.setForeground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((ink & 0xFFFFFF) | 0x2E000000), null, mask));

        int hi = (ink == 0xFFFFFFFF || (0.299f * Color.red(colour) + 0.587f * Color.green(colour) + 0.114f * Color.blue(colour)) / 255f <= 0.50f)
                ? 0xCCFFFFFF : 0xD8FFFFFF;
        int lo = 0x22FFFFFF;
        ImageView mark = new ImageView(this);
        mark.setImageDrawable(SettingsGlyph.gradient(glyph, hi, lo));
        mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (wide) {
            mark.setRotation(-6f);
            FrameLayout.LayoutParams markAt = new FrameLayout.LayoutParams(dp(72), dp(72), Gravity.END | Gravity.CENTER_VERTICAL);
            markAt.rightMargin = dp(4);
            button.addView(mark, markAt);
            TextView label = new TextView(this);
            label.setText(title);
            label.setTextColor(ink);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17.5f);
            label.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams labelAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START | Gravity.CENTER_VERTICAL);
            labelAt.leftMargin = dp(16);
            button.addView(label, labelAt);
        } else {
            FrameLayout.LayoutParams markAt = new FrameLayout.LayoutParams(dp(54), dp(54), Gravity.CENTER_HORIZONTAL | Gravity.TOP);
            markAt.topMargin = dp(6);
            button.addView(mark, markAt);
            TextView label = new TextView(this);
            label.setText(title);
            label.setTextColor(ink);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
            label.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            label.setSingleLine(true);
            label.setEllipsize(android.text.TextUtils.TruncateAt.END);
            label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams labelAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER_HORIZONTAL | Gravity.BOTTOM);
            labelAt.bottomMargin = dp(9);
            button.addView(label, labelAt);
        }
        button.setContentDescription(title);
        button.setFocusable(true);
        button.setOnClickListener(v -> open(url));
        Motion.touch(button);
        LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, weight);
        if (links.getChildCount() > 0) at.setMarginStart(dp(8));
        links.addView(button, at);
    }

    private View heroView;
    private View dock;
    private boolean dockShown;

    private View buildDock() {
        final int ink = onAccent();
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(16), 0, dp(22), 0);
        pill.setBackground(plateSolid(Accent.colour(), dp(Design.fluent() ? 8 : 26)));
        pill.setElevation(dp(6));
        Bitmap mark = brandMark();
        if (mark != null) {
            ImageView logo = new ImageView(this);
            logo.setImageBitmap(mark);
            logo.setColorFilter(ink, android.graphics.PorterDuff.Mode.SRC_IN);
            LinearLayout.LayoutParams logoAt = new LinearLayout.LayoutParams(dp(26), dp(26));
            logoAt.rightMargin = dp(10);
            pill.addView(logo, logoAt);
        }
        TextView word = new TextView(this);
        word.setText(Version.LITE ? "KitsuneT Lite" : "KitsuneT");
        word.setTextColor(ink);
        word.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        word.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        lift(word, ink);
        pill.addView(word);
        pill.setContentDescription(Local.of("Наверх"));
        Motion.touch(pill);
        pill.setOnClickListener(v -> {
            android.animation.ObjectAnimator up = android.animation.ObjectAnimator.ofInt(page, "scrollY", page.getScrollY(), 0);
            up.setDuration(Math.min(700L, 260L + page.getScrollY() / 6L));
            up.setInterpolator(Motion.EMPHASIZED);
            up.start();
        });
        pill.setVisibility(View.INVISIBLE);
        pill.setAlpha(0f);
        return pill;
    }

    private void updateDock(boolean animate) {
        // the floating KitsuneT pill that slid in on scrolling made the page stutter; it is not shown any more
        if (dock != null) { dock.setVisibility(View.INVISIBLE); dock.setAlpha(0f); }
        if (dock == null || true) return;
        if (Design.glass()) {
            float shown = heroView == null ? 0f : (page.getScrollY() - (heroView.getBottom() - dp(76))) / (float) dp(40);
            shown = Math.max(0f, Math.min(1f, shown));
            dock.setAlpha(shown);
            dock.setVisibility(shown > 0f ? View.VISIBLE : View.INVISIBLE);
            dock.setClickable(shown > 0.5f);
            if (heroView != null) heroView.setAlpha(1f - shown * 0.85f);
            return;
        }
        boolean want = heroView != null && heroView.isAttachedToWindow() && page.getScrollY() > heroView.getBottom() - dp(64);
        if (want == dockShown) return;
        dockShown = want;
        dock.animate().cancel();
        if (want) {
            dock.setVisibility(View.VISIBLE);
            if (!animate || !Motion.enabled(this)) { dock.setAlpha(1f); dock.setTranslationY(0f); dock.setScaleX(1f); dock.setScaleY(1f); return; }
            dock.setAlpha(0f);
            dock.setTranslationY(-dp(18));
            dock.setScaleX(0.85f);
            dock.setScaleY(0.85f);
            dock.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(320L)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start();
        } else {
            if (!animate || !Motion.enabled(this)) { dock.setAlpha(0f); dock.setVisibility(View.INVISIBLE); return; }
            dock.animate().alpha(0f).translationY(-dp(14)).scaleX(0.9f).scaleY(0.9f).setDuration(180L)
                    .setInterpolator(Motion.IN).withEndAction(() -> { if (!dockShown && dock != null) dock.setVisibility(View.INVISIBLE); }).start();
        }
    }

    private android.view.ViewTreeObserver.OnGlobalLayoutListener liftWatch;

    private void glassSearch() {
        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(16), 0, dp(6), 0);
        GradientDrawable glass = new Design.FixedGradient();
        glass.setCornerRadius(dp(25));
        glass.setColor((Expressive.mix(skin.card, skin.text, 0.06f) & 0xFFFFFF) | 0xF2000000);
        glass.setStroke(Math.max(1, dp(1) / 2), (skin.text & 0xFFFFFF) | 0x26000000);
        pill.setBackground(glass);
        pill.setElevation(dp(8));
        ImageView lens = new ImageView(this);
        lens.setImageDrawable(new Expressive.Magnifier(skin.muted()));
        pill.addView(lens, new LinearLayout.LayoutParams(dp(20), dp(20)));
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(searchQuery);
        input.setHint(Local.of("Поиск"));
        input.setHintTextColor(skin.muted());
        input.setTextColor(skin.text);
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.setPadding(dp(10), 0, dp(6), 0);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((view, action, event) -> {
            if (action == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                runSearch(input.getText().toString());
                return true;
            }
            return false;
        });
        pill.addView(input, grow());
        final ImageView clear = glyphView(SettingsGlyph.make("close", skin.muted()));
        clear.setContentDescription(Text.SEARCH_CLEAR);
        clear.setVisibility(searchQuery.length() > 0 ? View.VISIBLE : View.GONE);
        clear.setOnClickListener(v -> {
            input.setText("");
            input.clearFocus();
            hideKeyboard();
            if (searchQuery.length() > 0) runSearch("");
        });
        pill.addView(clear, new LinearLayout.LayoutParams(dp(40), dp(40)));
        input.setOnFocusChangeListener((v, focused) -> clear.setVisibility(focused || input.length() > 0 ? View.VISIBLE : View.GONE));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50), Gravity.BOTTOM);
        at.leftMargin = at.rightMargin = dp(16);
        at.bottomMargin = navigationBar() + dp(12);
        floatingSearch = pill;
        root.addView(pill, at);
        root.setFocusableInTouchMode(true);
        root.requestFocus();
        liftWatch = () -> {
            if (floatingSearch == null || android.os.Build.VERSION.SDK_INT < 30) return;
            android.view.WindowInsets insets = root.getRootWindowInsets();
            if (insets == null) return;
            int keyboard = insets.getInsets(android.view.WindowInsets.Type.ime()).bottom;
            int[] where = new int[2];
            root.getLocationOnScreen(where);
            int bottom = where[1] + root.getHeight() - navigationBar() - dp(12);
            int keyboardTop = getResources().getDisplayMetrics().heightPixels + statusBarAllowance() - keyboard;
            float lift = keyboard > 0 ? Math.min(0, keyboardTop - dp(10) - bottom) : 0;
            if (floatingSearch.getTranslationY() != lift) floatingSearch.setTranslationY(lift);
        };
        root.getViewTreeObserver().addOnGlobalLayoutListener(liftWatch);
    }

    private int statusBarAllowance() {
        android.util.DisplayMetrics real = new android.util.DisplayMetrics();
        getWindowManager().getDefaultDisplay().getRealMetrics(real);
        return real.heightPixels - getResources().getDisplayMetrics().heightPixels;
    }

    private View quickChips(boolean withBanner) {
        java.util.List<View> chips = new java.util.ArrayList<>();
        chips.add(chip("visibility_off", Local.of("Призрак"), Ghost.on(Ghost.KEY), on -> Ghost.set(Ghost.KEY, on),
                Local.of("Никто не увидит, что ты в сети, читаешь или печатаешь, смотрел историю или профиль. «В сети» спрячется после перезапуска TikTok."), null));
        chips.add(chip("speed", Local.of("Быстрый режим"), DevicePerformance.light(), DevicePerformance::setLight,
                Local.of("Убирает живое размытие, вращение аватарок, градиенты и тяжёлую анимацию. Помогает, когда телефон греется или TikTok тормозит."), null));
        chips.add(chip("fast_forward", Local.of("Спонсор-блок"), SponsorBlock.enabled(), on -> SponsorBlock.set(SponsorBlock.KEY_ON, on),
                null, () -> openShelf("sponsor")));
        if (MotionCues.available(this)) chips.add(chip("animation", Local.of("Укачивание"), MotionCues.enabled(), on -> MotionCues.setEnabled(this, on),
                Local.of("Точки по краям экрана двигаются вместе с машиной, как на iPhone. Глазам становится понятно, что ты едешь, и меньше укачивает."), null));
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(edge(), dp(8), edge(), 0);
        if (false && withBanner) {
            try {
                float br = dp(24);
                View banner = supportCard(new float[] {br, br, br, br, br, br, br, br});
                LinearLayout.LayoutParams bannerAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                bannerAt.bottomMargin = dp(8);
                box.addView(banner, bannerAt);
            } catch (Throwable error) {
                Diary.note("support banner: " + error);
            }
        }
        int gap = dp(8);
        for (int i = 0; i < chips.size(); i += 2) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2 && i + c < chips.size(); c++) {
                View tile = chips.get(i + c);
                LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, dp(96), 1f);
                if (c > 0) at.leftMargin = gap;
                row.addView(tile, at);
            }
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (i > 0) at.topMargin = gap;
            box.addView(row, at);
        }
        return box;
    }

    private static final int JOINED = 0x7e0c0650, LIT = 0x7e0c0651;

    private View chip(final String picture, final String title, final boolean initialOn, final Setting setting, final String note, final Runnable settings) {
        final int activeBg = md3Harmonic(0, 42, 83);
        final int idleBg = surface();
        final int activeInk = md3TileInk(activeBg);
        final int idleInk = skin.text;
        final float corner = dp(24);
        final float[] corners = {corner, corner, corner, corner, corner, corner, corner, corner};

        final GradientDrawable fillShape = new Design.FixedGradient();
        fillShape.setCornerRadius(corner);
        fillShape.setColor(initialOn ? activeBg : idleBg);
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(corner);
        mask.setColor(0xFFFFFFFF);

        final ClipFrame chip = new ClipFrame(this, corners);
        chip.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(ripple()), fillShape, mask));
        chip.setTag(LIT, initialOn);

        final ImageView bgIcon = new ImageView(this);
        bgIcon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        bgIcon.setImageDrawable(SettingsGlyph.gradient(picture,
                initialOn ? ((activeInk & 0xFFFFFF) | 0x4A000000) : ((idleInk & 0xFFFFFF) | 0x3A000000),
                initialOn ? ((activeInk & 0xFFFFFF) | 0x0A000000) : ((idleInk & 0xFFFFFF) | 0x06000000)));
        FrameLayout.LayoutParams bgAt = new FrameLayout.LayoutParams(dp(84), dp(84), Gravity.END | Gravity.BOTTOM);
        bgAt.rightMargin = -dp(4);
        bgAt.bottomMargin = -dp(12);
        chip.addView(bgIcon, bgAt);

        final ImageView[] gearBtn = new ImageView[1];
        final GradientDrawable[] gearBg = new GradientDrawable[1];
        if (settings != null) {
            ImageView gear = new ImageView(this);
            gear.setPadding(dp(6), dp(6), dp(6), dp(6));
            GradientDrawable gb = new Design.FixedGradient();
            gb.setCornerRadius(dp(10));
            gb.setColor(initialOn ? activeInk : ((idleInk & 0xFFFFFF) | 0x16000000));
            gear.setBackground(gb);
            gear.setImageDrawable(SettingsGlyph.make("settings", initialOn ? activeBg : idleInk));
            gear.setContentDescription(Local.of("Настроить"));
            gear.setOnClickListener(v -> settings.run());
            Motion.touch(gear);
            FrameLayout.LayoutParams gearAt = new FrameLayout.LayoutParams(dp(30), dp(30), Gravity.START | Gravity.TOP);
            gearAt.leftMargin = dp(12);
            gearAt.topMargin = dp(12);
            chip.addView(gear, gearAt);
            gearBtn[0] = gear;
            gearBg[0] = gb;
        }

        final M3Switch toggle = new M3Switch(this);
        toggle.colours(Accent.colour(), skin.muted(), initialOn ? activeBg : idleBg);
        if (initialOn) toggle.inverted(activeInk, activeBg);
        toggle.setChecked(initialOn);
        FrameLayout.LayoutParams swAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.TOP);
        swAt.topMargin = dp(12);
        swAt.rightMargin = dp(12);
        chip.addView(toggle, swAt);

        final TextView name = new TextView(this);
        name.setText(title);
        name.setTextColor(initialOn ? activeInk : idleInk);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        name.setIncludeFontPadding(false);
        FrameLayout.LayoutParams nameAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START | Gravity.BOTTOM);
        nameAt.leftMargin = dp(14);
        nameAt.rightMargin = dp(14);
        nameAt.bottomMargin = dp(12);
        chip.addView(name, nameAt);

        final android.animation.ValueAnimator[] anim = new android.animation.ValueAnimator[1];
        final int[] curColor = {initialOn ? activeBg : idleBg};
        toggle.setOnChanged(checked -> {
            setting.set(checked);
            chip.setTag(LIT, checked);
            chip.setContentDescription(title + ", " + (checked ? Local.of("включено") : Local.of("выключено")));
            int targetBg = checked ? activeBg : idleBg;
            int targetInk = checked ? activeInk : idleInk;
            bgIcon.setImageDrawable(SettingsGlyph.gradient(picture,
                    checked ? ((activeInk & 0xFFFFFF) | 0x4A000000) : ((idleInk & 0xFFFFFF) | 0x3A000000),
                    checked ? ((activeInk & 0xFFFFFF) | 0x0A000000) : ((idleInk & 0xFFFFFF) | 0x06000000)));
            name.setTextColor(targetInk);
            if (gearBtn[0] != null && gearBg[0] != null) {
                gearBg[0].setColor(checked ? activeInk : ((idleInk & 0xFFFFFF) | 0x16000000));
                gearBtn[0].setImageDrawable(SettingsGlyph.make("settings", checked ? activeBg : idleInk));
            }
            toggle.colours(Accent.colour(), skin.muted(), targetBg);
            toggle.inverted(checked ? activeInk : 0, checked ? activeBg : 0);
            if (anim[0] != null) anim[0].cancel();
            if (Motion.enabled(this)) {
                final int from = curColor[0];
                final android.animation.ArgbEvaluator eval = new android.animation.ArgbEvaluator();
                android.animation.ValueAnimator va = android.animation.ValueAnimator.ofFloat(0f, 1f);
                va.setDuration(220L);
                va.setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f));
                va.addUpdateListener(a -> {
                    int c = (Integer) eval.evaluate((Float) a.getAnimatedValue(), from, targetBg);
                    curColor[0] = c;
                    fillShape.setColor(c);
                });
                anim[0] = va;
                va.start();
            } else {
                curColor[0] = targetBg;
                fillShape.setColor(targetBg);
            }
        });

        chip.setContentDescription(title + ", " + (initialOn ? Local.of("включено") : Local.of("выключено")));
        Motion.touch(chip);
        chip.setOnClickListener(v -> toggle.performClick());
        if (note != null) {
            chip.setOnLongClickListener(v -> {
                Panel.with(this, skin, title).text(note).primary(Local.of("Понятно"), null).show();
                return true;
            });
        }
        return chip;
    }

    private void morph(final View chip, boolean on, float from, final Runnable done) {
        if (!Motion.enabled(this) || navigating) { done.run(); return; }
        final int start = on ? Accent.colour() : surface();
        final int end = on ? surface() : Accent.colour();
        final float to = dp(Design.fluent() ? 6 : on ? 24 : 14);
        final GradientDrawable shape = new Design.FixedGradient();
        final float[] fixed = chip.getTag(JOINED) instanceof float[] ? (float[]) chip.getTag(JOINED) : null;
        if (fixed != null) shape.setCornerRadii(fixed); else shape.setCornerRadius(from);
        shape.setColor(start);
        chip.setBackground(shape);
        final android.animation.ArgbEvaluator colours = new android.animation.ArgbEvaluator();
        android.animation.ValueAnimator move = android.animation.ValueAnimator.ofFloat(0f, 1f);
        move.setDuration(300L);
        move.setInterpolator(new android.view.animation.OvershootInterpolator(1.6f));
        move.addUpdateListener(a -> {
            float t = (Float) a.getAnimatedValue();
            if (fixed == null) shape.setCornerRadius(Math.max(0f, from + (to - from) * t));
            shape.setColor((Integer) colours.evaluate(Math.max(0f, Math.min(1f, t)), start, end));
        });
        move.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator animation) { done.run(); }
        });
        chip.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90L).withEndAction(() -> chip.animate().scaleX(1f).scaleY(1f).setDuration(220L)
                .setInterpolator(new android.view.animation.OvershootInterpolator(2f)).start()).start();
        move.start();
    }

    private android.graphics.drawable.Drawable plateSolid(int fill, float radius) {
        GradientDrawable shape = new Design.FixedGradient();
        shape.setCornerRadius(radius);
        shape.setColor(fill);
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(radius);
        mask.setColor(0xFFFFFFFF);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple()), shape, mask);
    }

    private ClipFrame md3BentoTile(String title, View watermark, FrameLayout.LayoutParams wmAt,
                                   View miniBadge, int bg, float[] corners, boolean alignEnd, View.OnClickListener tap) {
        final int ink = md3TileInk(bg);
        ClipFrame tile = new ClipFrame(this, corners);
        tile.setBackground(plateCorners(bg, corners));
        tile.setContentDescription(title);
        Motion.touch(tile);
        tile.setOnClickListener(tap);
        if (watermark != null) {
            tile.addView(watermark, wmAt);
        }
        if (alignEnd) {
            TextView label = new TextView(this);
            label.setText(title);
            label.setTextColor(ink);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
            label.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            label.setIncludeFontPadding(false);
            FrameLayout.LayoutParams lblAt = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.END | Gravity.CENTER_VERTICAL);
            lblAt.rightMargin = dp(18);
            tile.addView(label, lblAt);
        } else {
            LinearLayout bottom = new LinearLayout(this);
            bottom.setOrientation(LinearLayout.VERTICAL);
            bottom.setGravity(Gravity.START | Gravity.BOTTOM);
            if (miniBadge != null) {
                LinearLayout.LayoutParams mbAt = miniBadge.getLayoutParams() instanceof LinearLayout.LayoutParams
                        ? (LinearLayout.LayoutParams) miniBadge.getLayoutParams()
                        : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                mbAt.bottomMargin = dp(6);
                bottom.addView(miniBadge, mbAt);
            }
            TextView label = new TextView(this);
            label.setText(title);
            label.setTextColor(ink);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
            label.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
            label.setIncludeFontPadding(false);
            label.setMaxLines(2);
            bottom.addView(label);
            FrameLayout.LayoutParams botAt = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.START | Gravity.BOTTOM);
            botAt.leftMargin = dp(14);
            botAt.rightMargin = dp(12);
            botAt.bottomMargin = dp(12);
            tile.addView(bottom, botAt);
        }
        return tile;
    }

    private View md3Glyph(String name, int ink, int sizeDp) {
        ImageView view = new ImageView(this);
        view.setImageDrawable(SettingsGlyph.make(name, ink));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp));
        view.setLayoutParams(size);
        return view;
    }

    private View md3ProfileChip(int bg, int ink) {
        FrameLayout box = new FrameLayout(this);
        GradientDrawable shape = new Design.FixedGradient();
        shape.setCornerRadius(dp(9));
        shape.setColor(ink);
        box.setBackground(shape);
        String id = "supporter";
        try {
            for (Mine.Held one : Mine.held()) if (one.shown && !one.id.startsWith("gift_")) { id = one.id; break; }
        } catch (Throwable ignored) { }
        android.graphics.drawable.Drawable picture = null;
        try { picture = Badge.pictureFor(this, id, dp(22)); } catch (Throwable ignored) { }
        ImageView view = new ImageView(this);
        if (picture != null) {
            view.setImageDrawable(picture);
            view.setColorFilter(bg, android.graphics.PorterDuff.Mode.SRC_IN);
        } else {
            view.setImageDrawable(SettingsGlyph.make("music_note", bg));
        }
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        box.addView(view, new FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER));
        box.setLayoutParams(new LinearLayout.LayoutParams(dp(30), dp(30)));
        return box;
    }

    private View md3FeedPhoneArt(final int bg) {
        final int[] tones = md3WatermarkTones(bg);
        final float d = getResources().getDisplayMetrics().density;
        View art = new View(this) {
            private final android.graphics.Paint stroke = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Paint fill = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.RectF rect = new android.graphics.RectF();
            private final android.graphics.drawable.Drawable heart = SettingsGlyph.make("favorite_border", tones[0]);
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                float w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                float pad = d * 2f;
                rect.set(pad, pad, w - pad, h - pad);
                fill.setStyle(android.graphics.Paint.Style.FILL);
                fill.setShader(new android.graphics.LinearGradient(0, 0, 0, h,
                        (tones[0] & 0xFFFFFF) | 0x30000000, (tones[1] & 0xFFFFFF) | 0x05000000,
                        android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, d * 12f, d * 12f, fill);
                stroke.setStyle(android.graphics.Paint.Style.STROKE);
                stroke.setStrokeWidth(d * 2.2f);
                stroke.setShader(new android.graphics.LinearGradient(0, 0, 0, h, tones[0], tones[1], android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, d * 12f, d * 12f, stroke);
                if (heart != null) {
                    int hs = Math.round(d * 14f);
                    int hx = Math.round(w - hs - d * 8f);
                    int hy = Math.round(h * 0.36f);
                    heart.setBounds(hx, hy, hx + hs, hy + hs);
                    heart.draw(canvas);
                }
                fill.setShader(null);
                fill.setColor((tones[0] & 0xFFFFFF) | 0x66000000);
                canvas.drawRoundRect(d * 9f, h - d * 20f, w * 0.62f, h - d * 16.5f, d * 2f, d * 2f, fill);
                fill.setColor((tones[0] & 0xFFFFFF) | 0x44000000);
                canvas.drawRoundRect(d * 9f, h - d * 13f, w * 0.45f, h - d * 9.5f, d * 2f, d * 2f, fill);
            }
        };
        art.setRotation(-14f);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return art;
    }

    private View md3IconFan(int bg) {
        FrameLayout fan = new FrameLayout(this);
        fan.setClipChildren(false);
        String chosen = "";
        try { chosen = Launcher.chosen(); } catch (Throwable ignored) { }
        java.util.List<String> keys = new java.util.ArrayList<>();
        try {
            for (String k : Launcher.all()) {
                if (!k.equals(chosen)) keys.add(k);
                if (keys.size() >= 2) break;
            }
        } catch (Throwable ignored) { }
        String kSmall = keys.size() > 1 ? keys.get(1) : Launcher.CLASSIC;
        String kMid = keys.size() > 0 ? keys.get(0) : Launcher.DEFAULT;

        View vSmall = md3FanCard(kSmall, 26, 7, -8f, 0.85f);
        FrameLayout.LayoutParams p1 = new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.START | Gravity.CENTER_VERTICAL);
        p1.leftMargin = dp(6);
        p1.topMargin = dp(4);
        fan.addView(vSmall, p1);

        View vMid = md3FanCard(kMid, 38, 10, 11f, 0.94f);
        FrameLayout.LayoutParams p2 = new FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER_HORIZONTAL | Gravity.CENTER_VERTICAL);
        p2.leftMargin = dp(4);
        p2.topMargin = dp(2);
        fan.addView(vMid, p2);

        View vBig = md3FanCard(chosen, 52, 14, 0f, 1f);
        FrameLayout.LayoutParams p3 = new FrameLayout.LayoutParams(dp(52), dp(52), Gravity.END | Gravity.CENTER_VERTICAL);
        p3.rightMargin = dp(6);
        fan.addView(vBig, p3);
        return fan;
    }

    private View md3FanCard(String key, int sizeDp, final int radiusDp, float rotation, float alpha) {
        ImageView view = new ImageView(this);
        Bitmap bmp = null;
        try { bmp = Launcher.preview(key); } catch (Throwable ignored) { }
        if (bmp != null) view.setImageBitmap(bmp);
        else view.setImageDrawable(launcherIcon());
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setRotation(rotation);
        view.setAlpha(alpha);
        view.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline outline) {
                outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(radiusDp));
            }
        });
        view.setClipToOutline(true);
        view.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return view;
    }

    private View md3WideTile(int group, String watermarkGlyph, View preview, int bg, float[] corners) {
        final int ink = md3TileInk(bg);
        ClipFrame tile = new ClipFrame(this, corners);
        tile.setMinimumHeight(dp(78));
        tile.setBackground(plateCorners(bg, corners));
        tile.setContentDescription(groupName(group));
        Motion.touch(tile);
        tile.setOnClickListener(v -> openGroup(group));
        if (watermarkGlyph != null) {
            int[] tones = md3WatermarkTones(bg);
            ImageView wm = new ImageView(this);
            wm.setImageDrawable(SettingsGlyph.gradient(watermarkGlyph, tones[0], tones[1]));
            wm.setRotation(-12f);
            wm.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            FrameLayout.LayoutParams wmAt = new FrameLayout.LayoutParams(dp(84), dp(84), Gravity.END | Gravity.CENTER_VERTICAL);
            wmAt.rightMargin = dp(4);
            tile.addView(wm, wmAt);
        }
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(18), dp(14), dp(16), dp(14));
        TextView label = new TextView(this);
        label.setText(groupName(group));
        label.setTextColor(ink);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16.5f);
        label.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        label.setIncludeFontPadding(false);
        content.addView(label, grow());
        if (preview != null) {
            LinearLayout.LayoutParams art = preview.getLayoutParams() instanceof LinearLayout.LayoutParams
                    ? (LinearLayout.LayoutParams) preview.getLayoutParams()
                    : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            art.bottomMargin = 0;
            art.setMarginStart(dp(12));
            content.addView(preview, art);
        }
        tile.addView(content, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        return tile;
    }

    private View md3PluginStack(int bg) {
        int ink = md3TileInk(bg);
        int chipBg = Expressive.mix(bg, ink, 0.16f);
        LinearLayout stack = new LinearLayout(this);
        stack.setOrientation(LinearLayout.HORIZONTAL);
        int shown = Math.max(1, Math.min(3, pluginCount()));
        for (int i = 0; i < shown + 1; i++) {
            ImageView one = new ImageView(this);
            one.setImageDrawable(SettingsGlyph.make(i == shown ? "add" : "extension", ink));
            int pad = dp(6);
            one.setPadding(pad, pad, pad, pad);
            GradientDrawable box = new GradientDrawable();
            box.setCornerRadius(dp(10));
            box.setColor(chipBg);
            box.setStroke(dp(2), bg);
            one.setBackground(box);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(dp(32), dp(32));
            if (i > 0) at.leftMargin = -dp(8);
            stack.addView(one, at);
        }
        stack.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return stack;
    }

    private View bento() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(edge(), dp(12), edge(), dp(4));

        box.addView(appearanceTile(), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView heading = new TextView(this);
        heading.setText(Local.of("Разделы"));
        heading.setTextColor(skin.text);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18.5f);
        heading.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heading.setIncludeFontPadding(false);
        LinearLayout.LayoutParams headAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        headAt.topMargin = dp(18);
        headAt.bottomMargin = dp(10);
        headAt.leftMargin = dp(4);
        box.addView(heading, headAt);

        int gap = dp(8);
        float cBig = dp(30), cMed = dp(16), cWide = dp(24);

        // KitsuneT's home: its own tiles first, then the sections as Material 3 lists, which draw faster than the watermark grid
        if (kitsuneHome(box, gap, cMed, cBig)) return box;

        LinearLayout topBlock = new LinearLayout(this);
        topBlock.setOrientation(LinearLayout.HORIZONTAL);
        int profBg = md3Harmonic(-8, 36, 78);
        int profInk = md3TileInk(profBg);
        int[] profWm = md3WatermarkTones(profBg);
        ImageView noteWm = new ImageView(this);
        noteWm.setImageDrawable(SettingsGlyph.gradient("music_note", profWm[0], profWm[1]));
        noteWm.setRotation(8f);
        noteWm.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams noteAt = new FrameLayout.LayoutParams(dp(146), dp(146), Gravity.END | Gravity.TOP);
        noteAt.topMargin = -dp(12);
        noteAt.rightMargin = -dp(18);
        View profileTile = md3BentoTile(groupName(2), noteWm, noteAt, md3ProfileChip(profBg, profInk), profBg,
                new float[] {cBig, cBig, cMed, cMed, cMed, cMed, cWide, cWide}, false, v -> openGroup(2));
        LinearLayout.LayoutParams leftAt = new LinearLayout.LayoutParams(0, dp(196), 1f);
        leftAt.rightMargin = gap / 2;
        topBlock.addView(profileTile, leftAt);

        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);
        int feedBg = md3Harmonic(26, 38, 84);
        FrameLayout.LayoutParams feedWmAt = new FrameLayout.LayoutParams(dp(64), dp(82), Gravity.END | Gravity.CENTER_VERTICAL);
        feedWmAt.rightMargin = -dp(2);
        feedWmAt.topMargin = dp(6);
        View feedTile = md3BentoTile(Text.FEED, md3FeedPhoneArt(feedBg), feedWmAt, null, feedBg,
                new float[] {cMed, cMed, cBig, cBig, cMed, cMed, cMed, cMed}, false, v -> openShelf("feed"));
        LinearLayout.LayoutParams rt1 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        rt1.bottomMargin = gap / 2;
        rightCol.addView(feedTile, rt1);

        int lockBg = md3Harmonic(-34, 36, 44);
        int[] lockTones = md3WatermarkTones(lockBg);
        ImageView lockWm = new ImageView(this);
        lockWm.setImageDrawable(SettingsGlyph.gradient("lock", lockTones[0], lockTones[1]));
        lockWm.setRotation(14f);
        lockWm.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams lockAt = new FrameLayout.LayoutParams(dp(86), dp(86), Gravity.END | Gravity.CENTER_VERTICAL);
        lockAt.rightMargin = -dp(12);
        lockAt.topMargin = dp(4);
        View lockTile = md3BentoTile(ENTRY_PROTECTION, lockWm, lockAt, null, lockBg,
                new float[] {cMed, cMed, cMed, cMed, cMed, cMed, cMed, cMed}, false, v -> openShelf("applock"));
        LinearLayout.LayoutParams rt2 = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f);
        rt2.topMargin = gap / 2;
        rightCol.addView(lockTile, rt2);

        LinearLayout.LayoutParams rightAt = new LinearLayout.LayoutParams(0, dp(196), 1f);
        rightAt.leftMargin = gap / 2;
        topBlock.addView(rightCol, rightAt);
        box.addView(topBlock, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        int burnBg = md3Harmonic(14, 42, 86);
        int[] burnTones = md3WatermarkTones(burnBg);
        ImageView eyeWm = new ImageView(this);
        eyeWm.setImageDrawable(SettingsGlyph.gradient("eye_open", burnTones[0], burnTones[1]));
        eyeWm.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams eyeAt = new FrameLayout.LayoutParams(dp(150), dp(150), Gravity.START | Gravity.CENTER_VERTICAL);
        eyeAt.leftMargin = dp(8);
        eyeAt.topMargin = dp(24);
        View burnTile = md3BentoTile(Local.of("Антивыгорание"), eyeWm, eyeAt, null, burnBg,
                new float[] {cMed, cMed, cMed, cMed, cBig, cBig, cMed, cMed}, true, v -> openShelf("burn"));
        LinearLayout.LayoutParams burnAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(84));
        burnAt.topMargin = gap;
        box.addView(burnTile, burnAt);

        LinearLayout midRow = new LinearLayout(this);
        midRow.setOrientation(LinearLayout.HORIZONTAL);
        int strBg = md3Harmonic(-22, 34, 30);
        int[] strTones = md3WatermarkTones(strBg);
        ImageView flareWm = new ImageView(this);
        flareWm.setImageDrawable(SettingsGlyph.gradient("flare", strTones[0], strTones[1]));
        flareWm.setRotation(14f);
        flareWm.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams flareAt = new FrameLayout.LayoutParams(dp(96), dp(96), Gravity.END | Gravity.CENTER_VERTICAL);
        flareAt.rightMargin = -dp(10);
        View streaksTile = md3BentoTile(Text.STREAKS, flareWm, flareAt, null, strBg,
                new float[] {cMed, cMed, cMed, cMed, cMed, cMed, cBig, cBig}, false, v -> openShelf("streaks"));
        LinearLayout.LayoutParams m1 = new LinearLayout.LayoutParams(0, dp(94), 1f);
        m1.rightMargin = gap / 2;
        midRow.addView(streaksTile, m1);

        int notBg = md3Harmonic(40, 38, 48);
        int[] notTones = md3WatermarkTones(notBg);
        ImageView bellWm = new ImageView(this);
        bellWm.setImageDrawable(SettingsGlyph.gradient("notifications", notTones[0], notTones[1]));
        bellWm.setRotation(-12f);
        bellWm.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams bellAt = new FrameLayout.LayoutParams(dp(84), dp(84), Gravity.START | Gravity.TOP);
        bellAt.leftMargin = dp(2);
        bellAt.topMargin = dp(2);
        View notifTile = md3BentoTile(Text.NOTIFICATIONS, bellWm, bellAt, null, notBg,
                new float[] {cMed, cMed, cMed, cMed, cMed, cMed, cMed, cMed}, false, v -> openShelf("notifications"));
        LinearLayout.LayoutParams m2 = new LinearLayout.LayoutParams(0, dp(94), 1f);
        m2.leftMargin = gap / 2;
        midRow.addView(notifTile, m2);
        LinearLayout.LayoutParams midAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        midAt.topMargin = gap;
        box.addView(midRow, midAt);

        LinearLayout lowRow = new LinearLayout(this);
        lowRow.setOrientation(LinearLayout.HORIZONTAL);
        View regTile = regionTile();
        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, dp(98), 1f);
        l1.rightMargin = gap / 2;
        lowRow.addView(regTile, l1);

        int iconBg = md3Harmonic(20, 38, 84);
        FrameLayout.LayoutParams fanAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(64), Gravity.END | Gravity.CENTER_VERTICAL);
        fanAt.topMargin = -dp(4);
        View iconTile = md3BentoTile(Local.of("Значок"), md3IconFan(iconBg), fanAt, null, iconBg,
                new float[] {cBig, cBig, cMed, cMed, cMed, cMed, cMed, cMed}, false, v -> openShelf("style"));
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, dp(98), 1f);
        l2.leftMargin = gap / 2;
        lowRow.addView(iconTile, l2);
        LinearLayout.LayoutParams lowAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lowAt.topMargin = gap;
        box.addView(lowRow, lowAt);

        int plBg = md3Harmonic(-14, 28, 27);
        View pluginsTile = md3WideTile(6, "extension", md3PluginStack(plBg), plBg,
                new float[] {cWide, cWide, cWide, cWide, cWide, cWide, cWide, cWide});
        LinearLayout.LayoutParams pAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        pAt.topMargin = gap;
        box.addView(pluginsTile, pAt);

        int catBg = md3Harmonic(32, 38, 82);
        View catTile = md3WideTile(8, null, tilcayoPreview(), catBg,
                new float[] {cWide, cWide, cWide, cWide, cBig, cBig, cBig, cBig});
        LinearLayout.LayoutParams cAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cAt.topMargin = gap;
        box.addView(catTile, cAt);

        return box;
    }

    /** The sections as two lists under KitsuneT's tiles. Returns true: the page is complete. */
    private boolean kitsuneHome(LinearLayout box, int gap, float cMed, float cBig) {
        box.addView(kitsuneTiles(gap, cMed, cBig), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        Object[][][] lists = {
            {
                {"account_circle", groupName(2), "g2"}, {"view_compact", Text.FEED, "feed"}, {"lock", ENTRY_PROTECTION, "applock"},
                {"visibility", Local.of("Антивыгорание"), "burn"}, {"local_fire_department", Text.STREAKS, "streaks"},
                {"notifications", Text.NOTIFICATIONS, "notifications"},
            },
            {
                {"language", Local.of("Регион"), "region"}, {"image", Local.of("Значок приложения"), "style"},
                {"extension", groupName(6), "g6"}, {"star", groupName(8), "g8"},
                {"chat", groupName(7), "g7"}, {"lock", groupName(9), "g9"},
                {"tune", groupName(4), "g4"}, {"info", groupName(5), "g5"},
            },
        };
        for (Object[][] list : lists) {
            LinearLayout card = card();
            for (int i = 0; i < list.length; i++) {
                if (i > 0) card.addView(line());
                final String target = (String) list[i][2];
                card.addView(actionRow((String) list[i][0], (String) list[i][1], null, () -> {
                    if (target.startsWith("g")) openGroup(Integer.parseInt(target.substring(1)));
                    else openShelf(target);
                }));
            }
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            at.topMargin = gap * 2;
            box.addView(wrap(card), at);
        }
        return true;
    }

    /** What KitsuneT adds, as tiles of its own on the home page: radio, watching together, clips, voice, and the fox. */
    private View kitsuneTiles(int gap, float cMed, float cBig) {
        LinearLayout all = new LinearLayout(this);
        all.setOrientation(LinearLayout.VERTICAL);
        Object[][] rows = {
            {"play_circle", Local.of("Радио"), 6, (Runnable) () -> Radio.choose(this)},
            {"group", Local.of("Вместе"), 22, (Runnable) () -> Rooms.choose(this)},
            {"bookmark", Local.of("Клипы"), 36, (Runnable) () -> Clips.list(this)},
            {"mic", Local.of("Голос"), -10, (Runnable) () -> openShelf("feed")},
        };
        for (int i = 0; i < rows.length; i += 2) {
            LinearLayout line = new LinearLayout(this);
            line.setOrientation(LinearLayout.HORIZONTAL);
            for (int j = 0; j < 2; j++) {
                Object[] one = rows[i + j];
                int bg = md3Harmonic((Integer) one[2], 40, 80);
                int[] tones = md3WatermarkTones(bg);
                ImageView mark = new ImageView(this);
                mark.setImageDrawable(SettingsGlyph.gradient((String) one[0], tones[0], tones[1]));
                mark.setRotation(j == 0 ? -8f : 8f);
                mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(dp(78), dp(78), Gravity.END | Gravity.CENTER_VERTICAL);
                at.rightMargin = -dp(8);
                final Runnable go = (Runnable) one[3];
                View tile = md3BentoTile((String) one[1], mark, at, null, bg,
                        new float[] {cMed, cMed, cMed, cMed, cMed, cMed, cMed, cMed}, false, v -> go.run());
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(84), 1f);
                if (j == 0) lp.rightMargin = gap / 2; else lp.leftMargin = gap / 2;
                line.addView(tile, lp);
            }
            LinearLayout.LayoutParams lineAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            lineAt.topMargin = gap;
            all.addView(line, lineAt);
        }
        return all;
    }

    private android.graphics.drawable.Drawable plateCorners(int fill, float[] corners) {
        GradientDrawable shape = new Design.FixedGradient();
        shape.setColor(fill);
        shape.setCornerRadii(corners);
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadii(corners);
        mask.setColor(0xFFFFFFFF);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple()), shape, mask);
    }

    private View privacyPreview() {
        LinearLayout pair = new LinearLayout(this);
        pair.setOrientation(LinearLayout.HORIZONTAL);
        pair.setGravity(Gravity.CENTER_VERTICAL);
        String[] names = {Ghost.on(Ghost.KEY) ? "visibility_off" : "visibility", "lock", "link"};
        for (int i = 0; i < names.length; i++) {
            ImageView one = new ImageView(this);
            one.setImageDrawable(SettingsGlyph.make(names[i], accentInk()));
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(dp(30), dp(30));
            if (i > 0) at.leftMargin = dp(12);
            pair.addView(one, at);
        }
        pair.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return pair;
    }

    private static String flagOf(String iso) {
        if (iso == null || iso.length() != 2) return "";
        String up = iso.toUpperCase(java.util.Locale.ROOT);
        return new String(Character.toChars(0x1F1E6 + up.charAt(0) - 'A')) + new String(Character.toChars(0x1F1E6 + up.charAt(1) - 'A'));
    }

    private View regionTile() {
        final int bg = md3Harmonic(-42, 36, 46);
        final int ink = md3TileInk(bg);
        float cBig = dp(30), cMed = dp(16);
        float[] corners = {cMed, cMed, cBig, cBig, cMed, cMed, cMed, cMed};
        ClipFrame tile = new ClipFrame(this, corners);
        tile.setBackground(plateCorners(bg, corners));
        tile.setContentDescription(Text.REGION);
        Motion.touch(tile);
        tile.setOnClickListener(v -> showCountries());

        int[] tones = md3WatermarkTones(bg);
        ImageView globe = new ImageView(this);
        globe.setImageDrawable(SettingsGlyph.gradient("public", tones[0], tones[1]));
        globe.setRotation(-10f);
        globe.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams globeAt = new FrameLayout.LayoutParams(dp(86), dp(86), Gravity.END | Gravity.BOTTOM);
        globeAt.rightMargin = -dp(10);
        globeAt.bottomMargin = -dp(18);
        tile.addView(globe, globeAt);

        final M3Switch toggle = new M3Switch(this);
        toggle.colours(Accent.colour(), ink, bg);
        toggle.inverted(md3Harmonic(0, 40, 86), md3DarkPill(bg));
        toggle.setChecked(Kitsune.isEnabled());
        toggle.setOnChanged(checked -> {
            Kitsune.setEnabled(checked);
            markChanged();
            rebuildAfterSwitchAnimation();
        });
        FrameLayout.LayoutParams swAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.END | Gravity.TOP);
        swAt.topMargin = dp(10);
        swAt.rightMargin = dp(10);
        tile.addView(toggle, swAt);

        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setGravity(Gravity.START | Gravity.BOTTOM);
        String flag = "";
        try { String[] now = Kitsune.current(); flag = flagOf(now[Kitsune.ISO]); } catch (Throwable ignored) { }
        if (flag.length() > 0) {
            TextView emoji = new TextView(this);
            emoji.setText(flag);
            emoji.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
            emoji.setIncludeFontPadding(false);
            emoji.setAlpha(Kitsune.isEnabled() ? 1f : 0.45f);
            LinearLayout.LayoutParams flAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            flAt.bottomMargin = dp(4);
            bottom.addView(emoji, flAt);
        }
        TextView label = new TextView(this);
        label.setText(Text.REGION);
        label.setTextColor(ink);
        label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f);
        label.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        label.setIncludeFontPadding(false);
        label.setSingleLine(true);
        bottom.addView(label);
        FrameLayout.LayoutParams botAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.START | Gravity.BOTTOM);
        botAt.leftMargin = dp(14);
        botAt.rightMargin = dp(12);
        botAt.bottomMargin = dp(12);
        tile.addView(bottom, botAt);
        return tile;
    }

    void openFromCat(String id) {
        Shelf one = shelf(id);
        if (one == null) return;
        settingsGroup = one.group;
        settingsPage = id;
        if (page != null) page.scrollTo(0, 0);
        navigate();
    }

    private void aboutPanel() {
        Panel.with(this, skin, "KitsuneT " + Version.MOD)
                .text((Version.NAME.length() > 0 ? Version.NAME + "\n" : "") + "TikTok " + Version.TIKTOK + "\n\n" + Text.MADE_BY)
                .primary(Local.of("Проверить обновления"), () -> Updater.check(this, true))
                .quiet(Text.BACKUP_EXPORT, this::createBackup)
                .quiet(Text.BACKUP_IMPORT, this::pickBackup)
                .quiet(Text.CLOSE, null).show();
    }

    private View floatingSearch;

    private View glassBar() {
        android.widget.FrameLayout bar = new android.widget.FrameLayout(this);
        bar.setBackgroundColor((skin.page & 0xFFFFFF) | 0xF0000000);
        bar.setPadding(0, statusBar(), 0, 0);
        TextView name = new TextView(this);
        name.setText(Version.LITE ? "KitsuneT Lite" : "KitsuneT");
        name.setTextColor(skin.text);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setGravity(Gravity.CENTER);
        bar.addView(name, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)));
        View rule = new View(this);
        rule.setBackgroundColor((skin.text & 0xFFFFFF) | 0x1F000000);
        bar.addView(rule, new android.widget.FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2), Gravity.BOTTOM));
        bar.setOnClickListener(v -> {
            android.animation.ObjectAnimator up = android.animation.ObjectAnimator.ofInt(page, "scrollY", page.getScrollY(), 0);
            up.setDuration(Math.min(600L, 240L + page.getScrollY() / 6L));
            up.setInterpolator(Motion.EMPHASIZED);
            up.start();
        });
        bar.setAlpha(0f);
        return bar;
    }

    private View circle(View inside, String said, View.OnClickListener tap) {
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        GradientDrawable round = new Design.FixedGradient();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(skin.card);
        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.OVAL);
        mask.setColor(0xFFFFFFFF);
        box.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple()), round, mask));
        box.addView(inside, new android.widget.FrameLayout.LayoutParams("coins".equals(inside.getTag()) ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(42), dp(42), Gravity.CENTER));
        if (said != null) box.setContentDescription(said);
        if (tap != null) box.setOnClickListener(tap);
        Motion.touch(box);
        return box;
    }

    private void glassHome() {
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);
        top.setPadding(dp(16), dp(8), dp(16), 0);
        final boolean ios = Design.glass();
        ImageView arrow = glyphView(SettingsGlyph.make("arrow_forward", skin.text));
        arrow.setScaleX(-1f);
        top.addView(button(ios, arrow, "TikTok", v -> goBack()), new LinearLayout.LayoutParams(dp(42), dp(42)));
        top.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
        if (Goodies.on()) top.addView(button(ios, CoinsScreen.button(this, skin.text, dp(42)), null, null), new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(42)));
        if (!Version.LITE) top.addView(button(ios, Mailbox.button(this, skin.text, dp(42)), null, null), new LinearLayout.LayoutParams(dp(42), dp(42)));
        column.addView(top);
        TextView big = new TextView(this);
        big.setText(Version.LITE ? "KitsuneT Lite" : "KitsuneT");
        big.setTextColor(skin.text);
        big.setTextSize(TypedValue.COMPLEX_UNIT_SP, ios ? 34 : 28);
        big.setTypeface(ios ? Typeface.create("sans-serif", Typeface.BOLD) : Typeface.create("sans-serif-medium", Typeface.NORMAL));
        big.setPadding(dp(20), dp(14), dp(20), dp(ios ? 10 : 14));
        big.setOnClickListener(v -> { Cats.tapped(big); developerTap(); });
        column.addView(big);
        heroView = big;
        if (!ios) {
            View find = searchField();
            if (find.getLayoutParams() == null) find.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            find.setPadding(edge(), 0, edge(), dp(10));
            column.addView(find);
        }

        LinearLayout me = card();
        LinearLayout head = row();
        head.setPadding(dp(14), dp(12), dp(16), dp(12));
        View face = avatar(58, Expressive.mix(skin.card, Accent.colour(), 0.4f));
        ((LinearLayout.LayoutParams) face.getLayoutParams()).rightMargin = dp(14);
        head.addView(face);
        LinearLayout words = new LinearLayout(this);
        words.setOrientation(LinearLayout.VERTICAL);
        TextView name = new TextView(this);
        name.setTextColor(skin.text);
        name.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        name.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        paintName(name, ownName());
        words.addView(name);
        TextView under = detail(Local.of("Значки, градиент ника и аккаунт"));
        under.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        words.addView(under);
        head.addView(words, grow());
        head.addView(away());
        head.setOnClickListener(v -> openGroup(2));
        me.addView(head);
        column.addView(wrap(me));
        column.addView(gapView());

        LinearLayout version = card();
        LinearLayout line = row();
        line.addView(label("KitsuneT " + Version.MOD), grow());
        if (Version.NAME.length() > 0) {
            TextView value = detail(Version.NAME);
            value.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            value.setPadding(0, 0, dp(6), 0);
            line.addView(value);
        }
        line.addView(away());
        line.setOnClickListener(v -> aboutPanel());
        version.addView(line);
        column.addView(wrap(version));
        View letter = Party.letter(this, null);
        if (letter != null) column.addView(letter);
        if (Badges.freeStillOpen() && !Mine.hasFree()) column.addView(freeBanner());
        
        column.addView(gapView());

        if (!ios) column.addView(header(Local.of("Быстрые параметры")));
        LinearLayout quick = card();
        quick.addView(liveToggleRow("visibility_off", Local.of("Призрак"), Ghost.on(Ghost.KEY), on -> Ghost.set(Ghost.KEY, on)));
        quick.addView(line());
        quick.addView(liveToggleRow("speed", Local.of("Быстрый режим"), DevicePerformance.light(), DevicePerformance::setLight));
        quick.addView(line());
        quick.addView(liveToggleRow("fast_forward", Local.of("Спонсор-блок"), SponsorBlock.enabled(), on -> SponsorBlock.set(SponsorBlock.KEY_ON, on)));
        if (MotionCues.available(this)) {
            quick.addView(line());
            quick.addView(liveToggleRow("animation", Local.of("Укачивание"), MotionCues.enabled(), on -> MotionCues.setEnabled(this, on)));
        }
        column.addView(wrap(quick));
        column.addView(gapView());

        if (!ios) column.addView(header(Local.of("Внешний вид")));
        LinearLayout look = card();
        look.addView(actionRow("view_compact", Text.DESIGN + ": " + Design.name(), null, this::chooseDesign));
        look.addView(line());
        look.addView(actionRow("palette", groupName(1), null, () -> openGroup(1)));
        look.addView(line());
        look.addView(actionRow("image", Local.of("Значок приложения"), null, () -> openShelf("style")));
        column.addView(wrap(look));
        column.addView(gapView());

        if (!ios) column.addView(header(Local.of("Функции")));
        LinearLayout work = card();
        work.addView(actionRow("view_compact", Text.FEED, null, () -> openShelf("feed")));
        work.addView(line());
        work.addView(actionRow("public", Text.REGION, null, this::showCountries));
        work.addView(line());
        work.addView(actionRow("lock", ENTRY_PROTECTION, null, () -> openShelf("applock")));
        work.addView(line());
        work.addView(actionRow("eye_open", Local.of("Антивыгорание"), null, () -> openShelf("burn")));
        column.addView(wrap(work));
        column.addView(gapView());

        if (!ios) column.addView(header(Local.of("Общение")));
        LinearLayout talk = card();
        talk.addView(actionRow("flare", Text.STREAKS, null, () -> openShelf("streaks")));
        talk.addView(line());
        talk.addView(actionRow("notifications", Text.NOTIFICATIONS, null, () -> openShelf("notifications")));
        talk.addView(line());
        talk.addView(actionRow("extension", groupName(6), null, () -> openGroup(6)));
        column.addView(wrap(talk));
        column.addView(gapView());

        if (!ios) column.addView(header(Local.of("Ещё")));
        LinearLayout more = card();
        more.addView(actionRow("animation", groupName(8), null, () -> openGroup(8)));
        more.addView(line());
        more.addView(actionRow("favorite_border", Text.THANKS, null, this::showThanks));
        column.addView(wrap(more));
        column.addView(new View(this), new LinearLayout.LayoutParams(1, dp(ios ? 90 : 24)));
        if (!ios) return;

        dock = glassBar();
        root.addView(dock, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        column.post(() -> updateDock(false));
        glassSearch();
    }

    private android.graphics.drawable.Drawable mica() {
        int accent = Accent.colour();
        android.util.DisplayMetrics screen = getResources().getDisplayMetrics();
        float big = Math.max(screen.widthPixels, screen.heightPixels);
        boolean dark = NavBar.bright(skin.page) < 0.5f;
        GradientDrawable warm = new Design.FixedGradient();
        warm.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        warm.setColors(new int[] {(accent & 0xFFFFFF) | (dark ? 0x30000000 : 0x26000000), accent & 0xFFFFFF});
        warm.setGradientCenter(0.95f, 0.05f);
        warm.setGradientRadius(big * 0.75f);
        GradientDrawable cool = new Design.FixedGradient();
        cool.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        int other = Expressive.mix(accent, 0xFF3D5AFE, 0.55f);
        cool.setColors(new int[] {(other & 0xFFFFFF) | (dark ? 0x22000000 : 0x1A000000), other & 0xFFFFFF});
        cool.setGradientCenter(0.0f, 0.85f);
        cool.setGradientRadius(big * 0.7f);
        return new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {
                new android.graphics.drawable.ColorDrawable(skin.page), warm, cool});
    }

    private View header(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(skin.text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setPadding(edge() + dp(4), dp(10), dp(16), dp(8));
        return view;
    }

    private View button(boolean round, View inside, String said, View.OnClickListener tap) {
        if (round) return circle(inside, said, tap);
        android.widget.FrameLayout box = new android.widget.FrameLayout(this);
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadius(dp(5));
        mask.setColor(0xFFFFFFFF);
        box.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple()), null, mask));
        box.addView(inside, new android.widget.FrameLayout.LayoutParams("coins".equals(inside.getTag()) ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(42), dp(42), Gravity.CENTER));
        if (said != null) box.setContentDescription(said);
        if (tap != null) box.setOnClickListener(tap);
        Motion.touch(box);
        return box;
    }

    private View gapView() {
        View gap = new View(this);
        gap.setLayoutParams(new LinearLayout.LayoutParams(1, dp(Design.glass() ? 14 : 2)));
        return gap;
    }

    private View wideGroupTile(int group, View preview) {
        LinearLayout tile = tileBox(group);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setMinimumHeight(dp(76));
        tile.addView(tileTitle(groupName(group)), grow());
        LinearLayout.LayoutParams art = (LinearLayout.LayoutParams) preview.getLayoutParams();
        art.bottomMargin = 0;
        art.setMarginStart(dp(12));
        tile.addView(preview, art);
        LinearLayout.LayoutParams row = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        row.topMargin = dp(8);
        tile.setLayoutParams(row);
        return tile;
    }

    private View tilePair(View left, View right) {
        return tilePair(left, right, ViewGroup.LayoutParams.MATCH_PARENT);
    }

    private View tilePair(View left, View right, int tileHeight) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams a = new LinearLayout.LayoutParams(0, tileHeight, 1f);
        a.rightMargin = dp(4);
        LinearLayout.LayoutParams b = new LinearLayout.LayoutParams(0, tileHeight, 1f);
        b.leftMargin = dp(4);
        row.addView(left, a);
        row.addView(right, b);
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        place.topMargin = dp(8);
        row.setLayoutParams(place);
        return row;
    }

    private LinearLayout tileBox(final int group) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(16), dp(16), dp(16), dp(16));
        tile.setBackground(plate(surface(), tileRadius()));
        tile.setContentDescription(groupName(group));
        Motion.touch(tile);
        tile.setOnClickListener(v -> openGroup(group));
        return tile;
    }

    private TextView tileTitle(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(skin.text);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, Design.fluent() ? 16 : 17);
        view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        view.setIncludeFontPadding(false);
        view.setMaxLines(2);
        return view;
    }

    private View shelfTile(final String id, String title, View preview) {
        LinearLayout tile = tileBox(7);
        tile.setContentDescription(title);
        tile.setOnClickListener(v -> openShelf(id));
        tile.setMinimumHeight(dp(88));
        LinearLayout.LayoutParams at = preview.getLayoutParams() instanceof LinearLayout.LayoutParams
                ? (LinearLayout.LayoutParams) preview.getLayoutParams()
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.gravity = Gravity.END;
        tile.addView(preview, at);
        tile.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));
        tile.addView(tileTitle(title));
        return tile;
    }

    private View appIconPreview() {
        ImageView view = new ImageView(this);
        Bitmap icon = null;
        try { icon = Launcher.preview(Launcher.chosen()); } catch (Throwable ignored) { }
        if (icon != null) view.setImageBitmap(icon); else view.setImageDrawable(launcherIcon());
        view.setScaleType(ImageView.ScaleType.CENTER_CROP);
        view.setOutlineProvider(new android.view.ViewOutlineProvider() {
            @Override public void getOutline(View v, android.graphics.Outline outline) { outline.setRoundRect(0, 0, v.getWidth(), v.getHeight(), v.getWidth() * 0.28f); }
        });
        view.setClipToOutline(true);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(30), dp(30));
        size.bottomMargin = dp(6);
        view.setLayoutParams(size);
        return view;
    }

    private View tilcayoPreview() {
        ImageView picture = new ImageView(this);
        Bitmap cat = null;
        try { cat = TilcayoRun.sprite(this); } catch (Throwable ignored) { }
        if (cat != null) picture.setImageBitmap(cat);
        else picture.setImageDrawable(SettingsGlyph.make("flare", accentInk()));
        picture.setScaleType(ImageView.ScaleType.FIT_END);
        picture.setScaleX(-1f);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(78), dp(56));
        size.bottomMargin = dp(8);
        picture.setLayoutParams(size);
        return picture;
    }

    private View groupTile(int group, View preview) {
        LinearLayout tile = tileBox(group);
        tile.setMinimumHeight(dp(88));
        LinearLayout.LayoutParams at = preview.getLayoutParams() instanceof LinearLayout.LayoutParams
                ? (LinearLayout.LayoutParams) preview.getLayoutParams()
                : new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.gravity = Gravity.END;
        tile.addView(preview, at);
        tile.addView(new View(this), new LinearLayout.LayoutParams(1, 0, 1f));
        tile.addView(tileTitle(groupName(group)));
        return tile;
    }

    private View bigGlyph(String name) {
        ImageView view = new ImageView(this);
        view.setImageDrawable(SettingsGlyph.make(name, accentInk()));
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(28), dp(28));
        size.bottomMargin = dp(6);
        view.setLayoutParams(size);
        return view;
    }

    private View profilePreview() {
        String id = "supporter";
        try {
            for (Mine.Held one : Mine.held()) if (one.shown && !one.id.startsWith("gift_")) { id = one.id; break; }
        } catch (Throwable ignored) { }
        android.graphics.drawable.Drawable picture = null;
        try { picture = Badge.pictureFor(this, id, dp(40)); } catch (Throwable ignored) { }
        if (picture == null) return bigGlyph("verified");
        ImageView view = new ImageView(this);
        view.setImageDrawable(picture);
        view.setScaleType(ImageView.ScaleType.FIT_END);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(56), dp(40));
        size.bottomMargin = dp(12);
        view.setLayoutParams(size);
        return view;
    }

    private View feedPreview() {
        final int accent = Accent.colour();
        View phone = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.drawable.Drawable[] rail = {
                    SettingsGlyph.make("favorite_border", 0xFFFFFFFF), SettingsGlyph.make("chat_bubble", 0xFFFFFFFF), SettingsGlyph.make("share", 0xFFFFFFFF)};
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                float w = getWidth(), h = getHeight(), r = dp(Design.fluent() ? 6 : 12);
                paint.setShader(new android.graphics.LinearGradient(0, 0, w, h,
                        new int[] {Expressive.mix(accent, 0xFF1A237E, 0.55f), Expressive.mix(accent, 0xFF880E4F, 0.5f), Expressive.mix(accent, 0xFFE65100, 0.45f)},
                        null, android.graphics.Shader.TileMode.CLAMP));
                canvas.drawRoundRect(0, 0, w, h, r, r, paint);
                paint.setShader(null);
                int s = dp(12);
                float x = w - s - dp(5), y = h - dp(8) - 3 * s - 2 * dp(6);
                for (android.graphics.drawable.Drawable one : rail) {
                    if (one == null) continue;
                    one.setBounds((int) x, (int) y, (int) x + s, (int) y + s);
                    one.draw(canvas);
                    y += s + dp(6);
                }
                paint.setColor(0xB3FFFFFF);
                canvas.drawRoundRect(dp(6), h - dp(14), dp(6) + w * 0.42f, h - dp(10), dp(2), dp(2), paint);
                paint.setColor(0x73FFFFFF);
                canvas.drawRoundRect(dp(6), h - dp(21), dp(6) + w * 0.28f, h - dp(17), dp(2), dp(2), paint);
            }
        };
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(38), dp(58));
        size.bottomMargin = dp(8);
        phone.setLayoutParams(size);
        return phone;
    }

    private int pluginCount() {
        int n = 0;
        try { n += Plugins.list().size(); } catch (Throwable ignored) { }
        try { n += ScriptPlugins.list(this).size(); } catch (Throwable ignored) { }
        return n;
    }

    private View pluginStack() {
        LinearLayout stack = new LinearLayout(this);
        stack.setOrientation(LinearLayout.HORIZONTAL);
        int shown = Math.max(1, Math.min(3, pluginCount()));
        for (int i = 0; i < shown + 1; i++) {
            ImageView one = new ImageView(this);
            one.setImageDrawable(SettingsGlyph.make(i == shown ? "add" : "extension", accentInk()));
            int pad = dp(6);
            one.setPadding(pad, pad, pad, pad);
            GradientDrawable box = new GradientDrawable();
            box.setCornerRadius(dp(Design.fluent() ? 5 : 10));
            box.setColor(accentTonal());
            box.setStroke(dp(2), surface());
            one.setBackground(box);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(dp(32), dp(32));
            if (i > 0) at.leftMargin = -dp(8);
            stack.addView(one, at);
        }
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        place.bottomMargin = dp(12);
        stack.setLayoutParams(place);
        return stack;
    }

    private View appearanceTile() {
        final int accent = Accent.colour();
        final int pastel = md3Harmonic(0, 40, 82);
        final int darkInk = md3TileInk(pastel);
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setPadding(dp(16), dp(16), dp(16), dp(16));
        float cardR = dp(28);
        tile.setBackground(plateCorners(surface(), new float[] {cardR, cardR, cardR, cardR, cardR, cardR, cardR, cardR}));
        tile.setContentDescription(groupName(1));
        tile.setOnClickListener(v -> openGroup(1));

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);

        View badge = appearanceCookie(skin.dark() ? pastel : md3Harmonic(0, 46, 38));
        badge.setOnClickListener(v -> openGroup(1));
        header.addView(badge, new LinearLayout.LayoutParams(dp(66), dp(66)));

        LinearLayout mid = new LinearLayout(this);
        mid.setOrientation(LinearLayout.VERTICAL);
        mid.setPadding(dp(12), 0, dp(8), 0);
        TextView heading = new TextView(this);
        heading.setText(groupName(1));
        heading.setTextColor(skin.text);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19);
        heading.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heading.setIncludeFontPadding(false);
        mid.addView(heading);
        LinearLayout.LayoutParams dotsAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dotsAt.topMargin = dp(8);
        mid.addView(appearancePaletteStrip(accent), dotsAt);
        header.addView(mid, grow());

        int btnBg = Expressive.mix(surface(), skin.text, 0.09f);
        LinearLayout sideBtns = new LinearLayout(this);
        sideBtns.setOrientation(LinearLayout.VERTICAL);
        ImageView themeBtn = glyphView(SettingsGlyph.make("flare", skin.text));
        themeBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
        themeBtn.setContentDescription(Text.THEME);
        themeBtn.setBackground(plateSolid(btnBg, dp(12)));
        themeBtn.setOnClickListener(v -> openShelf("theme"));
        Motion.touch(themeBtn);
        sideBtns.addView(themeBtn, new LinearLayout.LayoutParams(dp(34), dp(34)));

        ImageView settings = glyphView(SettingsGlyph.make("settings", skin.text));
        settings.setPadding(dp(8), dp(8), dp(8), dp(8));
        settings.setContentDescription(groupName(1) + ". " + Local.of("Настроить"));
        settings.setBackground(plateSolid(btnBg, dp(12)));
        settings.setOnClickListener(v -> openGroup(1));
        Motion.touch(settings);
        LinearLayout.LayoutParams stAt = new LinearLayout.LayoutParams(dp(34), dp(34));
        stAt.topMargin = dp(6);
        sideBtns.addView(settings, stAt);
        header.addView(sideBtns, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        tile.addView(header, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        LinearLayout seg = new LinearLayout(this);
        seg.setOrientation(LinearLayout.HORIZONTAL);
        java.util.List<UiStyle> every = new java.util.ArrayList<>(java.util.Arrays.asList(UiStyle.MATERIAL, UiStyle.LIQUID, UiStyle.ACRYLIC,
                UiStyle.NEUMORPHIC, UiStyle.CONSOLE, UiStyle.DOTS));
        every.addAll(UiStyle.installed(this));
        String[] keys = new String[every.size()];
        String[] names = new String[every.size()];
        for (int k = 0; k < keys.length; k++) {
            keys[k] = every.get(k).key;
            String shortName = every.get(k).name;
            names[k] = "Material 3".equals(shortName) ? "MD3" : "Liquid Glass".equals(shortName) ? "Glass" : shortName;
        }
        for (int i = 0; i < keys.length; i++) {
            final String key = keys[i];
            boolean on = key.equals(Design.key());
            LinearLayout part = new LinearLayout(this);
            part.setOrientation(LinearLayout.HORIZONTAL);
            part.setGravity(Gravity.CENTER);
            part.setPadding(dp(8), dp(4), dp(8), dp(4));
            part.setMinimumHeight(dp(46));
            part.setSelected(on);
            int partInk = on ? darkInk : skin.text;
            if (on) {
                ImageView tick = new ImageView(this);
                tick.setImageDrawable(SettingsGlyph.make("check", partInk));
                LinearLayout.LayoutParams tickAt = new LinearLayout.LayoutParams(dp(16), dp(16));
                tickAt.rightMargin = dp(5);
                part.addView(tick, tickAt);
            }
            TextView label = new TextView(this);
            label.setText(names[i]);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
            label.setTypeface(Typeface.create("sans-serif", on ? Typeface.BOLD : Typeface.NORMAL));
            label.setTextColor(partInk);
            label.setIncludeFontPadding(false);
            part.addView(label);
            GradientDrawable shape = new Design.FixedGradient();
            float r = dp(on ? 23 : 14);
            shape.setCornerRadius(r);
            shape.setColor(on ? pastel : Expressive.mix(surface(), skin.text, 0.08f));
            GradientDrawable mask = new GradientDrawable();
            mask.setCornerRadius(r);
            mask.setColor(0xFFFFFFFF);
            part.setBackground(new android.graphics.drawable.RippleDrawable(
                    android.content.res.ColorStateList.valueOf((partInk & 0xFFFFFF) | 0x2E000000), shape, mask));
            part.setContentDescription(Text.DESIGN + ": " + names[i]);
            part.setOnClickListener(v -> { if (!key.equals(Design.key())) applyDesign(key); });
            Motion.touch(part);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(dp(keys.length > 3 ? 112 : 0), dp(46), keys.length > 3 ? 0f : 1f);
            if (keys.length <= 3) at = new LinearLayout.LayoutParams(0, dp(46), 1f);
            if (i > 0) at.setMarginStart(dp(6));
            seg.addView(part, at);
        }
        LinearLayout.LayoutParams segAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        segAt.topMargin = dp(14);
        if (keys.length > 3) {
            android.widget.HorizontalScrollView scroller = new android.widget.HorizontalScrollView(this);
            scroller.setHorizontalScrollBarEnabled(false);
            scroller.setOverScrollMode(View.OVER_SCROLL_NEVER);
            scroller.addView(seg);
            tile.addView(scroller, segAt);
        } else {
            tile.addView(seg, segAt);
        }
        return tile;
    }

    private View appearanceCookie(final int strokeColor) {
        final float d = getResources().getDisplayMetrics().density;
        FrameLayout box = new FrameLayout(this);
        View wave = new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final android.graphics.Path path = new android.graphics.Path();
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                float w = getWidth(), h = getHeight();
                if (w <= 0 || h <= 0) return;
                float sw = d * 2.4f;
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setStrokeWidth(sw);
                paint.setColor(strokeColor);
                Expressive.shape(path, Expressive.BURST12, w / 2f, h / 2f, Math.min(w, h) * 0.5f - sw, 1.45f, 0f);
                canvas.drawPath(path, paint);
            }
        };
        box.addView(wave, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        TextView aa = new TextView(this);
        aa.setText("Aa");
        aa.setTextColor(strokeColor);
        aa.setTextSize(TypedValue.COMPLEX_UNIT_SP, 23);
        Typeface face = null;
        try { face = Fonts.chosenFace(); } catch (Throwable ignored) { }
        aa.setTypeface(face != null ? Typeface.create(face, Typeface.BOLD) : Typeface.create("sans-serif", Typeface.BOLD));
        aa.setIncludeFontPadding(false);
        aa.setGravity(Gravity.CENTER);
        box.addView(aa, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        Motion.touch(box);
        return box;
    }

    private View appearancePaletteStrip(final int current) {
        android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this) {
            @Override
            protected void onScrollChanged(int l, int t, int oldl, int oldt) {
                super.onScrollChanged(l, t, oldl, oldt);
                seedScroll = l;
            }
        };
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        LinearLayout dots = new LinearLayout(this);
        dots.setOrientation(LinearLayout.HORIZONTAL);
        dots.setGravity(Gravity.CENTER_VERTICAL);

        final boolean dark = Themes.isDark();
        final boolean materialThemeOn = Themes.isEnabled() && Themes.isMaterial();
        final int chosen = MaterialSeeds.seed();
        for (final int seed : MaterialSeeds.SEEDS) {
            final int[] colours = MaterialSeeds.swatch(seed, dark);
            final boolean selected = materialThemeOn && chosen == seed;
            View circle = new View(this) {
                final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
                final android.graphics.RectF box = new android.graphics.RectF();
                @Override
                protected void onDraw(android.graphics.Canvas canvas) {
                    float cx = getWidth() / 2f, cy = getHeight() / 2f;
                    float outer = Math.min(cx, cy);
                    float r = selected ? outer - dp(4) : outer - dp(1);
                    box.set(cx - r, cy - r, cx + r, cy + r);
                    paint.setStyle(android.graphics.Paint.Style.FILL);
                    paint.setColor(colours[0]);
                    canvas.drawArc(box, 180, 180, true, paint);
                    paint.setColor(colours[1]);
                    canvas.drawArc(box, 90, 90, true, paint);
                    paint.setColor(colours[2]);
                    canvas.drawArc(box, 0, 90, true, paint);
                    if (selected) {
                        paint.setStyle(android.graphics.Paint.Style.STROKE);
                        paint.setStrokeWidth(dp(2));
                        paint.setColor(skin.text);
                        canvas.drawCircle(cx, cy, outer - dp(1), paint);
                    }
                    if (seed == 0) {
                        paint.setStyle(android.graphics.Paint.Style.FILL);
                        paint.setColor(surface());
                        canvas.drawCircle(cx, cy, dp(3), paint);
                    }
                }
            };
            circle.setContentDescription(seed == 0 ? Text.ACCENT_WALLPAPER : String.format("#%06X", seed & 0xFFFFFF));
            circle.setOnClickListener(v -> {
                if (!Themes.isEnabled()) Themes.setEnabled(true);
                if (!Themes.isMaterial()) Themes.setMaterial(true);
                MaterialSeeds.choose(seed);
                markChanged();
                rebuild();
            });
            Motion.touch(circle);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(dp(34), dp(34));
            if (dots.getChildCount() > 0) at.setMarginStart(dp(6));
            dots.addView(circle, at);
        }

        scroll.addView(dots);
        scroll.post(() -> scroll.scrollTo(seedScroll, 0));
        return scroll;
    }

    private View shelfGrid(java.util.List<Shelf> pages) {
        if (Design.glass()) {
            LinearLayout list = card();
            for (int n = 0; n < pages.size(); n++) {
                final Shelf one = pages.get(n);
                if (n > 0) list.addView(line());
                list.addView(actionRow(one.icon, one.title, null, () -> {
                    if ("thanks".equals(one.id)) { showThanks(); return; }
                    if (navigating) return;
                    navigating = true;
                    Motion.navigate(column, 1f, () -> { settingsPage = one.id; page.scrollTo(0, 0); navigate(); navigating = false; });
                }));
            }
            return wrap(list);
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(edge(), 0, edge(), dp(6));
        box.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        boolean joined = !Design.frosted();
        int rows = (pages.size() + 1) / 2;
        float big = joined ? dp(22) : tileRadius(), small = joined ? dp(5) : tileRadius();
        int gap = joined ? dp(2) : dp(8);
        for (int r = 0; r < rows; r++) {
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            for (int c = 0; c < 2; c++) {
                int index = r * 2 + c;
                if (index >= pages.size()) break;
                boolean single = index == pages.size() - 1 && c == 0;
                boolean top = r == 0, bottom = r == rows - 1;
                boolean left = c == 0, right = c == 1 || single;
                float tl = top && left ? big : small, tr = top && right ? big : small;
                float bl = bottom && left ? big : small, br = bottom && right ? big : small;
                View pill = shelfPill(pages.get(index), new float[] {tl, tl, tr, tr, br, br, bl, bl});
                LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
                if (c == 1) at.leftMargin = gap;
                row.addView(pill, at);
            }
            LinearLayout.LayoutParams rowAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            if (r > 0) rowAt.topMargin = gap;
            box.addView(row, rowAt);
        }
        return box;
    }

    private View shelfPill(final Shelf one, float[] corners) {
        LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.HORIZONTAL);
        tile.setGravity(Gravity.CENTER_VERTICAL);
        tile.setPaddingRelative(dp(16), dp(10), dp(12), dp(10));
        GradientDrawable shape = new Design.FixedGradient();
        shape.setColor(surface());
        shape.setCornerRadii(corners);
        if (Design.fluent()) shape.setStroke(Math.max(1, dp(1)), Expressive.mix(surface(), skin.text, 0.12f));
        GradientDrawable mask = new GradientDrawable();
        mask.setCornerRadii(corners);
        mask.setColor(0xFFFFFFFF);
        tile.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(ripple()), shape, mask));
        tile.setMinimumHeight(dp(64));
        tile.setContentDescription(one.title);
        Motion.touch(tile);
        tile.setOnClickListener(v -> {
            if ("thanks".equals(one.id)) { showThanks(); return; }
            if (navigating) return;
            navigating = true;
            Motion.navigate(column, 1f, () -> { settingsPage = one.id; page.scrollTo(0, 0); navigate(); navigating = false; });
        });
        if (Design.glass()) tile.addView(iosIcon(one.icon));
        else {
            ImageView glyph = new ImageView(this);
            glyph.setImageDrawable(SettingsGlyph.make(one.icon, accentInk()));
            glyph.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
            glyph.setPadding(dp(8), dp(8), dp(8), dp(8));
            LinearLayout.LayoutParams glyphAt = new LinearLayout.LayoutParams(dp(40), dp(40));
            glyphAt.leftMargin = dp(4);
            glyphAt.rightMargin = dp(10);
            tile.addView(glyph, glyphAt);
        }
        TextView title = tileTitle(one.title);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        title.setEllipsize(android.text.TextUtils.TruncateAt.END);
        tile.addView(title, grow());
        return tile;
    }

    private View groupNavigation() {
        LinearLayout list = card();
        String[] icons = {"palette", "group", "play_circle", "tune", "info", "extension", "chat", "flare", "lock"};
        String[] notes = {Local.of("Акцент, тема и шрифты"),
                Local.of("Значки, градиент и аккаунт"),
                Local.of("Просмотр, кнопки, защита экрана и регион"),
                Local.of("Скачивание, копии и диагностика"),
                Local.of("Версия, обновления и участники"), Local.of("Магазин и установленные"),
                Local.of("Серии и уведомления"), Text.FUN_NOTE,
                Local.of("Призрак, замок и чистые ссылки")};
        // Shelf order on screen: what people touch daily first, the project itself last.
        // Lite has the shelves that have something on them for it
        int[] shelf = Version.LITE ? new int[] {1, 3, 2, 4, 8, 5} : new int[] {1, 2, 3, 9, 7, 4, 6, 8, 5};
        for (int n = 0; n < shelf.length; n++) {
            final int i = shelf[n];
            final int chosen = i;
            if (n > 0) list.addView(line());
            LinearLayout entry = row();
            entry.setPadding(dp(16),dp(14),dp(20),dp(14));
            entry.addView(icon(icons[i-1],false,Design.fluent()?32:Design.frosted()?52:40));
            LinearLayout words = new LinearLayout(this); words.setOrientation(LinearLayout.VERTICAL);
            TextView head = label(groupName(i)); head.setTextSize(Design.fluent()?16:Design.frosted()?19:17);
            head.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
            words.addView(head);words.addView(detail(notes[i-1]));entry.setContentDescription(groupName(i)+". "+notes[i-1]);
            entry.addView(words,grow()); entry.addView(away());
            entry.setMinimumHeight(dp(Design.frosted()?80:72));Motion.touch(entry);
            entry.setOnClickListener(v -> {
                if(navigating)return;navigating=true;
                Motion.navigate(column,1f,()->{settingsGroup=chosen;settingsPage=null;navigate();navigating=false;});
            });
            list.addView(entry);
        }
        return wrap(list);
    }

    /**
     * Which shelf a section lives on.
     * 1 look, 2 profile, 3 feed and video, 4 tools, 5 about, 6 plugins, 7 friends and chats,
     * 8 the things that are for nothing.
     */
    private int groupOf(String section) {
        Shelf one = shelfOfSection(section);
        return one == null ? 4 : one.group;
    }

    /** The pages of a shelf, each with what it is for. */
    private View shelfList(java.util.List<Shelf> pages) {
        LinearLayout list = card();
        // 2.4: a shelf of many pages shows its first four, the ones most looked for, and the rest behind "more"
        final boolean fold = false;
        final java.util.List<View> later = new java.util.ArrayList<>();
        for (int n = 0; n < pages.size(); n++) {
            final Shelf one = pages.get(n);
            if (n > 0) list.addView(line());
            LinearLayout entry = row();
            entry.setPadding(dp(16), dp(12), dp(20), dp(12));
            entry.addView(icon(one.icon, false, Design.fluent() ? 32 : 44));
            LinearLayout words = new LinearLayout(this); words.setOrientation(LinearLayout.VERTICAL);
            TextView head = label(one.title); head.setTextSize(Design.fluent() ? 15 : Design.frosted() ? 17 : 16);
            head.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            words.addView(head);
            if (one.note.length() > 0) words.addView(detail(one.note));
            entry.setContentDescription(one.title + ". " + one.note);
            entry.addView(words, grow()); entry.addView(away());
            entry.setMinimumHeight(dp(72)); Motion.touch(entry);
            entry.setOnClickListener(v -> {
                // the thanks are a whole screen of space, not a page of rows
                if ("thanks".equals(one.id)) { showThanks(); return; }
                if (navigating) return; navigating = true;
                Motion.navigate(column, 1f, () -> { settingsPage = one.id; navigate(); navigating = false; });
            });
            list.addView(entry);
            if (fold && n >= 4) {
                later.add(entry);
                if (list.getChildCount() >= 2) later.add(list.getChildAt(list.getChildCount() - 2));
                entry.setVisibility(View.GONE);
            }
        }
        if (fold && !later.isEmpty()) {
            for (View hidden : later) hidden.setVisibility(View.GONE);
            final View sep = line();
            list.addView(sep);
            final View[] more = new View[1];
            more[0] = actionRow("expand_more", Local.of("Ещё") + " " + (pages.size() - 4), null, () -> {
                for (View hidden : later) hidden.setVisibility(View.VISIBLE);
                if (more[0] != null) more[0].setVisibility(View.GONE);
                sep.setVisibility(View.GONE);
                if (list instanceof Expressive.Group) ((Expressive.Group) list).refresh();
            });
            list.addView(more[0]);
        }
        return wrap(list);
    }

    /** A line under a page's title saying what the page is for. */
    private View lead(String words) {
        TextView view = new TextView(this);
        view.setText(words);
        view.setTextColor(skin.muted());
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        view.setLineSpacing(0, 1.1f);
        view.setPadding(dp(24), 0, dp(24), dp(10));
        return view;
    }

    /** The sections whose cards hold one or two rows with a name: short enough to sit on the shelf's page. */
    private java.util.Set<String> smallSections(int contentStart) {
        java.util.Map<String, Integer> rows = new java.util.HashMap<>();
        java.util.Set<String> odd = new java.util.HashSet<>();
        String section = null;
        for (int i = contentStart; i < column.getChildCount(); i++) {
            View item = column.getChildAt(i);
            if (item instanceof TextView && sectionTargets.containsValue(item)) {
                section = ((TextView) item).getText().toString();
                if (!rows.containsKey(section)) rows.put(section, 0);
                continue;
            }
            if (section == null) continue;
            int count = 0;
            boolean other = false;
            if (item instanceof ViewGroup && ((ViewGroup) item).getChildCount() > 0
                    && ((ViewGroup) item).getChildAt(0) instanceof Expressive.Group) {
                ViewGroup card = (ViewGroup) ((ViewGroup) item).getChildAt(0);
                for (int k = 0; k < card.getChildCount(); k++) {
                    View row = card.getChildAt(k);
                    if (row.getVisibility() == View.GONE) continue;
                    if (functionRow(row) != null || holdsSlider(row)) count++;
                    // a carousel, a picker, anything taller than a row: not a short page
                    else if (!(row instanceof TextView) && !(row instanceof SettingsPictures.Art)) other = true;
                }
            } else if (item.getTag(LEAD) == null) other = true;
            rows.put(section, rows.get(section) + count);
            if (other) odd.add(section);
        }
        java.util.Set<String> small = new java.util.HashSet<>();
        for (java.util.Map.Entry<String, Integer> one : rows.entrySet())
            if (one.getValue() >= 1 && one.getValue() <= 2 && !odd.contains(one.getKey())) small.add(one.getKey());
        // these stay on the shelf's page whatever is switched on in them: a page that
        // jumps into a tab of its own the moment its switch is turned is worse than none
        small.add(MOTION_BLUR);
        small.add(CLEAN_LINKS);
        return small;
    }

    /** A slider with its name above it: one setting, a row like any other. */
    private static boolean holdsSlider(View row) {
        if (row instanceof android.widget.SeekBar) return true;
        if (!(row instanceof ViewGroup)) return false;
        ViewGroup group = (ViewGroup) row;
        for (int i = 0; i < group.getChildCount() && i < 4; i++) if (group.getChildAt(i) instanceof android.widget.SeekBar) return true;
        return false;
    }

    /** Show only these sections, each under its own heading. */
    private void filterSections(int from, java.util.Set<String> sections) {
        boolean shown = false;
        for (int i = from; i < column.getChildCount(); i++) {
            View item = column.getChildAt(i);
            if (item instanceof TextView && sectionTargets.containsValue(item)) {
                String section = ((TextView) item).getText().toString();
                shown = sections.contains(section) && (!Version.LITE || inLite(section));
            } else if (item.getTag(LEAD) != null) continue;
            item.setVisibility(shown ? View.VISIBLE : View.GONE);
        }
    }

    private void filterGroup(int contentStart) {
        Shelf open = shelf(settingsPage);
        boolean shown = false, offered = true;
        for (int i = contentStart; i < column.getChildCount(); i++) {
            View item = column.getChildAt(i);
            if (item instanceof TextView && sectionTargets.containsValue(item)) {
                String section = ((TextView) item).getText().toString();
                shown = false;
                if (open != null) for (String name : open.sections) shown |= name.equals(section);
                offered = !Version.LITE || inLite(section);
                // a page of one section already says its name in the title
                if (shown && open != null && open.sections.length == 1) { item.setVisibility(View.GONE); continue; }
            } else if (item.getTag(LEAD) != null) continue;
            item.setVisibility(shown && offered ? View.VISIBLE : View.GONE);
        }
    }
    private static final int LEAD = 0x7e0c0340;

    /**
     * The sections that do something in TikTok Lite. The rest hook classes
     * Lite does not have, and a switch that does nothing is worse than none.
     */
    private static boolean inLite(String section) {
        return section.equals(Text.REGION) || section.equals(Text.COUNTRY)
                || section.equals(Text.ACCENT) || section.equals(Text.THEME)
                || section.equals(Text.DOWNLOADS) || section.equals(Text.BADGES) || section.equals(Text.ACCOUNT)
                || section.equals(Text.FUN_SCREAMERS) || section.equals(Text.FUN_CAT) || section.equals(Text.FUN_LAG)
                || section.equals(Text.DIAGNOSTICS) || section.equals(Text.DIARY)
                || section.equals(Text.THANKS) || section.equals(Text.CHANNEL);
    }

    private static final String BURN = Local.of("Защита экрана");
    /** The birthday game (2.3.1): in the silly things for good, from the 24th of November on. */
    private static final String PARTY_GAME = Party.title();
    private static final String PARTY_NOTE = Party.note();
    private static final String NICK_FONT = Local.of("Шрифт ника"),
            NICK_FONT_NOTE = "";
    private static final String FRAMES = Local.of("Рамки аватарки"),
            FRAMES_NOTE = Local.of("Рамка вокруг аватарки, её видят все с модом"),
            MOTION = Local.of("Защита от укачивания"),
            MOTION_NOTE = Local.of("Точки на экране, чтобы не тошнило в дороге");
    private static final boolean EDITOR_READY = true;
    private static final String EDITOR = Local.of("Редактор интерфейса"),
            EDITOR_NOTE = Local.of("Бета: прячь, двигай, поворачивай и перекрашивай что угодно"),
            CLEAN_LINKS = Local.of("Чистые ссылки"),
            CLEAN_LINKS_NOTE = Local.of("Ссылки на видео без меток"),
            FOX_BADGES = Local.of("Значки Лиса"),
            FOX_BADGES_NOTE = Local.of("Свои значки и что показывать у ника"),
            FOX_WRAPPED = Local.of("Итоги недели"),
            FOX_WRAPPED_NOTE = Local.of("Время, пик активности, новые значки"),
            FOX_RADAR = Local.of("Радар охватов"),
            FOX_RADAR_NOTE = Local.of("Как идут ваши видео"),
            FOX_ANTI = Local.of("Анти-алгоритм"),
            FOX_ANTI_NOTE = Local.of("Лента на время менее персональная"),
            FOX_DATA = Local.of("Данные Kitsunet"),
            FOX_DATA_NOTE = Local.of("Что собирается и как это очистить"),
            MOTION_BLUR = Local.of("Моушен блюр"),
            MOTION_BLUR_NOTE = Local.of("Размытие всего, что движется"),
            STATS = Local.of("Статистика видео"),
            STATS_NOTE = Local.of("Подробные цифры любого ролика"),
            TYPING = Local.of("Анимация набора текста"),
            TYPING_NOTE = Local.of("Буквы пружинят, пока печатаешь"),
            REPOSTS = Local.of("Мои репосты"),
            REPOSTS_NOTE = Local.of("Удалить все репосты разом"),
            MESSAGES = Local.of("Личные сообщения"),
            CHAT_MD3 = Local.of("MD3 чат"),
            AMBIENT = Local.of("Ambient"),
            PLAY_QUALITY = Local.of("Качество видео"),
            BEAT = Local.of("Вибрация в ритм музыки"),
            NO_FEED = Local.of("Без рекомендаций"),
            NO_FEED_NOTE = Local.of("Ни ленты «Для вас», ни кнопки «Главная»"),
            UI_MOTION = Local.of("Анимации интерфейса"),
            UI_MOTION_NOTE = Local.of("Кнопки пружинят, списки плавно появляются"),
            CHAT_MD3_NOTE = Local.of("Переписка в формах Material 3"),
            MESSAGES_NOTE = Local.of("Папки чатов и полоса историй"),
            INBOX_CLEAN = Local.of("Что скрыть во «Входящих»"),
            DELETED = Local.of("Удалённые сообщения"),
            DELETED_NOTE = Local.of("Что собеседник удалил, остаётся у тебя"),
            COMMENT_OPTIONS = Local.of("Настройки комментариев"),
            ENTRY_PROTECTION = Local.of("Защита входа"),
            GHOST = Local.of("Режим призрака"),
            GHOST_NOTE = Local.of("Без «в сети», «прочитано» и «печатает»");
    private static final String LOTUSTOK = "https://github.com/pikmis/lotustok";
    private static final String SANEK = "https://t.me/cahecheck";
    private static final String SPONSOR = Local.of("Реклама в видео"),
            SPONSOR_NOTE = Local.of("Пропуск рекламы, которую читают авторы");

    private boolean navigating;
    private boolean homeHero;
    /** The pages as last built, reused while only moving between them. */
    private java.util.List<View> built;
    private boolean keepPages;

    private void prebuild() {
        if (built != null || isFinishing() || isDestroyed()) return;
        final long began = android.os.SystemClock.uptimeMillis();
        try { prebuildNow(); } finally { Diary.note("timing: settings prebuild " + (android.os.SystemClock.uptimeMillis() - began) + " ms"); }
    }

    private void prebuildNow() {
        LinearLayout real = column;
        LinearLayout scratch = new LinearLayout(this);
        scratch.setOrientation(LinearLayout.VERTICAL);
        column = scratch;
        try {
            sectionTargets.clear();settingTargets.clear();
            disclosureBodies.clear();disclosureArrows.clear();
            buildContent();
            java.util.List<View> pages = new java.util.ArrayList<>();
            for (int i = 0; i < scratch.getChildCount(); i++) pages.add(scratch.getChildAt(i));
            scratch.removeAllViews();
            built = pages;
        } catch (Throwable error) {
            built = null;
            Diary.note("settings prebuild: " + error);
        } finally {
            scratch.removeAllViews();
            column = real;
        }
    }

    /** Moving to another page: shown from the pages already built. */
    private void navigate() {
        keepPages = true;
        rebuildAt(0);
    }
    private void goBack() {
        if(navigating)return;
        if (settingsGroup == STATS_PAGE) { finish(); return; }
        if (settingsGroup == QUICK_PAGE) { finish(); return; }
        if (searchQuery.length() > 0) { searchQuery = ""; rebuildAt(0); }
        else if (fromModules && settingsGroup != 0 && settingsGroup != MODULES_PAGE) { fromModules = false; openPage(MODULES_PAGE); }
        else if (settingsPage != null && shelvesOf(settingsGroup).size() > 1 && !flatGroup(settingsGroup) && !hiddenShelf(settingsPage)) {
            navigating=true;Motion.navigate(column,-1f,()->{settingsPage=null;navigate();navigating=false;});
        }
        else if (settingsGroup == COUNTRY_PAGE) {
            // back to where the country was chosen from
            navigating=true;Motion.navigate(column,-1f,()->{settingsGroup=countryFromGroup;settingsPage=countryFromPage;rebuildAt(0);navigating=false;});
        }
        else if (settingsGroup != 0) {
            // the flags are reached from the tools, so that is where back leads
            final int to = settingsGroup == FLAGS_PAGE ? 4 : 0;
            navigating=true;Motion.navigate(column,-1f,()->{settingsGroup=to;settingsPage=to==4?"diary":null;navigate();navigating=false;});
        }
        else finish();
    }

    @Override public void onBackPressed() { goBack(); }

    @Override protected void onDestroy() {
        Badges.stopTelling(badgeUpdates);
        if (column != null) { column.removeCallbacks(delayedRebuild); column.animate().withEndAction(null).cancel(); }
        if (page != null && scrollRestoreListener != null && page.getViewTreeObserver().isAlive())
            page.getViewTreeObserver().removeOnPreDrawListener(scrollRestoreListener);
        super.onDestroy();
    }

    private View caption(String message) {
        TextView view = new TextView(this);
        view.setText(message);
        view.setTextColor(skin.muted());
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        view.setPadding(dp(16), dp(12), dp(16), dp(4));
        return view;
    }

    /**
     * A segmented list in Material 3 Expressive: every row is a tile of its own,
     * with large outer corners, small inner ones and a thin gap between them.
     */
    /** The three styles side by side, each a small settings card drawn in it. */
    private View designPicker() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = row();
        head.addView(icon("palette"));
        head.addView(label(Text.DESIGN), grow());
        box.addView(sized(head, 52));
        // the three built in, then the ones people made (.mtui, UiStyle)
        java.util.List<UiStyle> styles = new java.util.ArrayList<>(java.util.Arrays.asList(UiStyle.MATERIAL, UiStyle.LIQUID, UiStyle.ACRYLIC,
                UiStyle.NEUMORPHIC, UiStyle.CONSOLE, UiStyle.DOTS));
        styles.addAll(UiStyle.installed(this));
        boolean many = styles.size() > 3;
        LinearLayout strip = new LinearLayout(this);
        strip.setPadding(dp(12), 0, dp(12), dp(14));
        String[] bases = {"md3", "glass", "fluent", "neumorph", "terminal", "nothing"};
        for (final UiStyle style : styles) {
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            boolean on = style.key.equals(Design.key());
            tile.addView(new SettingsArt.Style(this, skin, bases[style.base], on));
            TextView name = new TextView(this);
            name.setText(style.name);
            M3Type.line(name, 12, 0.4f);
            name.setTextColor(on ? skin.text : skin.muted());
            name.setTypeface(Typeface.create(on ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(true);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            name.setPadding(0, dp(6), 0, 0);
            tile.addView(name);
            tile.setPadding(dp(3), 0, dp(3), 0);
            tile.setOnClickListener(v -> { if (!style.key.equals(Design.key())) applyDesign(style.key); });
            if (UiStyle.custom(style.key)) tile.setOnLongClickListener(v -> { askToRemoveStyle(style); return true; });
            Motion.press(tile);
            strip.addView(tile, many ? new LinearLayout.LayoutParams(dp(112), ViewGroup.LayoutParams.WRAP_CONTENT)
                    : new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        if (many) {
            android.widget.HorizontalScrollView scroll = new android.widget.HorizontalScrollView(this);
            scroll.setHorizontalScrollBarEnabled(false);
            scroll.setClipToPadding(false);
            scroll.addView(strip);
            box.addView(scroll);
        } else box.addView(strip);
        box.addView(quiet(Text.DESIGN_NOTE));
        box.addView(line());
        box.addView(actionRow("download", Text.UI_FILE_INSTALL, Text.UI_FILE_INSTALL_NOTE, this::pickStyle));
        box.addView(line());
        box.addView(actionRow("upload", Text.UI_FILE_SAVE, Text.UI_FILE_SAVE_NOTE, this::saveStyle));
        box.addView(line());
        box.addView(actionRow("article", Text.UI_FILE_DOCS, null,
                () -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(DOCS_STYLES)))));
        return box;
    }

    private static final int PICK_LAYOUT = 0x4B4C;   // "KL"
    private static final int CREATE_LAYOUT = 0x4B4D; // "KM"

    private void pickLayout() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            // .ktlayout is nobody's registered type
            intent.setType("*/*");
            startActivityForResult(intent, PICK_LAYOUT);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    private void saveLayout() {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/octet-stream");
            intent.putExtra(Intent.EXTRA_TITLE, "kitsunet.ktlayout");
            startActivityForResult(intent, CREATE_LAYOUT);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    /** Presets: the editor's changes saved under a name, put back with one tap. */
    private void layoutPresets() {
        final Panel panel = Panel.with(this, skin, Local.of("Пресеты редактора"));
        final android.widget.EditText name = panel.field(Local.of("Название нового пресета"));
        panel.primaryKeepOpen(Local.of("Сохранить текущие правки"), () -> {
            String called = name.getText().toString().trim();
            if (called.length() == 0) {
                Screen.say(Local.of("Введите название"));
                return;
            }
            ViewEditor.savePreset(called);
            Screen.say(Local.of("Пресет сохранён"));
            rebuild();
        });
        for (final java.util.Map.Entry<String, String> one : ViewEditor.presets().entrySet()) {
            panel.item("star", one.getKey(), Local.of("Применить"), () -> {
                int got = ViewEditor.importLayout(one.getValue());
                Screen.say(got < 0 ? Local.of("Пресет не читается") : Local.of("Пресет применён"));
                rebuild();
            });
            panel.danger("block", Local.of("Удалить «") + one.getKey() + "»", null, () -> {
                ViewEditor.deletePreset(one.getKey());
                rebuild();
            });
        }
        panel.quiet(Text.CLOSE, null).show();
    }

    private static final int PICK_STYLE = 0x4D55;   // "MU"
    private static final int CREATE_STYLE = 0x4D56; // "MV"

    private void pickStyle() {
        try {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            // .mtui is nobody's registered type either
            intent.setType("*/*");
            startActivityForResult(intent, PICK_STYLE);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    private void saveStyle() {
        try {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("application/octet-stream");
            intent.putExtra(Intent.EXTRA_TITLE, UiStyle.fileName(Design.style().name));
            startActivityForResult(intent, CREATE_STYLE);
        } catch (Throwable error) {
            Toast.makeText(this, String.valueOf(error), Toast.LENGTH_LONG).show();
        }
    }

    private void reviewStyle(final Uri source) {
        Net.away("style review", () -> {
            String trouble = null;
            byte[] raw = null;
            UiStyle style = null;
            try (java.io.InputStream in = getContentResolver().openInputStream(source)) {
                java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
                byte[] chunk = new byte[8192];
                for (int n; in != null && (n = in.read(chunk)) > 0 && out.size() <= 40 * 1024; ) out.write(chunk, 0, n);
                raw = out.toByteArray();
                style = UiStyle.read(raw, null);
            } catch (UiStyle.Refused refused) {
                trouble = refused.getMessage();
            } catch (Throwable error) {
                trouble = Text.UI_FILE_UNREADABLE;
            }
            final UiStyle found = style;
            final byte[] file = raw;
            final String why = trouble;
            runOnUiThread(() -> {
                if (isFinishing()) return;
                if (found == null) {
                    Panel.with(this, skin, Text.UI_FILE_REFUSED).text(why).quiet(Local.of("Назад"), null).show();
                    return;
                }
                String[] bases = {"Material 3", "Liquid Glass", "Fluent", "Neumorphism", "Terminal", "Nothing"};
                StringBuilder about = new StringBuilder(found.name);
                if (!found.author.isEmpty()) about.append('\n').append(Text.UI_FILE_BY).append(' ').append(found.author);
                about.append('\n').append(Text.UI_FILE_BASED).append(' ').append(bases[found.base]);
                if (!found.description.isEmpty()) about.append("\n\n").append(found.description);
                Panel.with(this, skin, Text.UI_FILE_REVIEW).text(about.toString())
                        .primary(Text.UI_FILE_APPLY, () -> {
                            try {
                                UiStyle installed = UiStyle.install(this, file);
                                applyDesign(installed.key);
                                Screen.say(Text.UI_FILE_APPLIED);
                            } catch (UiStyle.Refused refused) {
                                Screen.say(refused.getMessage());
                            }
                        })
                        .quiet(Local.of("Назад"), null).show();
            });
        });
    }

    private void askToRemoveStyle(final UiStyle style) {
        Panel.with(this, skin, Text.UI_FILE_REMOVE).text(Text.UI_FILE_REMOVE_ASK + "\n\n" + style.name)
                .primary(Text.UI_FILE_REMOVE, () -> {
                    boolean wearing = style.key.equals(Design.key());
                    UiStyle.remove(this, style.key);
                    if (wearing) applyDesign("md3"); else rebuild();
                })
                .quiet(Local.of("Назад"), null).show();
    }

    private void chooseDesign() {
        Panel panel=Panel.with(this,skin,Text.DESIGN);
        panel.text(Text.DESIGN_NOTE).section(null);
        panel.option("Material 3","md3".equals(Design.key()),true,()->applyDesign("md3"));
        panel.option("Liquid Glass","glass".equals(Design.key()),true,()->applyDesign("glass"));
        panel.option("Fluent","fluent".equals(Design.key()),true,()->applyDesign("fluent"));
        panel.option("Neumorphism","neumorph".equals(Design.key()),true,()->applyDesign("neumorph"));
        panel.option("Terminal","terminal".equals(Design.key()),true,()->applyDesign("terminal"));
        panel.option("Nothing","nothing".equals(Design.key()),true,()->applyDesign("nothing"));
        for(UiStyle style:UiStyle.installed(this))panel.option(style.name,style.key.equals(Design.key()),true,()->applyDesign(style.key));
        panel.show();
    }

    private void applyDesign(String mode) {
        Design.choose(this,mode);
        dressTheWindow();
        Design.page(this,root,skin.page);
        rebuild();
        root.post(()->Design.own(root));
    }

    private LinearLayout card() {
        return new Expressive.Group(this, skin.card, (Accent.colour() & 0xFFFFFF) | 0x33000000);
    }

    /** A caption of a function, which wrap() turns into the (i) of the function's row. */
    private static final int CAPTION = 0x7e0c0440, INFO = 0x7e0c0441;

    /**
     * What a function is about goes behind a round (i) at the right of its row, not into a tile
     * of its own: a caption is given to the row above it, or to the one below when it comes first.
     * A caption with no row beside it stays as it was.
     */
    private void explain(ViewGroup card) {
        for (int i = 0; i < card.getChildCount(); i++) {
            Object note = card.getChildAt(i).getTag(CAPTION);
            if (!(note instanceof String) || ((String) note).length() == 0) continue;
            LinearLayout row = null;
            for (int k = i - 1; k >= 0 && row == null; k--) row = functionRow(card.getChildAt(k));
            for (int k = i + 1; k < card.getChildCount() && row == null; k++) row = functionRow(card.getChildAt(k));
            if (row == null) continue;
            card.removeViewAt(i);
            i--;
            info(row, (String) note);
        }
    }

    /** A row with a name on it: a switch, a choice or an action. */
    private LinearLayout functionRow(View view) {
        if (!(view instanceof LinearLayout) || view.getVisibility() != View.VISIBLE) return null;
        LinearLayout row = (LinearLayout) view;
        if (row.getOrientation() != LinearLayout.HORIZONTAL || row.getChildCount() < 2) return null;
        return firstText(row) != null ? row : null;
    }

    private void info(LinearLayout row, final String note) {
        Object had = row.getTag(INFO);
        if (had instanceof String[]) {
            ((String[]) had)[0] = ((String[]) had)[0] + "\n\n" + note;
            return;
        }
        final String[] said = {note};
        row.setTag(INFO, said);
        int after = row.getChildCount() - 1;
        for (int i = 0; i < row.getChildCount(); i++) {
            if (firstText(row.getChildAt(i)) != null) {
                after = i;
                break;
            }
        }
        TextView name = firstText(row);
        final String title = name == null ? "" : String.valueOf(name.getText());
        android.widget.ImageView button = new android.widget.ImageView(this);
        button.setImageDrawable(SettingsGlyph.make("info", skin.muted()));
        button.setPadding(dp(8), dp(8), dp(8), dp(8));
        GradientDrawable round = new GradientDrawable();
        round.setShape(GradientDrawable.OVAL);
        round.setColor(0xFFFFFFFF);
        button.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf((Accent.colour() & 0xFFFFFF) | 0x33000000), null, round));
        button.setContentDescription(title);
        button.setOnClickListener(v -> Panel.with(this, skin, title).text(said[0]).primary(Local.of("Понятно"), null).show());
        LinearLayout.LayoutParams place = new LinearLayout.LayoutParams(dp(40), dp(40));
        place.rightMargin = dp(4);
        row.addView(button, Math.min(after + 1, row.getChildCount()), place);
    }

    private static TextView firstText(View view) {
        if (view instanceof TextView) return (TextView) view;
        if (!(view instanceof ViewGroup)) return null;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            TextView found = firstText(group.getChildAt(i));
            if (found != null) return found;
        }
        return null;
    }

    /** A lone row is a one-tile list, so it looks like every other group. */
    private View wrap(View card) {
        if (card instanceof Expressive.Group) explain((ViewGroup) card);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(edge(), 0, edge(), dp(6));
        if (!(card instanceof Expressive.Group)) {
            LinearLayout single = card();
            single.addView(card);
            card = single;
        }
        box.addView(card, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    /** The side margin of the page: 16 in Material 3, as a compact window has it. */
    private int edge() {
        return dp(Design.fluent() ? 12 : 16);
    }

    /** The accent as text on the page: lighter on dark, darker on light. */
    private int accentInk() {
        return skin.dark() ? Expressive.mix(Accent.colour(), 0xFFFFFFFF, 0.45f)
                : Expressive.mix(Accent.colour(), 0xFF000000, 0.35f);
    }

    /** Icons of rows: the text colour a little back, like on-surface-variant. */
    private int iconInk() {
        return accentInk();
    }

    /** The accent laid thin over the card: the tonal container of M3. */
    private int accentTonal() {
        return Expressive.mix(skin.card, Accent.colour(), 0.24f);
    }

    private View line() {
        if (Design.glass()) {
            View rule = new View(this);
            android.graphics.drawable.LayerDrawable layers = new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[] {
                    new android.graphics.drawable.ColorDrawable(skin.card),
                    new android.graphics.drawable.InsetDrawable(new android.graphics.drawable.ColorDrawable((skin.text & 0xFFFFFF) | 0x24000000), dp(62), 0, 0, 0)});
            rule.setBackground(layers);
            rule.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(1) / 2)));
            return rule;
        }
        View spacer=new View(this);spacer.setVisibility(View.GONE);
        spacer.setLayoutParams(new LinearLayout.LayoutParams(0,0));return spacer;
    }

    private static int iosColour(String name) {
        switch (name) {
            case "palette": case "gradient": case "format_color_fill": case "wallpaper": return 0xFF5E5CE6;
            case "contrast": case "text_fields": case "edit": return 0xFF636366;
            case "animation": case "flare": case "star": return 0xFFFF375F;
            case "notifications": case "notifications_off": case "play_circle": case "block": return 0xFFFF3B30;
            case "lock": case "fingerprint": case "key": case "visibility_off": case "eye_open": case "eye_closed": case "visibility": return 0xFF8E8E93;
            case "download": case "update": case "link": case "public": case "language": case "place": case "info": case "cloud_upload": return 0xFF0A84FF;
            case "speed": case "bolt": case "fast_forward": case "fast_rewind": case "timeline": return 0xFFFF9F0A;
            case "chat": case "chat_bubble": case "people": case "group": case "person_add": case "schedule": return 0xFF30D158;
            case "extension": case "tune": case "settings": case "view_compact": return 0xFF64D2FF;
            case "favorite_border": case "verified": case "workspace_premium": case "account_circle": return 0xFFFF2D55;
            case "bug_report": case "article": case "restore": case "history": return 0xFF34C759;
            default: {
                int[] all = {0xFF0A84FF, 0xFF30D158, 0xFFFF9F0A, 0xFFFF375F, 0xFFBF5AF2, 0xFF5E5CE6, 0xFF64D2FF};
                return all[(name.hashCode() & 0x7FFFFFFF) % all.length];
            }
        }
    }

    private View iosIcon(String name) {
        android.graphics.drawable.Drawable glyph = name.equals("search") ? new Expressive.Magnifier(0xFFFFFFFF) : SettingsGlyph.make(name, 0xFFFFFFFF);
        ImageView view = new ImageView(this);
        if (glyph == null) {
            Bitmap picture = pictureFor(name);
            if (picture != null) glyph = new android.graphics.drawable.BitmapDrawable(getResources(), picture);
        }
        view.setImageDrawable(glyph);
        view.setScaleType(ImageView.ScaleType.FIT_CENTER);
        view.setPadding(dp(5), dp(5), dp(5), dp(5));
        int tone = iosColour(name);
        GradientDrawable box = new Design.FixedGradient(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[] {Expressive.mix(tone, 0xFFFFFFFF, 0.3f), tone, Expressive.mix(tone, 0xFF000000, 0.08f)});
        box.setCornerRadius(dp(7));
        box.setStroke(Math.max(1, dp(1) * 3 / 4), 0x33FFFFFF);
        view.setBackground(box);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(dp(29), dp(29));
        size.leftMargin = dp(2);
        size.rightMargin = dp(15);
        view.setLayoutParams(size);
        return view;
    }

    private LinearLayout row() {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        if (Design.glass()) row.setPadding(dp(16), dp(2), dp(16), dp(2));
        else if (Design.frosted()) row.setPadding(dp(16), dp(4), dp(20), dp(4));
        else row.setPadding(dp(16), dp(10), dp(16), dp(10));
        row.setMinimumHeight(dp(Design.glass() ? 48 : 56));
        Motion.press(row);
        return row;
    }

    private TextView label(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(skin.text);
        if (Design.frosted()) view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        else M3Type.line(view, 16, 0.5f);
        view.setIncludeFontPadding(false);view.setPadding(0,0,dp(12),0);
        return view;
    }

    private TextView detail(String text) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextColor(skin.muted());
        if (Design.frosted()) {
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        } else {
            M3Type.bodyMedium(view);
            view.setPadding(0, dp(2), 0, 0);
        }
        view.setIncludeFontPadding(false);
        return view;
    }

    private LinearLayout.LayoutParams grow() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
    }

    private View sized(View view, int height) {
        if (height > 1 && !Design.frosted()) height = height <= 56 ? 56 : height <= 72 ? 72 : 88;
        if (height > 1) view.setMinimumHeight(dp(Math.max(56, height)));
        view.setLayoutParams(new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                height <= 1 ? dp(height) : ViewGroup.LayoutParams.WRAP_CONTENT));
        return view;
    }

    /**
     * The bar itself: one line of why, and the button that does it.
     *
     * Painted in the card colour with a hairline above, so it reads as resting
     * on the page rather than floating over it, and padded underneath by
     * whatever the navigation bar takes -- otherwise the button sits under the
     * gesture pill.
     */
    private View restartBar() {
        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.VERTICAL);
        styleRestartBar(bar);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.HORIZONTAL);
        content.setGravity(Gravity.CENTER_VERTICAL);
        content.setPadding(dp(20), dp(10), dp(12), dp(10));

        RestartSymbol symbol = new RestartSymbol(this, Accent.colour());
        LinearLayout.LayoutParams symbolSize = new LinearLayout.LayoutParams(dp(24),dp(24));
        symbolSize.rightMargin = dp(12);
        content.addView(symbol,symbolSize);

        TextView why = new TextView(this);
        why.setText(Text.RESTART_PENDING);
        why.setTextColor(skin.text);
        why.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        content.addView(why, grow());

        TextView button = new TextView(this);
        button.setText(Text.RESTART);
        button.setTextColor(onAccent());
        button.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setIncludeFontPadding(false);button.setGravity(Gravity.CENTER);
        button.setPadding(dp(16),0,dp(16),0);button.setMinWidth(dp(132));
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(Accent.colour());
        pill.setCornerRadius(dp(24));
        button.setMinHeight(dp(48));
        button.setFocusable(true);
        button.setBackground(pill);
        button.setOnClickListener(v -> restartTikTok());
        LinearLayout.LayoutParams actionSize=new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,dp(48));actionSize.leftMargin=dp(12);content.addView(button,actionSize);
        why.setIncludeFontPadding(false);why.setMaxLines(2);why.setGravity(Gravity.CENTER_VERTICAL);
        restartSymbol=symbol;restartWhy=why;restartAction=button;restartBackground=pill;
        Fonts.applyTree(content);Motion.press(button);
        bar.addView(content);
        return bar;
    }

    /**
     * What to write on the accent: the palette holds a mint and a near-white
     * as well as the pink, and white letters on either of those are unreadable.
     */
    private int onAccent() {
        int colour = Accent.colour();
        int red = (colour >> 16) & 0xFF, green = (colour >> 8) & 0xFF, blue = colour & 0xFF;
        int brightness = (red * 299 + green * 587 + blue * 114) / 1000;
        return brightness > 150 ? 0xFF1C2C24 : 0xFFFFFFFF;
    }

    /**
     * How much of the bottom belongs to the system, keyboard excluded.
     *
     * The system window inset counts the keyboard as well, so a rebuild while
     * one was up -- adding a hashtag, say -- padded the restart bar by the
     * height of the keyboard and turned it into half a screen.
     */
    private int navigationBar() {
        try {
            android.view.WindowInsets insets = getWindow().getDecorView().getRootWindowInsets();
            if (insets == null) return 0;
            if (android.os.Build.VERSION.SDK_INT >= 30) {
                return insets.getInsets(
                        android.view.WindowInsets.Type.navigationBars()).bottom;
            }
            return insets.getStableInsetBottom();
        } catch (Throwable ignored) {
        }
        return 0;
    }

    private int statusBar() {
        try {
            android.view.WindowInsets insets = getWindow().getDecorView().getRootWindowInsets();
            int top = 0;
            if (insets != null) {
                top = android.os.Build.VERSION.SDK_INT >= 30
                        ? insets.getInsets(
                                android.view.WindowInsets.Type.statusBars()).top
                        : insets.getStableInsetTop();
            }
            if (top > 0) return top;
        } catch (Throwable ignored) {
        }
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return id > 0 ? getResources().getDimensionPixelSize(id) : dp(24);
    }

    private int dp(int value) {
        android.content.res.Resources r = getResources();
        float d = r != null && r.getDisplayMetrics() != null
                ? r.getDisplayMetrics().density
                : android.content.res.Resources.getSystem().getDisplayMetrics().density;
        return Math.round(value * d);
    }

    // ----------------------------------------------------- the small shapes

    private interface ColourChanged { void changed(int colour); }

    /** A full hue and saturation/value picker, with no colour-code entry. */
    private static final class AccentColourPicker extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float[] hsv = new float[3];
        private final int[] rainbow = {Color.RED, Color.YELLOW, Color.GREEN, Color.CYAN,
                Color.BLUE, 0xFFFF00FF, Color.RED};
        private ColourChanged changed;

        AccentColourPicker(Context context, int initial) {
            super(context);
            Color.colorToHSV(initial, hsv);
            setContentDescription(Text.ACCENT_PICKER);
        }

        void onColourChanged(ColourChanged listener) { changed = listener; }

        int colour() { return Color.HSVToColor(hsv); }
        void setColour(int colour){Color.colorToHSV(colour,hsv);invalidate();if(changed!=null)changed.changed(colour);}

        private float dp(float value) {
            return value * getResources().getDisplayMetrics().density;
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float pad = dp(10);
            float left = pad, right = getWidth() - pad, top = pad;
            float bottom = getHeight() - dp(42);
            int pureHue = Color.HSVToColor(new float[] {hsv[0], 1f, 1f});
            paint.setShader(new LinearGradient(left, top, right, top,
                    Color.WHITE, pureHue, Shader.TileMode.CLAMP));
            canvas.drawRect(left, top, right, bottom, paint);
            paint.setShader(new LinearGradient(left, top, left, bottom,
                    0x00000000, 0xFF000000, Shader.TileMode.CLAMP));
            canvas.drawRect(left, top, right, bottom, paint);
            paint.setShader(null);

            float markX = left + hsv[1] * (right - left);
            float markY = top + (1f - hsv[2]) * (bottom - top);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(2));
            paint.setColor(Color.BLACK);
            canvas.drawCircle(markX, markY, dp(8), paint);
            paint.setColor(Color.WHITE);
            canvas.drawCircle(markX, markY, dp(6), paint);

            float hueTop = bottom + dp(12), hueBottom = getHeight() - dp(8);
            paint.setStyle(Paint.Style.FILL);
            paint.setShader(new LinearGradient(left, hueTop, right, hueTop, rainbow,
                    null, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(left, hueTop, right, hueBottom, dp(5), dp(5), paint);
            paint.setShader(null);
            float hueX = left + hsv[0] / 360f * (right - left);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(3));
            paint.setColor(Color.WHITE);
            canvas.drawCircle(hueX, (hueTop + hueBottom) / 2f, dp(8), paint);
            paint.setStyle(Paint.Style.FILL);
        }

        @Override public boolean onTouchEvent(android.view.MotionEvent event) {
            if (event.getAction() == android.view.MotionEvent.ACTION_DOWN && getParent() != null)
                getParent().requestDisallowInterceptTouchEvent(true);
            if (event.getAction() != android.view.MotionEvent.ACTION_DOWN
                    && event.getAction() != android.view.MotionEvent.ACTION_MOVE
                    && event.getAction() != android.view.MotionEvent.ACTION_UP) return true;
            float pad = dp(10), left = pad, right = Math.max(left + 1, getWidth() - pad);
            float top = pad, bottom = getHeight() - dp(42);
            if (event.getY() <= bottom + dp(5)) {
                hsv[1] = Math.max(0f, Math.min(1f, (event.getX() - left) / (right - left)));
                hsv[2] = 1f - Math.max(0f, Math.min(1f,
                        (event.getY() - top) / Math.max(1f, bottom - top)));
            } else {
                hsv[0] = Math.max(0f, Math.min(1f,
                        (event.getX() - left) / (right - left))) * 360f;
            }
            invalidate();
            if (changed != null) changed.changed(colour());
            return true;
        }
    }

    /** A tick, drawn rather than typed: the glyph fonts have is never the one. */
    private static final class Check extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        Check(Context context, int colour) {
            super(context);
            paint.setColor(colour);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onMeasure(int widthSpec, int heightSpec) {
            int size = Math.round(22 * getResources().getDisplayMetrics().density);
            setMeasuredDimension(size, size);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float unit = getWidth() / 22f;
            paint.setStrokeWidth(unit * 2.2f);
            float y = getHeight() / 2f;
            canvas.drawLine(unit * 4, y + unit, unit * 9, y + unit * 5.5f, paint);
            canvas.drawLine(unit * 9, y + unit * 5.5f, unit * 18, y - unit * 5f, paint);
        }
    }

    /** Circle at rest; a rounded square and outline indicate the selected colour. */
    private static final class Dot extends View {
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final android.graphics.RectF box = new android.graphics.RectF();
        private final android.graphics.Path outline = new android.graphics.Path();
        private boolean chosen;
        private float selection;
        private android.animation.ValueAnimator animation;

        Dot(Context context, int colour, boolean chosen) {
            super(context);
            this.chosen=chosen; selection=chosen?1f:0f;
            fill.setColor(colour); ring.setColor(colour); ring.setStyle(Paint.Style.STROKE);
            setSelected(chosen); setFocusable(true);
        }
        private final Paint customInk=new Paint(Paint.ANTI_ALIAS_FLAG);
        private float customProgress;
        private android.animation.ValueAnimator colourAnimation;
        void reveal(int colour){
            choose(true,true);ring.setColor(colour);
            if(!Motion.enabled(getContext())){fill.setShader(null);fill.setColor(colour);invalidate();return;}
            if(colourAnimation!=null)colourAnimation.cancel();customInk.setColor(colour);customProgress=0;
            colourAnimation=android.animation.ValueAnimator.ofFloat(0,1);colourAnimation.setDuration(220L);
            colourAnimation.addUpdateListener(a->{customProgress=(Float)a.getAnimatedValue();invalidate();});
            colourAnimation.addListener(new android.animation.AnimatorListenerAdapter(){@Override public void onAnimationEnd(android.animation.Animator a){fill.setShader(null);fill.setColor(colour);customProgress=0;colourAnimation=null;invalidate();}});
            colourAnimation.start();
        }
        void choose(boolean selected, boolean animate) {
            chosen=selected; setSelected(selected);
            if (animation!=null) {animation.cancel();animation=null;}
            if (!animate || !Motion.enabled(getContext())) {selection=chosen?1f:0f;invalidate();return;}
            animation=android.animation.ValueAnimator.ofFloat(selection,chosen?1f:0f);
            animation.setDuration(180L);
            animation.addUpdateListener(a -> {selection=(Float)a.getAnimatedValue();invalidate();});
            animation.start();
        }
        @Override protected void onMeasure(int width, int height) {
            int size=Math.round(26*getResources().getDisplayMetrics().density);
            setMeasuredDimension(resolveSize(size,width),resolveSize(size,height));
        }
        @Override protected void onDraw(Canvas canvas) {
            float unit=getResources().getDisplayMetrics().density;
            float x=getWidth()/2f,y=getHeight()/2f;
            float radius=Math.max(1f,Math.min(x,y)-6*unit);
            // chosen: the circle grows a little, scallops into a cookie and turns one lobe
            Expressive.shape(outline,Expressive.COOKIE9,x,y,radius+3*unit*selection,selection,selection*360f/Expressive.lobes(Expressive.COOKIE9));
            canvas.drawPath(outline,fill);
            if(customProgress>0){customInk.setAlpha(Math.round(255*customProgress));canvas.drawPath(outline,customInk);}
            if (selection>0f) {
                int shade=fill.getColor();
                boolean light=(Color.red(shade)*299+Color.green(shade)*587+Color.blue(shade)*114)/1000>150;
                ring.setStyle(Paint.Style.STROKE);ring.setStrokeCap(Paint.Cap.ROUND);ring.setStrokeWidth(2.4f*unit);
                ring.setColor(light ? 0xFF111111 : 0xFFFFFFFF);ring.setAlpha(Math.round(255*Math.min(1f,selection)));
                canvas.drawLine(x-5*unit,y+0.5f*unit,x-1.5f*unit,y+4*unit,ring);
                canvas.drawLine(x-1.5f*unit,y+4*unit,x+5.5f*unit,y-3.5f*unit,ring);
            }
        }
        @Override public void onInitializeAccessibilityNodeInfo(android.view.accessibility.AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (hasOnClickListeners()) {info.setCheckable(true);info.setChecked(chosen);info.setClassName("android.widget.RadioButton");}
        }
        @Override protected void onDetachedFromWindow() {
            if (animation!=null) {animation.cancel();animation=null;}
            if(colourAnimation!=null){colourAnimation.cancel();colourAnimation=null;}
            selection=chosen?1f:0f;super.onDetachedFromWindow();
        }
    }
}
