package cat.narezany.kitsunet;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

final class CoinsPage extends LinearLayout {
    private static final int QUESTS = 0, TAP = 1, TRADE = 2, HISTORY = 3, PER_PAGE = 6;
    private static int tab = QUESTS;
    private static boolean selling;
    private final Activity activity;
    private final int page, card, ink, soft, primary, onPrimary, tonal, onTonal;
    private final boolean dark;
    private final LinearLayout body;
    private final Map<String, String> questTitles = new HashMap<>();
    private JSONObject state;
    private String trouble;
    private int tradePage;
    private TextView number;

    CoinsPage(Activity activity, Skin skin) {
        super(activity);
        this.activity = activity;
        setOrientation(VERTICAL);
        dark = skin.dark();
        page = skin.page;
        card = skin.card;
        ink = skin.text;
        soft = skin.muted();
        primary = Design.m3Primary(skin);
        onPrimary = Design.m3OnPrimary(skin);
        tonal = Design.m3TonalContainer(skin);
        onTonal = Design.m3OnTonalContainer(skin);
        setPadding(dp(16), 0, dp(16), dp(24));
        addView(hero(), lp(-1, 132, 0, 4, 0, 0));
        addView(tabs(), lp(-1, -2, 0, 16, 0, 0));
        body = new LinearLayout(activity);
        body.setOrientation(VERTICAL);
        addView(body, lp(-1, -2, 0, 0, 0, 0));
        load();
    }

    private int dp(float v) {
        return TuneParts.dp(activity, v);
    }

    private LinearLayout.LayoutParams lp(int w, int h, int l, int t, int r, int b) {
        return GiftSheets.lp(activity, w, h, l, t, r, b);
    }

