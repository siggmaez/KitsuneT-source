package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.RadioGroup;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/**
 * The owner's half of the admin panel that is about coins and gifts: give either to an account by
 * its username, and make promo codes for coins, badges and gifts. The server checks that the
 * request carries the key of the owner's own account; the app holds no password of any kind.
 */
final class AdminShop {
    private AdminShop() {}

    private interface Answer {
        void got(JSONObject said);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    // ------------------------------------------------------------- the entries in the panel

    static void entries(final Activity activity, Panel panel) {
        panel.section("Коины и подарки");
        panel.item("flare", "Выдать китсу-коины", "По юзернейму; отрицательное число забирает", () -> coins(activity));
        panel.item("star", "Выдать подарок", "Любой подарок любому аккаунту", () -> withGifts(activity, () -> give(activity)));
        panel.item("redeem", "Создать промокод", "На коины, значки и подарки", () -> withGifts(activity, () -> make(activity)));
        panel.item("article", "Мои промокоды", "Сколько раз использованы, выключить", () -> list(activity));
    }

    // ------------------------------------------------------------- coins

    private static void coins(final Activity activity) {
        final Panel panel = panel(activity, "Выдать китсу-коины");
        final EditText name = panel.field("Юзернейм, например @name");
        final EditText amount = panel.field("Сколько коинов (минус — забрать)");
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        panel.primaryKeepOpen("Выдать", () -> {
            String who = Proof.clean(name.getText().toString());
            int delta = number(amount);
            if (who.length() == 0 || delta == 0) {
                Screen.say("Укажите юзернейм и количество");
                return;
            }
            send("/admin/coins/adjust", json("name", who, "delta", delta),
                    said -> Screen.say("Готово. У @" + who + " теперь " + said.optInt("balance")));
        });
        panel.quiet(Text.CLOSE, null).show();
    }

    // ------------------------------------------------------------- gifts

    private static void give(final Activity activity) {
        final Panel panel = panel(activity, "Выдать подарок");
        final EditText name = panel.field("Юзернейм, например @name");
        final EditText caption = panel.field("Подпись (необязательно)");
        final RadioGroup choice = new RadioGroup(activity);
        for (int i = 0; i < giftIds.size(); i++) {
            RadioButton one = new RadioButton(activity);
            one.setId(i + 1);
            one.setText(giftNames.get(i));
            one.setTextColor(Skin.remembered(activity).text);
            choice.addView(one);
        }
        panel.view(choice);
        panel.primaryKeepOpen("Выдать", () -> {
            String who = Proof.clean(name.getText().toString());
            int at = choice.getCheckedRadioButtonId() - 1;
            if (who.length() == 0 || at < 0) {
                Screen.say("Укажите юзернейм и выберите подарок");
                return;
            }
            send("/admin/present/give", json("name", who, "kind", giftIds.get(at), "caption", caption.getText().toString()),
                    said -> Screen.say("Подарок выдан @" + who));
        });
        panel.quiet(Text.CLOSE, null).show();
    }

    // ------------------------------------------------------------- promo codes

