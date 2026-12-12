package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

final class GiftMarket {
    private GiftMarket() {}

    interface Pick {
        void pick(int index);
    }

    static final class Filters {
        String kind, backdrop, pattern, sort = "cheap", to;
    }

    private static final String[] SORT_IDS = {"cheap", "dear", "new", "number"};

    private static String sortName(String id) {
        switch (id == null ? "cheap" : id) {
            case "dear":
                return Local.of("Дороже");
            case "new":
                return Local.of("Новые");
            case "number":
                return Local.of("По номеру");
            default:
                return Local.of("Дешевле");
        }
    }

    private static int dp(Context c, float v) {
        return GiftSheets.dp(c, v);
    }

    private static LinearLayout.LayoutParams lp(Context c, int w, int h, int l, int t, int r, int b) {
        return GiftSheets.lp(c, w, h, l, t, r, b);
    }

    static LinearLayout tabs(Context c, GiftSheets.Colours k, String[] labels, String[] glyphs, int chosen, Pick pick) {
        LinearLayout bar = new LinearLayout(c);
        bar.setPadding(dp(c, 4), dp(c, 4), dp(c, 4), dp(c, 4));
        GradientDrawable back = new GradientDrawable();
        back.setColor(k.surface);
        back.setCornerRadius(dp(c, 24));
        bar.setBackground(back);
        for (int i = 0; i < labels.length; i++) {
            final int index = i;
            boolean on = i == chosen;
            LinearLayout one = new LinearLayout(c);
            one.setGravity(Gravity.CENTER);
            one.setPadding(0, dp(c, 9), 0, dp(c, 9));
            if (on) {
                GradientDrawable shape = new GradientDrawable();
                shape.setColor(k.tonal);
                shape.setCornerRadius(dp(c, 20));
                one.setBackground(shape);
            }
            int ink = on ? k.onTonal : k.soft;
            ImageView icon = new ImageView(c);
            icon.setImageDrawable(SettingsGlyph.make(glyphs[i], ink));
            one.addView(icon, lp(c, 20, 20, 0, 0, 6, 0));
            one.addView(GiftSheets.text(c, labels[i], ink, 14, true));
            one.setOnClickListener(v -> {
                if (index != chosen) pick.pick(index);
            });
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) at.leftMargin = dp(c, 4);
            bar.addView(one, at);
        }
        return bar;
    }

    private static LinearLayout chip(Context c, GiftSheets.Colours k, String words, boolean on, String leading, View.OnClickListener tap) {
        LinearLayout chip = new LinearLayout(c);
        chip.setGravity(Gravity.CENTER_VERTICAL);
        chip.setPadding(dp(c, leading != null ? 8 : 12), 0, dp(c, 8), 0);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(on ? k.tonal : k.surface);
        shape.setCornerRadius(dp(c, 10));
        chip.setBackground(shape);
        int ink = on ? k.onTonal : k.ink;
        if (leading != null) {
            ImageView icon = new ImageView(c);
            icon.setImageDrawable(SettingsGlyph.make(leading, ink));
            chip.addView(icon, lp(c, 18, 18, 0, 0, 4, 0));
        }
        chip.addView(GiftSheets.text(c, words, ink, 13, true));
        if (leading == null) {
            ImageView more = new ImageView(c);
            more.setImageDrawable(SettingsGlyph.make("expand_more", on ? k.onTonal : k.soft));
            chip.addView(more, lp(c, 18, 18, 4, 0, 0, 0));
        }
        chip.setOnClickListener(tap);
        Motion.touch(chip);
        return chip;
    }

    static final class Option {
        final String label, value, glyph;
        final int top, bottom;

        Option(String label, String value, String glyph, int top, int bottom) {
            this.label = label;
            this.value = value;
            this.glyph = glyph;
            this.top = top;
            this.bottom = bottom;
        }
    }

    static void picker(Activity activity, String title, List<Option> options, String current, Pick pick) {
        final GiftSheets.Sheet sheet = new GiftSheets.Sheet(activity);
        GiftSheets.Colours k = sheet.colours;
        TextView head = GiftSheets.text(activity, title, k.ink, 22, true);
        head.setGravity(Gravity.CENTER);
        sheet.body.addView(head, lp(activity, -1, -2, 0, 0, 0, 14));
        LinearLayout group = new LinearLayout(activity);
        group.setOrientation(LinearLayout.VERTICAL);
        for (int i = 0; i < options.size(); i++) {
            final int index = i;
            Option one = options.get(i);
            boolean on = one.value == null ? current == null : one.value.equals(current);
            LinearLayout row = new LinearLayout(activity);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setMinimumHeight(dp(activity, 52));
            row.setPadding(dp(activity, 16), dp(activity, 8), dp(activity, 16), dp(activity, 8));
            GradientDrawable back = new GradientDrawable();
            float big = dp(activity, 20), small = dp(activity, 4);
            float top = i == 0 ? big : small, bottom = i == options.size() - 1 ? big : small;
            back.setCornerRadii(new float[]{top, top, top, top, bottom, bottom, bottom, bottom});
            back.setColor(on ? Expressive.mix(k.surface, k.primary, 0.16f) : k.surface);
            row.setBackground(back);
            if (one.top != 0) {
                View swatch = new View(activity);
                GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{one.top, one.bottom});
                shape.setCornerRadius(dp(activity, 6));
                swatch.setBackground(shape);
                row.addView(swatch, lp(activity, 20, 20, 0, 0, 12, 0));
            } else if (one.glyph != null) {
                ImageView icon = new ImageView(activity);
                icon.setImageDrawable(SettingsGlyph.make(one.glyph, k.primary));
                row.addView(icon, lp(activity, 20, 20, 0, 0, 12, 0));
            }
            row.addView(GiftSheets.text(activity, one.label, k.ink, 15, on), new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            if (on) {
                ImageView check = new ImageView(activity);
                check.setImageDrawable(SettingsGlyph.make("check", k.primary));
                row.addView(check, lp(activity, 20, 20, 8, 0, 0, 0));
            }
            row.setOnClickListener(v -> {
                sheet.close();
                pick.pick(index);
            });
            group.addView(row, lp(activity, -1, -2, 0, i == 0 ? 0 : 2, 0, 0));
        }
        sheet.body.addView(group);
        sheet.show();
    }

    static void fillMarket(final Activity activity, final GiftSheets.Sheet sheet, final LinearLayout content, final Filters filters, final GiftSheets.Bought then) {
        final GiftSheets.Colours k = sheet.colours;
        content.removeAllViews();
        HorizontalScrollView scroll = new HorizontalScrollView(activity);
        scroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(activity);
        Presents.Kind kind = filters.kind == null ? null : Presents.kind(filters.kind);
        Presents.Look backdrop = Presents.backdrop(filters.backdrop), pattern = Presents.pattern(filters.pattern);
        Runnable again = () -> fillMarket(activity, sheet, content, filters, then);
        chips.addView(chip(activity, k, kind != null ? kind.title : Local.of("Все подарки"), kind != null, null, v -> {
            List<Option> options = new ArrayList<>();
            options.add(new Option(Local.of("Все подарки"), null, "redeem", 0, 0));
            for (Presents.Kind one : Presents.catalogue()) if (one.collectible) options.add(new Option(one.title, one.id, "redeem", 0, 0));
            picker(activity, Local.of("Подарок"), options, filters.kind, i -> {
                filters.kind = options.get(i).value;
                again.run();
            });
        }), lp(activity, -2, 32, 0, 0, 6, 0));
        chips.addView(chip(activity, k, backdrop != null ? backdrop.name : Local.of("Фон"), backdrop != null, null, v -> {
            List<Option> options = new ArrayList<>();
            options.add(new Option(Local.of("Любой фон"), null, "wallpaper", 0, 0));
            for (Presents.Look one : Presents.backdrops()) options.add(new Option(one.name + " · " + GiftSheets.percent(one.chance), one.id, null, one.top, one.bottom));
            picker(activity, Local.of("Фон"), options, filters.backdrop, i -> {
                filters.backdrop = options.get(i).value;
                again.run();
            });
        }), lp(activity, -2, 32, 0, 0, 6, 0));
        chips.addView(chip(activity, k, pattern != null ? pattern.name : Local.of("Узор"), pattern != null, null, v -> {
            List<Option> options = new ArrayList<>();
            options.add(new Option(Local.of("Любой узор"), null, "palette", 0, 0));
            for (Presents.Look one : Presents.patterns()) options.add(new Option(one.name + " · " + GiftSheets.percent(one.chance), one.id, one.id, 0, 0));
            picker(activity, Local.of("Узор"), options, filters.pattern, i -> {
                filters.pattern = options.get(i).value;
                again.run();
            });
        }), lp(activity, -2, 32, 0, 0, 6, 0));
        chips.addView(chip(activity, k, sortName(filters.sort), false, "swap_vert", v -> {
            List<Option> options = new ArrayList<>();
            for (String id : SORT_IDS) options.add(new Option(sortName(id), id, "swap_vert", 0, 0));
            picker(activity, Local.of("Сортировка"), options, filters.sort, i -> {
                filters.sort = options.get(i).value;
                again.run();
            });
        }), lp(activity, -2, 32, 0, 0, 0, 0));
        scroll.addView(chips);
        content.addView(scroll, lp(activity, -1, -2, 0, 0, 0, 12));
        TuneParts.Spinner spinner = new TuneParts.Spinner(activity);
        spinner.colour(k.primary);
        LinearLayout.LayoutParams spinAt = lp(activity, 44, 44, 0, 24, 0, 24);
        spinAt.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(spinner, spinAt);
        Presents.market(filters.kind, filters.backdrop, filters.pattern, filters.sort, (market, trouble) -> {
            content.removeView(spinner);
            if (market == null) {
                note(activity, content, k, trouble);
                return;
            }
            if (market.count == 0) {
                note(activity, content, k, Local.of("На маркете пока ничего нет. Улучши подарок и выставь его первым"));
                return;
            }
            LinearLayout floor = new LinearLayout(activity);
            floor.setGravity(Gravity.CENTER_VERTICAL);
            floor.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(k.surface);
            shape.setCornerRadius(dp(activity, 16));
            floor.setBackground(shape);
            ImageView down = new ImageView(activity);
            down.setImageDrawable(SettingsGlyph.make("trending_down", k.primary));
            floor.addView(down, lp(activity, 20, 20, 0, 0, 8, 0));
            floor.addView(GiftSheets.text(activity, Local.of("Дешевле всего"), k.soft, 13, false));
            floor.addView(GiftSheets.coin(activity, 15), lp(activity, 15, 15, 6, 0, 3, 0));
            floor.addView(GiftSheets.text(activity, GiftSheets.number(market.floor), k.ink, 13, true));
            floor.addView(GiftSheets.text(activity, "  ·  " + Local.of("на продаже") + " ", k.soft, 13, false));
            floor.addView(GiftSheets.text(activity, String.valueOf(market.count), k.ink, 13, true));
            content.addView(floor, lp(activity, -1, -2, 0, 0, 0, 12));
            grid(activity, content, k, market.items, one -> {
                String me = Account.id();
                boolean mine = me != null && me.equals(one.seller);
                if (filters.to != null && !mine && !filters.to.equals(one.seller)) {
                    sheet.close();
                    giftFromMarket(activity, one, filters.to, then);
                    return;
                }
                GiftSheets.details(activity, one, mine, () -> {
                    fillMarket(activity, sheet, content, filters, then);
                    if (then != null) then.bought();
                });
            }, true);
        });
    }

    interface Tap {
        void tap(Presents.One one);
    }

    static void grid(Activity activity, LinearLayout content, GiftSheets.Colours k, List<Presents.One> items, Tap tap, boolean prices) {
        LinearLayout row = null;
        for (int i = 0; i < items.size(); i++) {
            if (i % 3 == 0) {
                row = new LinearLayout(activity);
                content.addView(row, lp(activity, -1, -2, 0, 0, 0, 8));
            }
            final Presents.One one = items.get(i);
            Presents.Kind kind = Presents.kind(one.kind);
            LinearLayout tile = new LinearLayout(activity);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(dp(activity, 8), dp(activity, 10), dp(activity, 8), dp(activity, 10));
            tile.setBackground(new PresentsTab.Art(one, kind, k.surface, k.primary, false));
            ImageView picture = new ImageView(activity);
            picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if (kind != null && kind.picture() != null) Covers.into(picture, kind.picture());
            else picture.setImageDrawable(SettingsGlyph.make("redeem_fill", k.primary));
            tile.addView(picture, lp(activity, 72, 72, 0, 0, 0, 0));
            int text = one.upgraded() ? 0xFFFFFFFF : k.ink;
            TextView name = GiftSheets.text(activity, kind == null ? one.kind : kind.title, text, 13, true);
            name.setGravity(Gravity.CENTER);
            name.setSingleLine(false);
            name.setLines(2);
            tile.addView(name, lp(activity, -1, -2, 0, 4, 0, 0));
            TextView number = GiftSheets.text(activity, one.collectible() ? "№" + one.shown() : "", one.upgraded() ? 0xCCFFFFFF : k.soft, 11, false);
            number.setGravity(Gravity.CENTER);
            tile.addView(number, lp(activity, -1, -2, 0, 0, 0, 0));
            if (prices && one.sale > 0) tile.addView(GiftSheets.price(activity, one.sale, k.primary, k.onPrimary, 13, 16), lp(activity, -2, -2, 0, 8, 0, 0));
            tile.setOnClickListener(v -> tap.tap(one));
            Motion.touch(tile);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            at.leftMargin = i % 3 == 0 ? 0 : dp(activity, 4);
            at.rightMargin = i % 3 == 2 ? 0 : dp(activity, 4);
            row.addView(tile, at);
        }
        if (row != null) for (int i = 0; i < (3 - items.size() % 3) % 3; i++) row.addView(new View(activity), new LinearLayout.LayoutParams(0, 1, 1f));
    }

    static void note(Context c, LinearLayout content, GiftSheets.Colours k, String words) {
        TextView line = GiftSheets.text(c, words == null ? "" : words, k.soft, 15, false);
        line.setSingleLine(false);
        line.setGravity(Gravity.CENTER);
        content.addView(line, lp(c, -1, -2, 16, 24, 16, 24));
    }

    static void fillMine(final Activity activity, final GiftSheets.Sheet sheet, final LinearLayout content, final String to, final GiftSheets.Bought then) {
        final GiftSheets.Colours k = sheet.colours;
        content.removeAllViews();
        TuneParts.Spinner spinner = new TuneParts.Spinner(activity);
        spinner.colour(k.primary);
        LinearLayout.LayoutParams spinAt = lp(activity, 44, 44, 0, 24, 0, 24);
        spinAt.gravity = Gravity.CENTER_HORIZONTAL;
        content.addView(spinner, spinAt);
        String me = Account.id();
        if (me == null) {
            content.removeView(spinner);
            note(activity, content, k, Local.of("Войди в аккаунт TikTok"));
            return;
        }
        Presents.load(me, true, (list, trouble) -> {
            content.removeView(spinner);
            if (list == null) {
                note(activity, content, k, trouble);
                return;
            }
            List<Presents.One> ready = new ArrayList<>();
            for (Presents.One one : list) if (one.upgraded()) ready.add(one);
            if (ready.isEmpty()) {
                note(activity, content, k, Local.of("Передать можно только улучшенный подарок. Улучши любой из своих, и он появится тут"));
                return;
            }
            TextView hint = GiftSheets.text(activity, Local.of("Выбери свой улучшенный подарок, он сразу уйдёт в этот профиль"), k.soft, 13, false);
            hint.setSingleLine(false);
            hint.setGravity(Gravity.CENTER);
            content.addView(hint, lp(activity, -1, -2, 8, 0, 8, 12));
            grid(activity, content, k, ready, one -> {
                sheet.close();
                give(activity, one, to, then);
            }, false);
        });
    }

    static LinearLayout mini(Context c, GiftSheets.Colours k, Presents.One one, boolean withValue) {
        Presents.Kind kind = Presents.kind(one.kind);
        LinearLayout card = new LinearLayout(c);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(dp(c, 12), dp(c, 12), dp(c, 12), dp(c, 12));
        GradientDrawable back = new GradientDrawable();
        back.setColor(k.surface);
        back.setCornerRadius(dp(c, 22));
        card.setBackground(back);
        FrameLayout art = new FrameLayout(c);
        art.setBackground(new PresentsTab.Art(one, kind, k.surface2, k.primary, false));
        ImageView picture = new ImageView(c);
        picture.setScaleType(ImageView.ScaleType.FIT_CENTER);
        if (kind != null && kind.picture() != null) Covers.into(picture, kind.picture());
        art.addView(picture, new FrameLayout.LayoutParams(dp(c, 52), dp(c, 52), Gravity.CENTER));
        card.addView(art, lp(c, 64, 64, 0, 0, 14, 0));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(GiftSheets.text(c, (kind == null ? one.kind : kind.title) + (one.collectible() ? " №" + one.shown() : ""), k.ink, 16, true));
        StringBuilder sub = new StringBuilder();
        Presents.Look backdrop = Presents.backdrop(one.backdrop), pattern = Presents.pattern(one.pattern);
        if (backdrop != null) sub.append(backdrop.name);
        if (pattern != null) sub.append(sub.length() > 0 ? " · " : "").append(pattern.name);
        if (withValue && one.value > 0) sub.append(sub.length() > 0 ? " · " : "").append("≈ ").append(GiftSheets.number(one.value));
        if (sub.length() > 0) words.addView(GiftSheets.text(c, sub.toString(), k.soft, 13, false), lp(c, -2, -2, 0, 2, 0, 0));
        card.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        return card;
    }

    private static LinearLayout field(Context c, GiftSheets.Colours k, String label, View prefix, EditText input) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(c, 16), dp(c, 10), dp(c, 16), dp(c, 8));
        GradientDrawable back = new GradientDrawable();
        back.setColor(k.surface);
        back.setCornerRadius(dp(c, 18));
        back.setStroke(dp(c, 2), k.primary);
        box.setBackground(back);
        box.addView(GiftSheets.text(c, label, k.primary, 12, true));
        LinearLayout line = new LinearLayout(c);
        line.setGravity(Gravity.CENTER_VERTICAL);
        if (prefix != null) line.addView(prefix);
        input.setBackground(null);
        input.setPadding(dp(c, prefix != null ? 8 : 0), dp(c, 2), 0, dp(c, 2));
        input.setTextColor(k.ink);
        input.setHintTextColor(k.soft);
        Fonts.apply(input);
        line.addView(input, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        box.addView(line);
        box.setOnClickListener(v -> input.requestFocus());
        return box;
    }

    private static TextView title(Context c, GiftSheets.Colours k, String words) {
        TextView title = GiftSheets.text(c, words, k.ink, 22, true);
        title.setGravity(Gravity.CENTER);
        return title;
    }

    private static TextView subtitle(Context c, GiftSheets.Colours k, String words) {
        TextView line = GiftSheets.text(c, words, k.soft, 14, false);
        line.setGravity(Gravity.CENTER);
        line.setSingleLine(false);
        return line;
    }

    private static LinearLayout iconButton(Context c, String words, String glyph, int fill, int ink, View.OnClickListener tap) {
        LinearLayout button = new LinearLayout(c);
        button.setGravity(Gravity.CENTER);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(dp(c, 26));
        button.setBackground(new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(TuneParts.alpha(ink, 0.18f)), shape, null));
        ImageView icon = new ImageView(c);
        icon.setImageDrawable(SettingsGlyph.make(glyph, ink));
        button.addView(icon, lp(c, 22, 22, 0, 0, 8, 0));
        button.addView(GiftSheets.text(c, words, ink, 16, true));
        button.setOnClickListener(tap);
        Motion.touch(button);
        return button;
    }

    private static void scrollTo(Activity activity, View field) {
        field.postDelayed(() -> {
            View up = field;
            while (up.getParent() instanceof View && !(up.getParent() instanceof android.widget.ScrollView)) up = (View) up.getParent();
            if (up.getParent() instanceof android.widget.ScrollView) ((android.widget.ScrollView) up.getParent()).smoothScrollTo(0, field.getBottom() + dp(activity, 200));
        }, 350);
    }

    static void giftFromMarket(final Activity activity, final Presents.One one, final String to, final GiftSheets.Bought changed) {
        final GiftSheets.Sheet sheet = new GiftSheets.Sheet(activity);
        final GiftSheets.Colours k = sheet.colours;
        sheet.body.addView(title(activity, k, Local.of("Подарить с маркета")));
        sheet.body.addView(subtitle(activity, k, Local.of("Подарок сразу уйдёт в этот профиль")), lp(activity, -1, -2, 0, 4, 0, 16));
        sheet.body.addView(mini(activity, k, one, true));
        final boolean[] anon = {false};
        sheet.body.addView(GiftSheets.anonRow(activity, k, anon), lp(activity, -1, -2, 0, 10, 0, 0));
        final boolean[] busy = {false};
        final LinearLayout buy = GiftSheets.coinButton(activity, Local.of("Подарить за"), one.sale, k.primary, k.onPrimary, null);
        buy.setOnClickListener(v -> {
            if (busy[0]) return;
            if (Coins.balance() >= 0 && Coins.balance() < one.sale) {
                Screen.say(Local.of("Не хватает китсу-коинов"));
                return;
            }
            busy[0] = true;
            buy.setAlpha(0.6f);
            Presents.purchase(one, to, anon[0], (answer, trouble) -> {
                busy[0] = false;
                buy.setAlpha(1f);
                if (answer != null) {
                    sheet.close();
                    Screen.say(Local.of("Подарок отправлен"));
                    if (changed != null) changed.bought();
                } else if (Mine.PROVE.equals(trouble)) {
                    sheet.close();
                    ProfileTrack.prove(activity, () -> giftFromMarket(activity, one, to, changed));
                } else Screen.say(trouble);
            });
        });
        sheet.body.addView(buy, lp(activity, -1, 52, 0, 16, 0, 0));
        sheet.show();
    }

    static void sell(final Activity activity, final Presents.One one, final GiftSheets.Bought changed) {
        final GiftSheets.Sheet sheet = new GiftSheets.Sheet(activity);
        final GiftSheets.Colours k = sheet.colours;
        sheet.body.addView(title(activity, k, Local.of("Продать подарок")));
        sheet.body.addView(subtitle(activity, k, Local.of("Его купит любой, у кого хватит коинов")), lp(activity, -1, -2, 0, 4, 0, 16));
        sheet.body.addView(mini(activity, k, one, true));
        final EditText input = new EditText(activity);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(7)});
        input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        input.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        input.setHint("0");
        final int suggested = Math.max(10, one.value > 0 ? one.value : 300);
        input.setText(String.valueOf(suggested));
        LinearLayout box = field(activity, k, Local.of("Цена"), GiftSheets.coin(activity, 24), input);
        sheet.body.addView(box, lp(activity, -1, -2, 0, 14, 0, 0));
        input.setOnFocusChangeListener((v, focused) -> {
            if (focused) scrollTo(activity, v);
        });
        LinearLayout hints = new LinearLayout(activity);
        String[] labels = {Local.of("≈ цена"), "+25%", "+50%", "×2"};
        double[] scale = {1.0, 1.25, 1.5, 2.0};
        for (int i = 0; i < labels.length; i++) {
            final double times = scale[i];
            TextView hint = GiftSheets.text(activity, labels[i], k.ink, 13, true);
            hint.setGravity(Gravity.CENTER);
            hint.setPadding(0, dp(activity, 8), 0, dp(activity, 8));
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(k.surface);
            shape.setCornerRadius(dp(activity, 12));
            hint.setBackground(shape);
            hint.setOnClickListener(v -> {
                input.setText(String.valueOf((int) (Math.round(suggested * times / 10.0) * 10)));
                input.setSelection(input.getText().length());
            });
            Motion.touch(hint);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) at.leftMargin = dp(activity, 6);
            hints.addView(hint, at);
        }
        sheet.body.addView(hints, lp(activity, -1, -2, 0, 10, 0, 0));
        final TextView fee = GiftSheets.text(activity, "", k.ink, 15, false);
        LinearLayout receiveLine = GiftSheets.valueLine(activity);
        receiveLine.addView(GiftSheets.coin(activity, 18));
        final TextView receive = GiftSheets.text(activity, "", k.ink, 15, true);
        receiveLine.addView(receive, lp(activity, -2, -2, 6, 0, 0, 0));
        LinearLayout sum = new LinearLayout(activity);
        sum.setOrientation(LinearLayout.VERTICAL);
        sum.addView(GiftSheets.tableRow(activity, k, Local.of("Комиссия"), fee, 0, 2));
        sum.addView(GiftSheets.tableRow(activity, k, Local.of("Получишь"), receiveLine, 1, 2), lp(activity, -1, -2, 0, 2, 0, 0));
        sheet.body.addView(sum, lp(activity, -1, -2, 0, 12, 0, 0));
        Runnable count = () -> {
            int price = parse(input);
            int cut = (int) (price * 0.05);
            fee.setText("5% · " + GiftSheets.number(cut));
            receive.setText(GiftSheets.number(Math.max(0, price - cut)));
        };
        count.run();
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                count.run();
            }
        });
        final boolean[] busy = {false};
        final LinearLayout[] holder = new LinearLayout[1];
        holder[0] = iconButton(activity, Local.of("Выставить на маркет"), "sell", k.primary, k.onPrimary, v -> {
            int price = parse(input);
            if (price < 10) {
                Screen.say(Local.of("Цена от 10 коинов"));
                return;
            }
            if (busy[0]) return;
            busy[0] = true;
            holder[0].setAlpha(0.6f);
            Presents.sell(one.id, price, (answer, trouble) -> {
                busy[0] = false;
                holder[0].setAlpha(1f);
                if (answer != null) {
                    one.sale = price;
                    sheet.close();
                    Screen.say(Local.of("Подарок выставлен на маркет"));
                    if (changed != null) changed.bought();
                } else if (Mine.PROVE.equals(trouble)) {
                    sheet.close();
                    ProfileTrack.prove(activity, () -> sell(activity, one, changed));
                } else Screen.say(trouble);
            });
        });
        sheet.body.addView(holder[0], lp(activity, -1, 52, 0, 16, 0, 0));
        sheet.body.addView(GiftSheets.button(activity, Local.of("Отмена"), k.surface, k.ink, v -> sheet.close()), lp(activity, -1, 48, 0, 8, 0, 0));
        sheet.show();
    }

    private static int parse(EditText input) {
        try {
            return Integer.parseInt(input.getText().toString().trim());
        } catch (Throwable ignored) {
            return 0;
        }
    }

    static void give(final Activity activity, final Presents.One one, final String toUid, final GiftSheets.Bought changed) {
        final GiftSheets.Sheet sheet = new GiftSheets.Sheet(activity);
        final GiftSheets.Colours k = sheet.colours;
        sheet.body.addView(title(activity, k, Local.of("Передать подарок")));
        sheet.body.addView(subtitle(activity, k, Local.of("Улучшенный подарок можно отдать кому угодно")), lp(activity, -1, -2, 0, 4, 0, 16));
        sheet.body.addView(mini(activity, k, one, false));
        final String[] target = {toUid};
        final LinearLayout person = new LinearLayout(activity);
        person.setGravity(Gravity.CENTER_VERTICAL);
        person.setPadding(dp(activity, 14), dp(activity, 10), dp(activity, 14), dp(activity, 10));
        GradientDrawable personBack = new GradientDrawable();
        personBack.setColor(k.tonal);
        personBack.setCornerRadius(dp(activity, 20));
        person.setBackground(personBack);
        person.setVisibility(View.GONE);
        final TextView status = GiftSheets.text(activity, "", k.soft, 13, false);
        status.setGravity(Gravity.CENTER);
        status.setVisibility(View.GONE);
        final LinearLayout[] send = new LinearLayout[1];
        if (toUid == null) {
            final EditText input = new EditText(activity);
            input.setSingleLine(true);
            input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
            input.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
            input.setHint(Local.of("ник"));
            TextView at = GiftSheets.text(activity, "@", k.soft, 18, false);
            LinearLayout box = field(activity, k, Local.of("Ник в TikTok"), at, input);
            sheet.body.addView(box, lp(activity, -1, -2, 0, 14, 0, 0));
            input.setOnFocusChangeListener((v, focused) -> {
                if (focused) scrollTo(activity, v);
            });
            final Handler wait = new Handler(Looper.getMainLooper());
            final Runnable[] pending = new Runnable[1];
            input.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    target[0] = null;
                    person.setVisibility(View.GONE);
                    if (send[0] != null) send[0].setAlpha(0.5f);
                    if (pending[0] != null) wait.removeCallbacks(pending[0]);
                    final String name = s.toString().trim().replace("@", "");
                    if (name.length() < 2) {
                        status.setVisibility(View.GONE);
                        return;
                    }
                    status.setText(Local.of("Ищу…"));
                    status.setVisibility(View.VISIBLE);
                    pending[0] = () -> Presents.who(name, (found, trouble) -> {
                        if (!name.equals(input.getText().toString().trim().replace("@", ""))) return;
                        if (found == null) {
                            status.setText(trouble);
                            return;
                        }
                        String me = Account.id();
                        if (me != null && me.equals(found.uid)) {
                            status.setText(Local.of("Это твой аккаунт"));
                            return;
                        }
                        status.setVisibility(View.GONE);
                        target[0] = found.uid;
                        showPerson(activity, k, person, found.nickname, found.username, found.avatar);
                        if (send[0] != null) send[0].setAlpha(1f);
                    });
                    wait.postDelayed(pending[0], 700);
                }
            });
        } else showPerson(activity, k, person, Local.of("Этот профиль"), null, null);
        sheet.body.addView(person, lp(activity, -1, -2, 0, 10, 0, 0));
        sheet.body.addView(status, lp(activity, -1, -2, 0, 10, 0, 0));
        final boolean[] anon = {false};
        sheet.body.addView(GiftSheets.anonRow(activity, k, anon), lp(activity, -1, -2, 0, 10, 0, 0));
        final boolean[] busy = {false};
        send[0] = iconButton(activity, Local.of("Передать"), "send", k.primary, k.onPrimary, v -> {
            if (target[0] == null || busy[0]) return;
            busy[0] = true;
            send[0].setAlpha(0.6f);
            Presents.give(one.id, target[0], anon[0], (ok, trouble) -> {
                busy[0] = false;
                send[0].setAlpha(1f);
                if (ok) {
                    sheet.close();
                    Screen.say(Local.of("Подарок передан"));
                    if (changed != null) changed.bought();
                } else if (Mine.PROVE.equals(trouble)) {
                    sheet.close();
                    ProfileTrack.prove(activity, () -> give(activity, one, toUid, changed));
                } else Screen.say(trouble);
            });
        });
        if (toUid == null) send[0].setAlpha(0.5f);
        sheet.body.addView(send[0], lp(activity, -1, 52, 0, 16, 0, 0));
        sheet.body.addView(GiftSheets.button(activity, Local.of("Отмена"), k.surface, k.ink, v -> sheet.close()), lp(activity, -1, 48, 0, 8, 0, 0));
        TextView note = GiftSheets.text(activity, Local.of("Подарок уйдёт сразу, вернуть его сможет только новый владелец"), k.soft, 13, false);
        note.setSingleLine(false);
        note.setGravity(Gravity.CENTER);
        sheet.body.addView(note, lp(activity, -1, -2, 8, 12, 8, 0));
        sheet.show();
    }

    private static void showPerson(Context c, GiftSheets.Colours k, LinearLayout person, String name, String handle, String avatar) {
        person.removeAllViews();
        ImageView face = TuneViews.cover(c, 40, 20, k.surface2);
        if (avatar != null && !avatar.isEmpty()) Covers.into(face, avatar);
        else face.setImageDrawable(SettingsGlyph.make("account_circle", k.onTonal));
        person.addView(face, lp(c, 40, 40, 0, 0, 12, 0));
        LinearLayout words = new LinearLayout(c);
        words.setOrientation(LinearLayout.VERTICAL);
        words.addView(GiftSheets.text(c, name == null || name.isEmpty() ? (handle == null ? "" : handle) : name, k.onTonal, 15, true));
        if (handle != null && !handle.isEmpty()) words.addView(GiftSheets.text(c, "@" + handle, TuneParts.alpha(k.onTonal, 0.8f), 13, false));
        person.addView(words, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        ImageView check = new ImageView(c);
        check.setImageDrawable(SettingsGlyph.make("check_circle", k.onTonal));
        person.addView(check, lp(c, 22, 22, 8, 0, 0, 0));
        person.setVisibility(View.VISIBLE);
    }

    static LinearLayout actions(final Activity activity, final GiftSheets.Sheet sheet, final Presents.One one, final GiftSheets.Bought changed) {
        final GiftSheets.Colours k = sheet.colours;
        LinearLayout grid = new LinearLayout(activity);
        final boolean collectible = one.collectible();
        int[] which = collectible ? new int[]{0, 1, 2, 3} : new int[]{0};
        String[] allGlyphs = {"push_pin", "badge", "send", "sell", "visibility_off"};
        String[] allWords = {
                one.pinned ? Local.of("Открепить") : Local.of("Закрепить"),
                one.worn ? Local.of("Снять") : Local.of("Носить"),
                Local.of("Передать"),
                one.sale > 0 ? Local.of("С продажи") : Local.of("Продать"),
                one.hidden ? Local.of("Показать") : Local.of("Скрыть")};
        boolean[] allOn = {one.pinned, one.worn, false, one.sale > 0, one.hidden};
        for (int i = 0; i < which.length; i++) {
            final int index = which[i];
            String[] glyphs = allGlyphs, words = allWords;
            boolean[] on = allOn;
            LinearLayout tile = new LinearLayout(activity);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setPadding(0, dp(activity, 10), 0, dp(activity, 9));
            GradientDrawable shape = new GradientDrawable();
            shape.setColor(on[i] ? k.tonal : k.surface);
            shape.setCornerRadius(dp(activity, 18));
            tile.setBackground(shape);
            ImageView icon = new ImageView(activity);
            icon.setImageDrawable(SettingsGlyph.make(glyphs[index], on[index] ? k.onTonal : k.primary));
            tile.addView(icon, lp(activity, 24, 24, 0, 0, 0, 5));
            TextView label = GiftSheets.text(activity, words[index], on[index] ? k.onTonal : k.ink, 12, true);
            label.setGravity(Gravity.CENTER);
            tile.addView(label, lp(activity, -1, -2, 2, 0, 2, 0));
            boolean locked = (index == 2 || (index == 1 && !one.worn) || (index == 3 && one.sale <= 0)) && !one.upgraded();
            if (locked) tile.setAlpha(0.5f);
            tile.setOnClickListener(v -> {
                if (locked) {
                    Screen.say(index == 1 ? Local.of("Носить можно только улучшенный подарок") : Local.of("Сначала улучши подарок"));
                    return;
                }
                act(activity, sheet, one, index, tile, changed);
            });
            Motion.touch(tile);
            LinearLayout.LayoutParams at = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
            if (i > 0) at.leftMargin = dp(activity, 8);
            grid.addView(tile, at);
        }
        return grid;
    }

    private static void act(final Activity activity, final GiftSheets.Sheet sheet, final Presents.One one, int index, final View tile, final GiftSheets.Bought changed) {
        Presents.Got<org.json.JSONObject> after = (answer, trouble) -> {
            tile.setAlpha(1f);
            if (answer != null) {
                sheet.close();
                if (changed != null) changed.bought();
            } else if (Mine.PROVE.equals(trouble)) {
                sheet.close();
                ProfileTrack.prove(activity, () -> GiftSheets.details(activity, one, true, changed));
            } else Screen.say(trouble);
        };
        switch (index) {
            case 0:
                tile.setAlpha(0.6f);
                Presents.pin(one.id, !one.pinned, after);
                break;
            case 1:
                tile.setAlpha(0.6f);
                Presents.wear(one.id, !one.worn, (answer, trouble) -> {
                    if (answer != null) Screen.say(one.worn ? Local.of("Подарок снят") : Local.of("Подарок теперь рядом с ником"));
                    after.got(answer, trouble);
                });
                break;
            case 2:
                sheet.close();
                give(activity, one, null, changed);
                break;
            case 4:
                tile.setAlpha(0.6f);
                Presents.hide(one.id, !one.hidden, (answer, trouble) -> {
                    if (answer != null) Screen.say(one.hidden ? Local.of("Подарок снова виден всем") : Local.of("Подарок скрыт из профиля"));
                    after.got(answer, trouble);
                });
                break;
            default:
                if (one.sale > 0) {
                    tile.setAlpha(0.6f);
                    Presents.sell(one.id, 0, (answer, trouble) -> {
                        if (answer != null) Screen.say(Local.of("Снят с продажи"));
                        after.got(answer, trouble);
                    });
                } else {
                    sheet.close();
                    sell(activity, one, changed);
                }
        }
    }
}