    private View hero() {
        FrameLayout hero = new FrameLayout(activity) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();

            @Override
            protected void dispatchDraw(Canvas canvas) {
                rect.set(0, 0, getWidth(), getHeight());
                paint.setShader(new LinearGradient(0, 0, getWidth(), getHeight(), primary, Expressive.mix(primary, 0xFF000000, 0.32f), Shader.TileMode.CLAMP));
                canvas.drawRoundRect(rect, dp(28), dp(28), paint);
                super.dispatchDraw(canvas);
            }
        };
        hero.setClipChildren(false);
        final CoinGlyph face = new CoinGlyph(false);
        final ImageView coin = new ImageView(activity);
        coin.setImageDrawable(face);
        FrameLayout.LayoutParams coinAt = new FrameLayout.LayoutParams(dp(64), dp(64), Gravity.LEFT | Gravity.CENTER_VERTICAL);
        coinAt.leftMargin = dp(22);
        hero.addView(coin, coinAt);
        coin.setOnClickListener(v -> toss(coin, face));
        LinearLayout words = new LinearLayout(activity);
        words.setOrientation(VERTICAL);
        number = GiftSheets.text(activity, Coins.balance() >= 0 ? GiftSheets.number(Coins.balance()) : "…", onPrimary, 40, true);
        words.addView(number);
        words.addView(GiftSheets.text(activity, Local.of("китсу-коинов"), TuneParts.alpha(onPrimary, 0.8f), 15, false));
        FrameLayout.LayoutParams wordsAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.LEFT | Gravity.CENTER_VERTICAL);
        wordsAt.leftMargin = dp(104);
        hero.addView(words, wordsAt);
        return hero;
    }

    private boolean tossing;

    private void toss(final ImageView coin, final CoinGlyph face) {
        if (tossing) return;
        tossing = true;
        final boolean result = Math.random() < 0.5;
        final int turns = 5 + (int) (Math.random() * 3);
        ValueAnimator anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(1100);
        anim.setInterpolator(new DecelerateInterpolator(1.2f));
        final boolean startBack = backShown;
        final int halves = turns * 2 + (result != startBack ? 1 : 0);
        anim.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            float lift = (float) Math.sin(Math.PI * t);
            coin.setTranslationY(-dp(110) * lift);
            coin.setScaleX(1f + 0.25f * lift);
            coin.setScaleY(1f + 0.25f * lift);
            double angle = t * halves * Math.PI;
            face.squash((float) Math.abs(Math.cos(angle)));
            int half = (int) Math.floor((angle + Math.PI / 2) / Math.PI);
            face.back((half % 2 == 1) != startBack);
        });
        anim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                face.squash(1f);
                face.back(result);
                backShown = result;
                coin.setTranslationY(0);
                coin.setScaleX(1f);
                coin.setScaleY(1f);
                tossing = false;
                coin.animate().scaleX(1.08f).scaleY(0.92f).setDuration(80).withEndAction(() ->
                        coin.animate().scaleX(1f).scaleY(1f).setDuration(160).setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start()).start();
                if (Motion.haptics()) coin.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
            }
        });
        anim.start();
    }

    private boolean backShown;

    private View tabs() {
        LinearLayout bar = new LinearLayout(activity);
        bar.setPadding(dp(4), dp(4), dp(4), dp(4));
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(card);
        shape.setCornerRadius(dp(24));
        bar.setBackground(shape);
        String[][] all = {{"check", Local.of("Задания")}, {"touch_app", Local.of("Тапать")}, {"swap_horiz", Local.of("Обмен")}, {"history", Local.of("История")}};
        for (int i = 0; i < all.length; i++) {
            final int which = i;
            boolean on = tab == i;
            LinearLayout item = new LinearLayout(activity);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, dp(10), 0, dp(10));
            if (on) {
                GradientDrawable pill = new GradientDrawable();
                pill.setColor(tonal);
                pill.setCornerRadius(dp(20));
                item.setBackground(pill);
            }
            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(SettingsGlyph.make(all[i][0], on ? onTonal : soft));
            item.addView(icon, lp(18, 18, 0, 0, 4, 0));
            item.addView(GiftSheets.text(activity, all[i][1], on ? onTonal : soft, 13, true));
            item.setOnClickListener(v -> {
                if (tab == which) return;
                tab = which;
                tradePage = 0;
                ViewGroup parent = (ViewGroup) bar.getParent();
                int at = parent.indexOfChild(bar);
                parent.removeView(bar);
                parent.addView(tabs(), at, lp(-1, -2, 0, 16, 0, 0));
                fill(true);
            });
            Motion.touch(item);
            bar.addView(item, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        }
        return bar;
    }

    void load() {
        body.removeAllViews();
        TuneParts.Spinner spinner = new TuneParts.Spinner(activity);
        spinner.colour(primary);
        LinearLayout.LayoutParams at = lp(44, 44, 0, 40, 0, 0);
        at.gravity = Gravity.CENTER_HORIZONTAL;
        body.addView(spinner, at);
        Coins.state((answer, said) -> {
            if (!isAttachedToWindow()) return;
            if (Mine.PROVE.equals(said)) {
                ProfileTrack.prove(activity, this::load);
                return;
            }
            state = answer;
            trouble = said;
            if (answer != null) number.setText(GiftSheets.number(answer.optInt("balance")));
            CoinsScreen.shown();
            fill(false);
        });
    }

    private void fill(boolean animate) {
        body.removeAllViews();
        if (state == null) {
            note(trouble == null ? Local.of("Не получилось загрузить") : trouble);
            return;
        }
        remember(state.optJSONArray("daily"));
        remember(state.optJSONArray("weekly"));
        if (tab == QUESTS) {
            section(Local.of("Сегодня"));
            quests(state.optJSONArray("daily"));
            section(Local.of("На этой неделе"));
            quests(state.optJSONArray("weekly"));
        } else if (tab == TAP) tapper();
        else if (tab == TRADE) {
            exchangeSwitch();
            if (selling) trade();
            else shop();
        } else history();
        if (animate && Motion.enabled(activity)) {
            body.setAlpha(0f);
            body.setTranslationY(dp(12));
            body.animate().alpha(1f).translationY(0).setDuration(220).start();
        }
    }

    private void remember(JSONArray list) {
        for (int i = 0; list != null && i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            questTitles.put(one.optString("id"), one.optString("title"));
            if (one.has("icon")) questIcons.put(one.optString("id"), one.optString("icon"));
        }
    }

    private void section(String words) {
        TextView title = GiftSheets.text(activity, words.toUpperCase(java.util.Locale.getDefault()), soft, 13, true);
        title.setLetterSpacing(0.04f);
        body.addView(title, lp(-1, -2, 4, 20, 4, 8));
    }

    private void note(String words) {
        TextView line = GiftSheets.text(activity, words, soft, 15, false);
        line.setSingleLine(false);
        line.setGravity(Gravity.CENTER);
        body.addView(line, lp(-1, -2, 8, 28, 8, 8));
    }

    private GradientDrawable segment(int index, int count, int colour) {
        GradientDrawable back = new GradientDrawable();
        float big = dp(20), small = dp(4);
        float top = index == 0 ? big : small, bottom = index == count - 1 ? big : small;
        back.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
        back.setColor(colour);
        return back;
    }

    private final java.util.Map<String, String> questIcons = new java.util.HashMap<>();

    private String questIcon(String id) {
        String known = questIcons.get(id);
        if (known != null && !known.isEmpty()) return known;
        if (id.equals("all_daily")) return "local_fire_department";
        if (id.startsWith("deep")) return "visibility";
        if (id.startsWith("week_")) return questIcon(id.substring(5));
        if (id.startsWith("watch")) return "play_circle";
        if (id.startsWith("time")) return "schedule";
        if (id.startsWith("like")) return "favorite";
        if (id.startsWith("comments")) return "chat_bubble";
        if (id.startsWith("days")) return "timeline";
        return "star";
    }

    private void quests(JSONArray list) {
        if (list == null) return;
        LinearLayout group = new LinearLayout(activity);
        group.setOrientation(VERTICAL);
        for (int i = 0; i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            boolean done = one.optBoolean("done");
            int goal = Math.max(1, one.optInt("goal")), progress = Math.min(one.optInt("progress"), goal);
            LinearLayout row = new LinearLayout(activity);
            row.setOrientation(VERTICAL);
            row.setPadding(dp(14), dp(14), dp(16), dp(14));
            row.setBackground(segment(i, list.length(), done ? Expressive.mix(card, primary, 0.14f) : card));
            LinearLayout top = new LinearLayout(activity);
            top.setGravity(Gravity.CENTER_VERTICAL);
            FrameLayout badge = new FrameLayout(activity);
            GradientDrawable square = new GradientDrawable();
            square.setColor(done ? primary : tonal);
            square.setCornerRadius(dp(14));
            badge.setBackground(square);
            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(SettingsGlyph.make(done ? "check" : questIcon(one.optString("id")), done ? onPrimary : onTonal));
            badge.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            top.addView(badge, lp(40, 40, 0, 0, 12, 0));
            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(VERTICAL);
            TextView name = GiftSheets.text(activity, one.optString("title"), ink, 15, false);
            name.setSingleLine(false);
            words.addView(name);
            words.addView(GiftSheets.text(activity, progress + " / " + goal, soft, 12, false));
            top.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            top.addView(GiftSheets.coin(activity, 20));
            top.addView(GiftSheets.text(activity, String.valueOf(one.optInt("reward")), primary, 16, true), lp(-2, -2, 4, 0, 0, 0));
            row.addView(top);
            if (!done) {
                View bar = new View(activity) {
                    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
                    private final RectF rect = new RectF();

                    @Override
                    protected void onDraw(Canvas canvas) {
                        float r = getHeight() / 2f;
                        rect.set(0, 0, getWidth(), getHeight());
                        paint.setColor(TuneParts.alpha(primary, 0.18f));
                        canvas.drawRoundRect(rect, r, r, paint);
                        rect.set(0, 0, Math.max(getHeight(), getWidth() * (progress / (float) goal)), getHeight());
                        paint.setColor(primary);
                        canvas.drawRoundRect(rect, r, r, paint);
                    }
                };
                row.addView(bar, lp(-1, 6, 52, 10, 0, 0));
            }
            group.addView(row, lp(-1, -2, 0, i == 0 ? 0 : 2, 0, 0));
        }
        body.addView(group);
    }

    private void trade() {
        JSONArray all = state.optJSONArray("sellable");
        if (all == null || all.length() == 0) {
            note(Local.of("Обменивать пока нечего. Значок саппортера на коины не меняется"));
            return;
        }
        section(Local.of("Значки и рамки на коины"));
        int pages = (all.length() + PER_PAGE - 1) / PER_PAGE;
        tradePage = Math.max(0, Math.min(tradePage, pages - 1));
        int from = tradePage * PER_PAGE, to = Math.min(all.length(), from + PER_PAGE);
        LinearLayout group = new LinearLayout(activity);
        group.setOrientation(VERTICAL);
        for (int i = from; i < to; i++) {
            final JSONObject one = all.optJSONObject(i);
            if (one == null) continue;
            final String type = one.optString("type"), id = one.optString("id");
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(16), dp(12));
            row.setBackground(segment(i - from, to - from, card));
            ImageView picture = new ImageView(activity);
            picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
            String title;
            if ("badge".equals(type)) {
                Badges.Badge badge = Badges.byId(id);
                title = badge == null || badge.title == null ? id : badge.title;
                if (badge != null) picture.setImageDrawable(Badge.large(row, badge));
            } else {
                Frames.Frame frame = Frames.byId(id);
                title = frame == null || frame.title == null ? id : frame.title;
                if (frame != null) {
                    android.graphics.Bitmap art = Frames.picture(activity, frame.image);
                    if (art != null) picture.setImageBitmap(art);
                    else picture.setImageDrawable(SettingsGlyph.make("account_circle", soft));
                }
            }
            row.addView(picture, lp(40, 40, 0, 0, 12, 0));
            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(VERTICAL);
            words.addView(GiftSheets.text(activity, title, ink, 15, true));
            words.addView(GiftSheets.text(activity, "badge".equals(type) ? Local.of("Значок") : Local.of("Рамка"), soft, 12, false));
            row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(GiftSheets.price(activity, one.optInt("value"), tonal, onTonal, 14, 18));
            final String name = title;
            row.setOnClickListener(v -> Popup.ask(activity, Local.of("Обменять?"),
                    name + "\n" + Local.of("Он исчезнет насовсем, вместо него придут коины."), Local.of("Обменять"),
                    () -> Coins.convert(type, id, (answer, said) -> {
                        if (answer != null) load();
                        else if (Mine.PROVE.equals(said)) ProfileTrack.prove(activity, this::load);
                        else Screen.say(said);
                    }), Text.CANCEL, null, null, null));
            Motion.touch(row);
            group.addView(row, lp(-1, -2, 0, i == from ? 0 : 2, 0, 0));
        }
        body.addView(group);
        if (pages > 1) {
            LinearLayout bar = new LinearLayout(activity);
            bar.setGravity(Gravity.CENTER);
            TuneParts.Button back = new TuneParts.Button(activity, 22);
            back.colours(card, ink);
            back.glyph("arrow_back");
            back.setOnClickListener(v -> {
                tradePage = (tradePage + pages - 1) % pages;
                fill(true);
            });
            TuneParts.Button next = new TuneParts.Button(activity, 22);
            next.colours(card, ink);
            next.glyph("arrow_forward");
            next.setOnClickListener(v -> {
                tradePage = (tradePage + 1) % pages;
                fill(true);
            });
            bar.addView(back, lp(44, 44, 0, 0, 0, 0));
            bar.addView(GiftSheets.text(activity, (tradePage + 1) + " / " + pages, soft, 14, true), lp(-2, -2, 18, 0, 18, 0));
            bar.addView(next, lp(44, 44, 0, 0, 0, 0));
            body.addView(bar, lp(-1, -2, 0, 12, 0, 0));
        }
    }

    private void history() {
        JSONArray list = state.optJSONArray("history");
        if (list == null || list.length() == 0) {
            note(Local.of("Здесь появятся начисления и списания"));
            return;
        }
        section(Local.of("Последние"));
        LinearLayout group = new LinearLayout(activity);
        group.setOrientation(VERTICAL);
        java.text.SimpleDateFormat when = new java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault());
        for (int i = 0; i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            int delta = one.optInt("delta");
            String reason = one.optString("reason"), note = one.optString("note");
            String title, glyph;
            if ("quest".equals(reason)) {
                title = questTitles.containsKey(note) ? questTitles.get(note) : Local.of("Задание");
                glyph = questIcon(note);
            } else if ("badge".equals(reason)) {
                Badges.Badge badge = Badges.byId(note);
                title = Local.of("Обмен значка") + (badge != null && badge.title != null ? " «" + badge.title + "»" : "");
                glyph = "verified";
            } else if ("frame".equals(reason)) {
                title = Local.of("Обмен рамки");
                glyph = "account_circle";
            } else if ("present".equals(reason)) {
                title = Local.of("Покупка подарка");
                glyph = "redeem";
            } else if ("upgrade".equals(reason)) {
                title = Local.of("Улучшение подарка");
                glyph = "upgrade";
            } else if ("refund".equals(reason)) {
                Presents.Kind gift = Presents.kind(note);
                title = Local.of("Обмен подарка") + (gift != null ? " «" + gift.title + "»" : "");
                glyph = "redeem";
            } else if ("tap".equals(reason)) {
                title = Local.of("Тапалка");
                glyph = "touch_app";
            } else if (reason.startsWith("shop_")) {
                title = Local.of("Покупка в лавке") + " «" + itemTitle(reason.substring(5), note) + "»";
                glyph = "storefront";
            } else if ("market_buy".equals(reason)) {
                title = Local.of("Покупка на маркете");
                glyph = "sell";
            } else if ("market_sell".equals(reason)) {
                title = Local.of("Продажа на маркете");
                glyph = "sell";
            } else {
                title = note.isEmpty() ? Local.of("Подарок") : note;
                glyph = "redeem";
            }
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(16), dp(12));
            row.setBackground(segment(i, list.length(), card));
            FrameLayout badge = new FrameLayout(activity);
            GradientDrawable square = new GradientDrawable();
            square.setColor(delta >= 0 ? tonal : TuneParts.alpha(ink, 0.08f));
            square.setCornerRadius(dp(14));
            badge.setBackground(square);
            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(SettingsGlyph.make(glyph, delta >= 0 ? onTonal : soft));
            badge.addView(icon, new FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER));
            row.addView(badge, lp(40, 40, 0, 0, 12, 0));
            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(VERTICAL);
            TextView name = GiftSheets.text(activity, title, ink, 15, false);
            name.setSingleLine(false);
            words.addView(name);
            words.addView(GiftSheets.text(activity, when.format(new java.util.Date(one.optLong("at") * 1000L)), soft, 12, false));
            row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            row.addView(GiftSheets.text(activity, (delta >= 0 ? "+" : "−") + GiftSheets.number(Math.abs(delta)), delta >= 0 ? primary : soft, 16, true), lp(-2, -2, 8, 0, 4, 0));
            row.addView(GiftSheets.coin(activity, 18));
            group.addView(row, lp(-1, -2, 0, i == 0 ? 0 : 2, 0, 0));
        }
        body.addView(group);
    }

    private void exchangeSwitch() {
        LinearLayout row = new LinearLayout(activity);
        String[] names = {Local.of("Купить"), Local.of("Продать")};
        for (int i = 0; i < 2; i++) {
            final boolean sell = i == 1;
            boolean on = sell == selling;
            TextView chip = GiftSheets.text(activity, names[i], on ? onTonal : soft, 14, true);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(dp(16), 0, dp(16), 0);
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(on ? tonal : card);
            shape.setCornerRadius(dp(18));
            chip.setBackground(shape);
            chip.setOnClickListener(v -> {
                if (selling == sell) return;
                selling = sell;
                tradePage = 0;
                fill(true);
            });
            Motion.touch(chip);
            row.addView(chip, lp(-2, 36, 0, 0, 6, 0));
        }
        body.addView(row, lp(-1, -2, 0, 16, 0, 0));
    }

    private String itemTitle(String type, String id) {
        if ("badge".equals(type)) {
            Badges.Badge badge = Badges.byId(id);
            return badge == null || badge.title == null ? id : badge.title;
        }
        if ("frame".equals(type)) {
            Frames.Frame frame = Frames.byId(id);
            return frame == null || frame.title == null ? id : frame.title;
        }
        NickFonts.Font font = NickFonts.byId(id);
        return font == null ? id : font.title;
    }

    private View itemPicture(String type, String id) {
        if ("font".equals(type)) {
            TextView sample = GiftSheets.text(activity, "Аа", onTonal, 18, false);
            sample.setGravity(Gravity.CENTER);
            android.graphics.Typeface face = NickFonts.typeface(id);
            if (face != null) sample.setTypeface(face);
            Fonts.keep(sample);
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(tonal);
            shape.setCornerRadius(dp(12));
            sample.setBackground(shape);
            return sample;
        }
        ImageView picture = new ImageView(activity);
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if ("badge".equals(type)) {
            Badges.Badge badge = Badges.byId(id);
            if (badge != null) picture.setImageDrawable(Badge.large(picture, badge));
        } else {
            Frames.Frame frame = Frames.byId(id);
            android.graphics.Bitmap art = frame == null ? null : Frames.picture(activity, frame.image);
            if (art != null) picture.setImageBitmap(art);
            else picture.setImageDrawable(SettingsGlyph.make("account_circle", soft));
        }
        return picture;
    }

    private void shop() {
        JSONArray all = state.optJSONArray("shop");
        if (all == null || all.length() == 0) {
            note(Local.of("В лавке пока ничего нет"));
            return;
        }
        section(Local.of("Значки, рамки и шрифты"));
        LinearLayout group = new LinearLayout(activity);
        group.setOrientation(VERTICAL);
        for (int i = 0; i < all.length(); i++) {
            final JSONObject one = all.optJSONObject(i);
            if (one == null) continue;
            final String type = one.optString("type"), id = one.optString("item");
            final int price = one.optInt("price"), offer = one.optInt("id");
            boolean owned = one.optBoolean("owned");
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            row.setBackground(segment(i, all.length(), card));
            row.addView(itemPicture(type, id), lp(40, 40, 0, 0, 12, 0));
            final String title = itemTitle(type, id);
            LinearLayout words = new LinearLayout(activity);
            words.setOrientation(VERTICAL);
            words.addView(GiftSheets.text(activity, title, ink, 15, true));
            words.addView(GiftSheets.text(activity, "badge".equals(type) ? Local.of("Значок") : "frame".equals(type) ? Local.of("Рамка") : Local.of("Шрифт ника"), soft, 12, false));
            row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (owned) {
                TextView have = GiftSheets.text(activity, Local.of("Уже есть"), soft, 13, true);
                have.setPadding(dp(12), dp(6), dp(12), dp(6));
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(TuneParts.alpha(ink, 0.08f));
                shape.setCornerRadius(dp(14));
                have.setBackground(shape);
                row.addView(have);
            } else {
                row.addView(GiftSheets.price(activity, price, primary, onPrimary, 14, 18));
                row.setOnClickListener(v -> Popup.ask(activity, Local.of("Купить?"),
                        title + "\n" + GiftSheets.coinsCount(price), Local.of("Купить"),
                        () -> Coins.buy(offer, price, (answer, said) -> {
                            if (answer != null) {
                                Screen.say(title + " " + Local.of("теперь твой"));
                                load();
                            } else if (Mine.PROVE.equals(said)) ProfileTrack.prove(activity, this::load);
                            else Screen.say(said);
                        }), Text.CANCEL, null, null, null));
                Motion.touch(row);
            }
            group.addView(row, lp(-1, -2, 0, i == 0 ? 0 : 2, 0, 0));
        }
        body.addView(group);
    }

    private final java.util.List<JSONObject> taps = new java.util.ArrayList<>();
    private final long[] lastGaps = new long[24];
    private int gapCount;
    private long tapStart, lastTap, holdUntil;
    private final Runnable restTick = this::showTap;
    private boolean sending, suspicious;
    private TextView tapLeft, tapToday, tapTotal;
    private View tapBar;
    private float tapShare;
    private JSONObject tapState;
    private final android.os.Handler tapTimer = new android.os.Handler(android.os.Looper.getMainLooper());

    private static final class TapFx extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final java.util.List<float[]> rings = new java.util.ArrayList<>();
        private final java.util.List<float[]> sparks = new java.util.ArrayList<>();
        private final int colour;
        private final float density;

        TapFx(Context context, int colour) {
            super(context);
            this.colour = colour;
            density = context.getResources().getDisplayMetrics().density;
        }

        void hit(float x, float y, boolean big) {
            long now = android.os.SystemClock.uptimeMillis();
            rings.add(new float[]{x, y, now, big ? 1f : 0f});
            int count = big ? 14 : 6;
            for (int i = 0; i < count; i++) {
                double angle = Math.random() * Math.PI * 2;
                float speed = (float) (60 + Math.random() * (big ? 160 : 90)) * density;
                sparks.add(new float[]{x, y, (float) Math.cos(angle) * speed, (float) Math.sin(angle) * speed, now, (float) (2 + Math.random() * 2.5) * density});
            }
            postInvalidateOnAnimation();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            long now = android.os.SystemClock.uptimeMillis();
            paint.setStyle(Paint.Style.STROKE);
            for (java.util.Iterator<float[]> it = rings.iterator(); it.hasNext(); ) {
                float[] r = it.next();
                float t = (now - r[2]) / (r[3] > 0 ? 600f : 420f);
                if (t >= 1f) {
                    it.remove();
                    continue;
                }
                float eased = 1f - (1f - t) * (1f - t);
                paint.setStrokeWidth((r[3] > 0 ? 5f : 3f) * density * (1f - t));
                paint.setColor(TuneParts.alpha(colour, 0.7f * (1f - t)));
                canvas.drawCircle(r[0], r[1], (r[3] > 0 ? 90f : 46f) * density * eased + 10f * density, paint);
            }
            paint.setStyle(Paint.Style.FILL);
            for (java.util.Iterator<float[]> it = sparks.iterator(); it.hasNext(); ) {
                float[] p = it.next();
                float t = (now - p[4]) / 520f;
                if (t >= 1f) {
                    it.remove();
                    continue;
                }
                float secs = (now - p[4]) / 1000f;
                float x = p[0] + p[2] * secs, y = p[1] + p[3] * secs + 220f * density * secs * secs;
                paint.setColor(TuneParts.alpha(colour, 1f - t));
                canvas.drawCircle(x, y, p[5] * (1f - t * 0.5f), paint);
            }
            if (!rings.isEmpty() || !sparks.isEmpty()) postInvalidateOnAnimation();
        }
    }

    private int combo;
    private long comboAt;
    private int earnedHere;
    private TextView comboChip;
    private final Runnable comboFade = () -> {
        if (comboChip != null) comboChip.animate().alpha(0f).setDuration(260).start();
        combo = 0;
    };

    private void tapper() {
        tapState = state.optJSONObject("tap");
        if (tapState == null) tapState = new JSONObject();
        if (tapState.optInt("hold") > 0) holdUntil = android.os.SystemClock.uptimeMillis() + tapState.optInt("hold") * 1000L;
        earnedHere = 0;
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        box.setPadding(dp(18), dp(14), dp(18), dp(22));
        GradientDrawable back = new GradientDrawable();
        back.setColor(card);
        back.setCornerRadius(dp(28));
        box.setBackground(back);
        box.setClipChildren(false);
        final FrameLayout holder = new FrameLayout(activity);
        holder.setClipChildren(false);
        final View glow = new View(activity);
        GradientDrawable halo = new GradientDrawable();
        halo.setShape(GradientDrawable.OVAL);
        halo.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        halo.setGradientRadius(dp(130));
        halo.setColors(new int[]{TuneParts.alpha(primary, 0.32f), 0x00000000});
        glow.setBackground(halo);
        glow.setAlpha(0.45f);
        holder.addView(glow, new FrameLayout.LayoutParams(dp(260), dp(260), Gravity.CENTER));
        final CoinGlyph face = new CoinGlyph(false);
        final ImageView coin = new ImageView(activity);
        coin.setImageDrawable(face);
        coin.setCameraDistance(9000 * getResources().getDisplayMetrics().density);
        holder.addView(coin, new FrameLayout.LayoutParams(dp(150), dp(150), Gravity.CENTER));
        final TapFx fx = new TapFx(activity, primary);
        holder.addView(fx, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        comboChip = GiftSheets.text(activity, "", onTonal, 15, true);
        comboChip.setPadding(dp(12), dp(5), dp(12), dp(5));
        GradientDrawable chip = new GradientDrawable();
        chip.setColor(tonal);
        chip.setCornerRadius(dp(14));
        comboChip.setBackground(chip);
        comboChip.setAlpha(0f);
        FrameLayout.LayoutParams chipAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        chipAt.topMargin = dp(6);
        holder.addView(comboChip, chipAt);
        box.addView(holder, lp(-1, 210, 0, 0, 0, 0));
        tapLeft = GiftSheets.text(activity, "", soft, 15, false);
        tapLeft.setGravity(Gravity.CENTER);
        box.addView(tapLeft, lp(-1, -2, 0, 6, 0, 0));
        tapBar = new View(activity) {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final RectF rect = new RectF();

            @Override
            protected void onDraw(Canvas canvas) {
                float r = getHeight() / 2f;
                rect.set(0, 0, getWidth(), getHeight());
                paint.setColor(TuneParts.alpha(primary, 0.18f));
                canvas.drawRoundRect(rect, r, r, paint);
                rect.set(0, 0, Math.max(getHeight(), getWidth() * tapShare), getHeight());
                paint.setColor(primary);
                canvas.drawRoundRect(rect, r, r, paint);
            }
        };
        box.addView(tapBar, lp(-1, 8, 0, 10, 0, 0));
        body.addView(box, lp(-1, -2, 0, 16, 0, 0));
        LinearLayout rows = new LinearLayout(activity);
        rows.setOrientation(VERTICAL);
        tapToday = GiftSheets.text(activity, "", ink, 15, true);
        tapTotal = GiftSheets.text(activity, "", ink, 15, true);
        rows.addView(statRow(Local.of("Сегодня"), tapToday, 0, 2));
        rows.addView(statRow(Local.of("Тапов"), tapTotal, 1, 2), lp(-1, -2, 0, 2, 0, 0));
        body.addView(rows, lp(-1, -2, 0, 10, 0, 0));
        showTap();
        holder.setOnTouchListener((v, event) -> {
            int action = event.getActionMasked();
            if (action != android.view.MotionEvent.ACTION_DOWN && action != android.view.MotionEvent.ACTION_POINTER_DOWN) return true;
            int finger = event.getActionIndex();
            float ex = event.getX(finger), ey = event.getY(finger);
            float cx = coin.getLeft() + coin.getWidth() / 2f, cy = coin.getTop() + coin.getHeight() / 2f;
            float dx = ex - cx, dy = ey - cy;
            if (dx * dx + dy * dy > (coin.getWidth() * 0.62f) * (coin.getWidth() * 0.62f)) return true;
            if (tapState.optBoolean("locked")) {
                Screen.say(Local.of("На сегодня всё, приходи завтра"));
                return true;
            }
            if (resting()) {
                Screen.say(Local.of("Похоже на автокликер, передохни") + " " + restLeft() + " " + Local.of("сек"));
                return true;
            }
            boolean odd = event.getToolType(finger) != android.view.MotionEvent.TOOL_TYPE_FINGER || event.getDevice() == null
                    || (event.getFlags() & android.view.MotionEvent.FLAG_WINDOW_IS_OBSCURED) != 0
                    || (android.os.Build.VERSION.SDK_INT >= 29 && (event.getFlags() & android.view.MotionEvent.FLAG_WINDOW_IS_PARTIALLY_OBSCURED) != 0);
            tapped(ex, ey, odd);
            int per = Math.max(1, tapState.optInt("per_coin", 10));
            int done = tapState.optInt("taps") + taps.size() + (pending == null ? 0 : pending.length());
            boolean earned = done % per == 0;
            float half = coin.getWidth() / 2f;
            coin.animate().cancel();
            coin.setRotationY(Math.max(-1f, Math.min(1f, dx / half)) * 18f);
            coin.setRotationX(-Math.max(-1f, Math.min(1f, dy / half)) * 18f);
            coin.setScaleX(0.9f);
            coin.setScaleY(0.9f);
            coin.animate().rotationX(0).rotationY(0).scaleX(1f).scaleY(1f).setDuration(240)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(2.6f)).start();
            glow.animate().cancel();
            glow.setAlpha(earned ? 1f : 0.8f);
            glow.animate().alpha(0.45f).setDuration(earned ? 700 : 350).start();
            fx.hit(ex, ey, earned);
            long now = android.os.SystemClock.uptimeMillis();
            combo = now - comboAt < 450 ? combo + 1 : 1;
            comboAt = now;
            tapTimer.removeCallbacks(comboFade);
            tapTimer.postDelayed(comboFade, 700);
            if (combo >= 5) {
                comboChip.setText("×" + combo + " " + Local.of("комбо"));
                comboChip.animate().cancel();
                comboChip.setAlpha(1f);
                comboChip.setScaleX(1.15f);
                comboChip.setScaleY(1.15f);
                comboChip.animate().scaleX(1f).scaleY(1f).setDuration(160).start();
            }
            if (earned) {
                earnedHere++;
                plus(holder, cx + half * 0.55f, cy - half * 1.05f);
                flip(face);
                if (number != null && Coins.balance() >= 0) number.setText(GiftSheets.number(Coins.balance() + earnedHere));
                if (Motion.haptics()) coin.performHapticFeedback(android.view.HapticFeedbackConstants.CONFIRM);
            } else if (Motion.haptics()) coin.performHapticFeedback(android.view.HapticFeedbackConstants.KEYBOARD_TAP);
            showTap();
            return true;
        });
    }

    private void flip(final CoinGlyph face) {
        ValueAnimator spin = ValueAnimator.ofFloat(0f, 1f);
        spin.setDuration(420);
        spin.setInterpolator(new DecelerateInterpolator());
        spin.addUpdateListener(a -> {
            float t = (float) a.getAnimatedValue();
            double angle = t * 2 * Math.PI;
            face.squash((float) Math.abs(Math.cos(angle)));
            face.back(Math.cos(angle) < 0);
        });
        spin.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                face.squash(1f);
                face.back(false);
            }
        });
        spin.start();
    }

    private LinearLayout statRow(String key, TextView value, int index, int count) {
        LinearLayout row = new LinearLayout(activity);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(16), dp(12), dp(16), dp(12));
        row.setMinimumHeight(dp(48));
        row.setBackground(segment(index, count, card));
        row.addView(GiftSheets.text(activity, key, soft, 15, false), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(value);
        return row;
    }

    private boolean resting() {
        return holdUntil > android.os.SystemClock.uptimeMillis();
    }

    private long restLeft() {
        return Math.max(1, (holdUntil - android.os.SystemClock.uptimeMillis() + 999) / 1000);
    }

    private void tapped(float ex, float ey, boolean odd) {
        long now = android.os.SystemClock.uptimeMillis();
        if (taps.isEmpty()) tapStart = now;
        if (lastTap > 0) {
            lastGaps[gapCount % lastGaps.length] = now - lastTap;
            gapCount++;
        }
        lastTap = now;
        if (gapCount >= lastGaps.length) {
            double mean = 0, spread = 0;
            for (long g : lastGaps) mean += g;
            mean /= lastGaps.length;
            for (long g : lastGaps) spread += (g - mean) * (g - mean);
            spread = Math.sqrt(spread / lastGaps.length);
            if (mean > 0 && spread / mean < 0.03) suspicious = true;
        }
        try {
            JSONObject one = new JSONObject().put("t", now - tapStart)
                    .put("x", Math.round(ex / getResources().getDisplayMetrics().density))
                    .put("y", Math.round(ey / getResources().getDisplayMetrics().density));
            if (odd || suspicious) one.put("f", 1);
            taps.add(one);
        } catch (Throwable ignored) {
        }
        if (taps.size() >= 60) sendTaps();
        else {
            tapTimer.removeCallbacksAndMessages(null);
            tapTimer.postDelayed(this::sendTaps, 3500);
        }
    }

    private JSONArray pending;

    private void sendTaps() {
        if (sending || (taps.isEmpty() && pending == null)) return;
        sending = true;
        final JSONArray batch;
        if (pending != null) batch = pending;
        else {
            batch = new JSONArray();
            int most = Math.min(60, taps.size());
            for (int i = 0; i < most; i++) batch.put(taps.get(i));
            taps.subList(0, most).clear();
            if (taps.isEmpty()) suspicious = false;
        }
        pending = batch;
        Coins.tap(batch, (answer, said) -> {
            sending = false;
            if (answer != null || Mine.PROVE.equals(said)) pending = null;
            if (answer != null) {
                JSONObject fresh = answer.optJSONObject("tap");
                if (fresh != null) tapState = fresh;
                int hold = answer.optInt("hold", fresh != null ? fresh.optInt("hold") : 0);
                if (hold > 0) {
                    holdUntil = android.os.SystemClock.uptimeMillis() + hold * 1000L;
                    taps.clear();
                }
                if (answer.optBoolean("rejected")) Screen.say(Local.of("Похоже на автокликер, эти тапы не засчитаны. Передохни") + " " + restLeft() + " " + Local.of("сек"));
                if (answer.has("balance")) earnedHere = 0;
                if (answer.has("balance") && number != null) number.setText(GiftSheets.number(answer.optInt("balance")));
                CoinsScreen.shown();
            }
            if (isAttachedToWindow()) showTap();
            if (pending != null || !taps.isEmpty()) tapTimer.postDelayed(this::sendTaps, 3500);
        });
    }

    private void showTap() {
        if (tapLeft == null || tapState == null) return;
        int per = Math.max(1, tapState.optInt("per_coin", 10));
        int waiting = taps.size() + (pending == null ? 0 : pending.length());
        int done = tapState.optInt("taps") + waiting;
        int most = tapState.optInt("most", 250);
        int got = tapState.optInt("coins");
        boolean locked = tapState.optBoolean("locked");
        int left = per - done % per;
        tapShare = (done % per) / (float) per;
        tapLeft.setText(locked ? Local.of("На сегодня всё, приходи завтра") : resting() ? Local.of("Передохни") + " " + restLeft() + " " + Local.of("сек") : Local.of("ещё") + " "
                + GiftSheets.counted(left, "тап", "тапа", "тапов", "тап", "тапи", "тапів", "tap", "taps") + " " + Local.of("до коина"));
        tapToday.setText(Math.min(most, got + (tapState.optInt("taps") % per + waiting) / per) + " " + Local.of("из") + " " + most);
        tapTotal.setText(String.valueOf(done));
        tapBar.invalidate();
        tapLeft.removeCallbacks(restTick);
        if (resting()) tapLeft.postDelayed(restTick, 1000);
    }

    private void plus(FrameLayout holder, float x, float y) {
        final TextView one = GiftSheets.text(activity, "+1", primary, 30, true);
        one.setShadowLayer(dp(10), 0, dp(2), TuneParts.alpha(primary, 0.6f));
        FrameLayout.LayoutParams at = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        at.leftMargin = Math.round(x);
        at.topMargin = Math.round(Math.max(0, y));
        holder.addView(one, at);
        one.setScaleX(0.4f);
        one.setScaleY(0.4f);
        one.animate().scaleX(1.1f).scaleY(1.1f).translationY(-dp(40)).setDuration(260).withEndAction(() ->
                one.animate().alpha(0f).translationY(-dp(80)).setDuration(500).withEndAction(() -> holder.removeView(one)).start()).start();
    }

    @Override
    protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        tapTimer.removeCallbacksAndMessages(null);
        sendTaps();
    }

}