    private static void make(final Activity activity) {
        final Panel panel = panel(activity, "Создать промокод");
        final EditText word = panel.field("Своё слово, например KITSUNE2 (пусто — случайный код)");
        final EditText coins = digits(panel, "Китсу-коины (0 — без коинов)");
        final EditText uses = digits(panel, "Сколько человек могут ввести (0 — без лимита, по умолчанию 1)");
        final EditText count = digits(panel, "Сколько разных кодов (по умолчанию 1)");
        LinearLayout column = FoxScreen.column(activity);
        int muted = Skin.remembered(activity).muted();
        column.addView(FoxScreen.text(activity, "Значки", 14, muted));
        final List<CheckBox> badges = new ArrayList<CheckBox>();
        for (FoxBadge badge : FoxBadge.CATALOG) badges.add(tick(activity, column, badge.title, badge.id));
        column.addView(FoxScreen.text(activity, "Подарки", 14, muted));
        final List<CheckBox> gifts = new ArrayList<CheckBox>();
        for (int i = 0; i < giftIds.size(); i++) gifts.add(tick(activity, column, giftNames.get(i), giftIds.get(i)));
        panel.view(column);
        panel.primaryKeepOpen("Создать", () -> {
            JSONObject order = json("coins", Math.max(0, number(coins)),
                    "uses", uses.getText().length() == 0 ? 1 : number(uses),
                    "count", count.getText().length() == 0 ? 1 : number(count),
                    "badges", ticked(badges), "presents", ticked(gifts));
            // one chosen word is one code; the server ignores the count then
            String chosen = word.getText().toString().trim();
            if (chosen.length() > 0) {
                if (chosen.replaceAll("[^A-Za-z0-9]", "").length() != chosen.replaceAll("[ -]", "").length()
                        || chosen.replaceAll("[^A-Za-z0-9]", "").length() < 4 || chosen.length() > 24) {
                    Screen.say("Слово: от 4 до 24 латинских букв и цифр");
                    return;
                }
                try {
                    order.put("code", chosen);
                } catch (org.json.JSONException impossible) {
                    return;
                }
            }
            if (order.optInt("coins") == 0 && order.optJSONArray("badges").length() == 0
                    && order.optJSONArray("presents").length() == 0) {
                Screen.say("Выберите, что даёт код");
                return;
            }
            send("/admin/gift/make", order, said -> made(activity, said.optJSONArray("codes")));
        });
        panel.quiet(Text.CLOSE, null).show();
    }

    private static void made(final Activity activity, JSONArray codes) {
        if (codes == null || codes.length() == 0) return;
        StringBuilder all = new StringBuilder();
        for (int i = 0; i < codes.length(); i++) all.append(i == 0 ? "" : "\n").append(codes.optString(i));
        final String text = all.toString();
        final Panel panel = panel(activity, codes.length() == 1 ? "Промокод готов" : "Промокоды готовы");
        panel.text(text);
        panel.primaryKeepOpen("Скопировать", () -> copy(activity, text));
        panel.quiet(Text.CLOSE, null).show();
    }

    private static void list(final Activity activity) {
        send("/admin/gift/list", json(), said -> {
            JSONArray codes = said.optJSONArray("codes");
            final Panel panel = panel(activity, "Мои промокоды");
            if (codes == null || codes.length() == 0) panel.text("Пока нет ни одного");
            for (int i = 0; codes != null && i < codes.length(); i++) {
                final JSONObject one = codes.optJSONObject(i);
                final String code = one.optString("code");
                final boolean off = one.optInt("off") != 0;
                List<String> gives = new ArrayList<String>();
                if (one.optInt("coins") > 0) gives.add(one.optInt("coins") + " коинов");
                if (one.optString("badges").length() > 0) gives.add("значки: " + one.optString("badges"));
                if (one.optString("presents").length() > 0) gives.add("подарки: " + one.optString("presents"));
                int most = one.optInt("uses_max");
                panel.item(off ? "block" : "redeem", code,
                        (off ? "выключен · " : "") + one.optInt("uses") + " из " + (most == 0 ? "∞" : String.valueOf(most))
                                + " · " + android.text.TextUtils.join(", ", gives), () -> one(activity, code, off));
            }
            panel.quiet(Text.CLOSE, null).show();
        });
    }

    private static void one(final Activity activity, final String code, final boolean off) {
        panel(activity, code)
                .item("article", "Скопировать", null, () -> copy(activity, code))
                .item(off ? "check" : "block", off ? "Включить" : "Выключить", null,
                        () -> send("/admin/gift/toggle", json("code", code, "off", !off),
                                said -> Screen.say(off ? "Код включён" : "Код выключен")))
                .quiet(Text.CLOSE, null)
                .show();
    }

    // ------------------------------------------------------------- the pieces

