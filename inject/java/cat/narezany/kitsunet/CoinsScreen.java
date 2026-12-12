package cat.narezany.kitsunet;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

final class CoinsScreen extends Dialog {
    private final Activity activity;
    private final boolean dark;
    private final int ground, ink, soft, primary, onPrimary, surface, tonal, onTonal;
    private LinearLayout column;
    private final Map<String, String> questTitles = new HashMap<>();

    private static final java.util.List<WeakReference<TextView>> numbers = new java.util.ArrayList<>();

    static View button(final Activity activity, int ink, int size) {
        LinearLayout box = new LinearLayout(activity);
        box.setGravity(Gravity.CENTER);
        int pad = Math.round(size * 0.22f);
        box.setPadding(pad, 0, pad, 0);
        ImageView glyph = new ImageView(activity);
        glyph.setImageDrawable(new CoinGlyph());
        int icon = Math.round(size * 0.56f);
        box.addView(glyph, new LinearLayout.LayoutParams(icon, icon));
        TextView number = TuneViews.text(activity, Coins.balance() >= 0 ? String.valueOf(Coins.balance()) : "", ink, 15, true);
        LinearLayout.LayoutParams numberAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        numberAt.leftMargin = Math.round(size * 0.12f);
        box.addView(number, numberAt);
        number.setVisibility(Coins.balance() >= 0 ? View.VISIBLE : View.GONE);
        synchronized (numbers) {
            numbers.add(new WeakReference<>(number));
        }
        box.setMinimumWidth(size);
        box.setMinimumHeight(size);
        box.setContentDescription(Local.of("Китсу-коины"));
        box.setTag("coins");
        box.setOnClickListener(v -> {
            if (activity instanceof SettingsActivity) ((SettingsActivity) activity).openCoins();
            else open(activity);
        });
        Motion.press(box);
        if (Coins.balance() < 0 && Mine.token().length() > 0) Coins.state((state, trouble) -> shown());
        return box;
    }

    static void shown() {
        int balance = Coins.balance();
        synchronized (numbers) {
            java.util.Iterator<WeakReference<TextView>> it = numbers.iterator();
            while (it.hasNext()) {
                TextView number = it.next().get();
                if (number == null) {
                    it.remove();
                    continue;
                }
                number.setText(balance >= 0 ? String.valueOf(balance) : "");
                number.setVisibility(balance >= 0 ? View.VISIBLE : View.GONE);
            }
        }
    }

    static void open(Activity activity) {
        try {
            new CoinsScreen(activity).show();
        } catch (Throwable error) {
            Diary.note("coins screen: " + error);
        }
    }

    private CoinsScreen(Activity activity) {
        super(activity, android.R.style.Theme_Translucent_NoTitleBar);
        this.activity = activity;
        Skin skin = Skin.remembered(activity);
        dark = skin.dark();
        ground = dark ? 0xFF121212 : 0xFFFAFAFA;
        ink = dark ? 0xFFF2F2F2 : 0xFF151515;
        soft = dark ? 0xFFA9A9A9 : 0xFF606060;
        primary = Design.m3Primary(skin);
        onPrimary = Design.m3OnPrimary(skin);
        surface = dark ? 0xFF1E1E1F : 0xFFF0F0F2;
        tonal = Design.m3TonalContainer(skin);
        onTonal = Design.m3OnTonalContainer(skin);
    }

    private int dp(float v) {
        return TuneParts.dp(getContext(), v);
    }