    private static final List<String> giftIds = new ArrayList<String>();
    private static final List<String> giftNames = new ArrayList<String>();

    private static void withGifts(final Activity activity, final Runnable then) {
        Net.away("admin: gifts", () -> {
            final byte[] body = Net.bytes(Badges.SERVER + "/presents/kinds");
            MAIN.post(() -> {
                try {
                    JSONArray kinds = new JSONObject(new String(body, "UTF-8")).getJSONArray("kinds");
                    giftIds.clear();
                    giftNames.clear();
                    for (int i = 0; i < kinds.length(); i++) {
                        JSONObject kind = kinds.getJSONObject(i);
                        int left = kind.optInt("left", -1);
                        if (left == 0) continue;
                        giftIds.add(kind.getString("id"));
                        String title = kind.optString("title_ru");
                        giftNames.add((title.length() > 0 ? title : kind.optString("title", kind.getString("id")))
                                + (left > 0 ? " (осталось " + left + ")" : ""));
                    }
                } catch (Throwable error) {
                    Screen.say("Не получилось получить список подарков");
                    return;
                }
                if (!activity.isFinishing()) then.run();
            });
        });
    }

    private static void send(final String path, final JSONObject body, final Answer then) {
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || token == null || token.length() == 0) {
            Screen.say("Сначала подтвердите свой аккаунт: Профиль → Значки");
            return;
        }
        Net.away("admin: " + path, () -> {
            try {
                body.put("owner", uid).put("token", token);
            } catch (Throwable ignored) {
                return;
            }
            final Net.Said answer = Net.talk(Badges.SERVER + path, body.toString());
            MAIN.post(() -> {
                JSONObject said = null;
                try {
                    said = new JSONObject(answer.body);
                } catch (Throwable ignored) {
                }
                if (answer.ok() && said != null) {
                    then.got(said);
                    return;
                }
                if (answer.code == 403) Screen.say("Сервер не признал вас владельцем. Подтвердите аккаунт заново.");
                else if (answer.code == 404) Screen.say("Не найдено: проверьте юзернейм");
                else if (answer.code == 409) Screen.say("Такой код уже есть");
                else if (answer.code == 402) Screen.say("У аккаунта нет столько коинов");
                else Screen.say("Не получилось: " + (said == null ? "нет связи с сервером" : said.optString("error")));
            });
        });
    }

    private static Panel panel(Activity activity, String title) {
        return Panel.with(activity, Skin.remembered(activity), title);
    }

    private static EditText digits(Panel panel, String hint) {
        EditText field = panel.field(hint);
        field.setInputType(InputType.TYPE_CLASS_NUMBER);
        return field;
    }

    private static int number(EditText field) {
        try {
            return Integer.parseInt(field.getText().toString().trim());
        } catch (NumberFormatException wrong) {
            return 0;
        }
    }

    private static CheckBox tick(Activity activity, LinearLayout column, String title, String id) {
        CheckBox box = new CheckBox(activity);
        box.setText(title);
        box.setTag(id);
        box.setTextColor(Skin.remembered(activity).text);
        column.addView(box);
        return box;
    }

    private static JSONArray ticked(List<CheckBox> boxes) {
        JSONArray out = new JSONArray();
        for (CheckBox box : boxes) if (box.isChecked()) out.put((String) box.getTag());
        return out;
    }

    private static JSONObject json(Object... pairs) {
        JSONObject out = new JSONObject();
        try {
            for (int i = 0; i + 1 < pairs.length; i += 2) out.put((String) pairs[i], pairs[i + 1]);
        } catch (Throwable ignored) {
        }
        return out;
    }

    private static void copy(Context context, String text) {
        ClipboardManager clipboard = (ClipboardManager) context.getSystemService(Context.CLIPBOARD_SERVICE);
        if (clipboard == null) return;
        clipboard.setPrimaryClip(ClipData.newPlainText("KitsuneT", text));
        Screen.say("Скопировано");
    }
}