    private LinearLayout.LayoutParams lp(int w, int h, int l, int t, int r, int b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w == -1 ? ViewGroup.LayoutParams.MATCH_PARENT : w == -2 ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(w),
                h == -1 ? ViewGroup.LayoutParams.MATCH_PARENT : h == -2 ? ViewGroup.LayoutParams.WRAP_CONTENT : dp(h));
        p.setMargins(dp(l), dp(t), dp(r), dp(b));
        return p;
    }

    @Override
    protected void onCreate(android.os.Bundle saved) {
        super.onCreate(saved);
        Window window = getWindow();
        window.setBackgroundDrawable(new ColorDrawable(ground));
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);
        window.setStatusBarColor(ground);
        window.setNavigationBarColor(ground);
        if (!dark && Build.VERSION.SDK_INT >= 23) window.getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
        WindowManager.LayoutParams params = window.getAttributes();
        params.width = ViewGroup.LayoutParams.MATCH_PARENT;
        params.height = ViewGroup.LayoutParams.MATCH_PARENT;
        window.setAttributes(params);
        ScrollView scroll = new ScrollView(getContext());
        scroll.setVerticalScrollBarEnabled(false);
        column = new LinearLayout(getContext());
        column.setOrientation(LinearLayout.VERTICAL);
        int statusId = getContext().getResources().getIdentifier("status_bar_height", "dimen", "android");
        int navId = getContext().getResources().getIdentifier("navigation_bar_height", "dimen", "android");
        int topInset = statusId == 0 ? dp(24) : getContext().getResources().getDimensionPixelSize(statusId);
        int bottomInset = navId == 0 ? 0 : getContext().getResources().getDimensionPixelSize(navId);
        column.setPadding(dp(16), topInset + dp(8), dp(16), bottomInset + dp(32));
        scroll.addView(column, new ScrollView.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(scroll);
        load();
    }

    private void top() {
        LinearLayout bar = new LinearLayout(getContext());
        bar.setGravity(Gravity.CENTER_VERTICAL);
        TuneParts.Button back = new TuneParts.Button(getContext(), 24);
        back.colours(0, ink);
        back.glyph("arrow_back");
        back.setOnClickListener(v -> dismiss());
        bar.addView(back, lp(48, 48, -8, 0, 4, 0));
        TextView title = TuneViews.text(getContext(), Local.of("Китсу-коины"), ink, 26, true);
        bar.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        column.addView(bar, lp(-1, 64, 0, 0, 0, 8));
    }

    private void load() {
        column.removeAllViews();
        top();
        TuneParts.Spinner spinner = new TuneParts.Spinner(getContext());
        spinner.colour(primary);
        LinearLayout.LayoutParams at = lp(48, 48, 0, 48, 0, 0);
        at.gravity = Gravity.CENTER_HORIZONTAL;
        column.addView(spinner, at);
        Coins.state((state, trouble) -> {
            shown();
            if (!isShowing()) return;
            if (Mine.PROVE.equals(trouble)) {
                ProfileTrack.prove(activity, this::load);
                return;
            }
            column.removeAllViews();
            top();
            if (state == null) {
                note(trouble);
                return;
            }
            fill(state);
        });
    }

    private void note(String words) {
        TextView line = TuneViews.text(getContext(), words, soft, 15, false);
        line.setSingleLine(false);
        line.setGravity(Gravity.CENTER);
        column.addView(line, lp(-1, -2, 8, 24, 8, 24));
    }

    private void fill(JSONObject state) {
        column.addView(new Hero(getContext(), state.optInt("balance")), lp(-1, 132, 0, 4, 0, 8));
        TextView how = TuneViews.text(getContext(), Local.of("Коины дают за задания: смотри видео, ставь лайки, читай комментарии. Задания обновляются каждый день и каждую неделю, за коины покупаются и улучшаются подарки"), soft, 13, false);
        how.setSingleLine(false);
        column.addView(how, lp(-1, -2, 4, 0, 4, 4));
        quests(Local.of("Сегодня"), state.optJSONArray("daily"));
        quests(Local.of("На этой неделе"), state.optJSONArray("weekly"));
        JSONArray sellable = state.optJSONArray("sellable");
        if (sellable != null && sellable.length() > 0) {
            heading(Local.of("Обменять на коины"));
            LinearLayout group = group();
            for (int i = 0; i < sellable.length(); i++) {
                final JSONObject one = sellable.optJSONObject(i);
                if (one == null) continue;
                final String type = one.optString("type"), id = one.optString("id");
                String name;
                if ("badge".equals(type)) {
                    Badges.Badge badge = Badges.byId(id);
                    name = Local.of("Значок") + " «" + (badge == null || badge.title == null ? id : badge.title) + "»";
                } else {
                    Frames.Frame frame = Frames.byId(id);
                    name = Local.of("Рамка") + " «" + (frame == null || frame.title == null ? id : frame.title) + "»";
                }
                final String shown = name;
                row(group, i, sellable.length(), "badge".equals(type) ? "verified" : "account_circle", name, null,
                        "+" + one.optInt("value"), v -> Popup.ask(activity, Local.of("Обменять?"), shown + "\n" + Local.of("Он исчезнет насовсем, вместо него придут коины."),
                                Local.of("Обменять"), () -> Coins.convert(type, id, (answer, trouble) -> {
                                    if (answer != null) load();
                                    else if (Mine.PROVE.equals(trouble)) ProfileTrack.prove(activity, this::load);
                                    else Screen.say(trouble);
                                }), Text.CANCEL, null, null, null));
            }
            column.addView(group, lp(-1, -2, 0, 0, 0, 0));
        }
        JSONArray history = state.optJSONArray("history");
        heading(Local.of("История"));
        if (history == null || history.length() == 0) {
            note(Local.of("Здесь появятся начисления и списания"));
            return;
        }
        LinearLayout group = group();
        java.text.SimpleDateFormat when = new java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault());
        for (int i = 0; i < history.length(); i++) {
            JSONObject one = history.optJSONObject(i);
            if (one == null) continue;
            int delta = one.optInt("delta");
            String reason = one.optString("reason"), note = one.optString("note");
            String title;
            if ("quest".equals(reason)) title = questTitles.containsKey(note) ? questTitles.get(note) : Local.of("Задание");
            else if ("badge".equals(reason)) title = Local.of("Обмен значка");
            else if ("frame".equals(reason)) title = Local.of("Обмен рамки");
            else if ("present".equals(reason)) title = Local.of("Покупка подарка");
            else if ("upgrade".equals(reason)) title = Local.of("Улучшение подарка");
            else if ("gift".equals(reason)) title = note.isEmpty() ? Local.of("Подарок") : note;
            else title = reason;
            row(group, i, history.length(), delta >= 0 ? "add" : "redeem", title, when.format(new java.util.Date(one.optLong("at") * 1000L)),
                    (delta >= 0 ? "+" : "") + delta, null);
        }
        column.addView(group, lp(-1, -2, 0, 0, 0, 0));
    }

    private void heading(String words) {
        column.addView(TuneViews.text(getContext(), words, ink, 20, true), lp(-1, -2, 4, 20, 4, 10));
    }

    private LinearLayout group() {
        LinearLayout group = new LinearLayout(getContext());
        group.setOrientation(LinearLayout.VERTICAL);
        return group;
    }

    private void row(LinearLayout group, int index, int count, String glyph, String title, String sub, String trailing, View.OnClickListener tap) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(12), dp(14), dp(12));
        float big = dp(20), small = dp(4);
        row.setBackground(Expressive.tile(getContext(), surface, TuneParts.alpha(ink, 0.12f), index == 0 ? big : small, index == count - 1 ? big : small, big));
        ImageView icon = new ImageView(getContext());
        icon.setImageDrawable(SettingsGlyph.make(glyph, soft));
        row.addView(icon, lp(22, 22, 0, 0, 14, 0));
        LinearLayout words = new LinearLayout(getContext());
        words.setOrientation(LinearLayout.VERTICAL);
        TextView name = TuneViews.text(getContext(), title, ink, 15, false);
        name.setSingleLine(false);
        words.addView(name);
        if (sub != null) words.addView(TuneViews.text(getContext(), sub, soft, 12, false));
        row.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        if (trailing != null) {
            TextView end = TuneViews.text(getContext(), trailing, trailing.startsWith("-") ? soft : primary, 15, true);
            row.addView(end, lp(-2, -2, 8, 0, 0, 0));
        }
        if (tap != null) {
            row.setOnClickListener(tap);
            Motion.touch(row);
        }
        LinearLayout.LayoutParams at = lp(-1, -2, 0, 0, 0, 0);
        if (index > 0) at.topMargin = dp(2);
        group.addView(row, at);
    }

    private void quests(String heading, JSONArray list) {
        if (list == null || list.length() == 0) return;
        heading(heading);
        LinearLayout group = group();
        for (int i = 0; i < list.length(); i++) {
            JSONObject one = list.optJSONObject(i);
            if (one == null) continue;
            questTitles.put(one.optString("id"), one.optString("title"));
            int goal = Math.max(1, one.optInt("goal")), progress = one.optInt("progress");
            boolean done = one.optBoolean("done");
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.VERTICAL);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            float big = dp(20), small = dp(4);
            GradientDrawable back = new GradientDrawable();
            float top = i == 0 ? big : small, bottom = i == list.length() - 1 ? big : small;
            back.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
            back.setColor(done ? Expressive.mix(surface, primary, 0.16f) : surface);
            row.setBackground(back);
            LinearLayout line = new LinearLayout(getContext());
            line.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = TuneViews.text(getContext(), one.optString("title"), ink, 15, done);
            name.setSingleLine(false);
            line.addView(name, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            TextView reward = TuneViews.text(getContext(), done ? "✓ +" + one.optInt("reward") : "+" + one.optInt("reward"), primary, 15, true);
            line.addView(reward, lp(-2, -2, 8, 0, 0, 0));
            row.addView(line);
            Bar bar = new Bar(getContext(), progress / (float) goal);
            row.addView(bar, lp(-1, 8, 0, 10, 0, 4));
            row.addView(TuneViews.text(getContext(), Math.min(progress, goal) + " / " + goal, soft, 12, false));
            LinearLayout.LayoutParams at = lp(-1, -2, 0, 0, 0, 0);
            if (i > 0) at.topMargin = dp(2);
            group.addView(row, at);
        }
        column.addView(group, lp(-1, -2, 0, 0, 0, 0));
    }

    private final class Bar extends View {
        private final float fraction;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        Bar(Context context, float fraction) {
            super(context);
            this.fraction = Math.max(0f, Math.min(1f, fraction));
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float r = getHeight() / 2f;
            rect.set(0, 0, getWidth(), getHeight());
            paint.setColor(TuneParts.alpha(primary, 0.2f));
            canvas.drawRoundRect(rect, r, r, paint);
            if (fraction > 0) {
                rect.set(0, 0, Math.max(getHeight(), getWidth() * fraction), getHeight());
                paint.setColor(primary);
                canvas.drawRoundRect(rect, r, r, paint);
            }
        }
    }

    private final class Hero extends FrameLayout {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF rect = new RectF();

        Hero(Context context, int balance) {
            super(context);
            setWillNotDraw(false);
            ImageView coin = new ImageView(context);
            coin.setImageDrawable(SettingsGlyph.make("toll", onPrimary));
            FrameLayout.LayoutParams coinAt = new FrameLayout.LayoutParams(dp(56), dp(56), Gravity.LEFT | Gravity.CENTER_VERTICAL);
            coinAt.leftMargin = dp(24);
            addView(coin, coinAt);
            LinearLayout words = new LinearLayout(context);
            words.setOrientation(LinearLayout.VERTICAL);
            TextView number = TuneViews.text(context, String.valueOf(balance), onPrimary, 40, true);
            words.addView(number);
            words.addView(TuneViews.text(context, Local.of("китсу-коинов"), TuneParts.alpha(onPrimary, 0.8f), 15, false));
            FrameLayout.LayoutParams wordsAt = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.LEFT | Gravity.CENTER_VERTICAL);
            wordsAt.leftMargin = dp(96);
            addView(words, wordsAt);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            rect.set(0, 0, getWidth(), getHeight());
            paint.setShader(new LinearGradient(0, 0, getWidth(), getHeight(), primary, Expressive.mix(primary, 0xFF000000, 0.3f), Shader.TileMode.CLAMP));
            canvas.drawRoundRect(rect, dp(28), dp(28), paint);
        }
    }
}
