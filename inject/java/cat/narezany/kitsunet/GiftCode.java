package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

final class GiftCode {
    private GiftCode() {}

    interface Done {
        void done(boolean ok, String said);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    static void redeem(final String code, final Done done) {
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || token.length() == 0) {
            done.done(false, Mine.PROVE);
            return;
        }
        Net.away("gift code", () -> {
            boolean ok = false;
            String said;
            try {
                Net.Said answer = Net.talk(Badges.SERVER + "/gift",
                        new JSONObject().put("uid", uid).put("token", token).put("code", code).toString());
                if (answer.ok()) {
                    JSONObject got = new JSONObject(answer.body);
                    Mine.ask(null);
                    StringBuilder list = new StringBuilder();
                    JSONArray badges = got.optJSONArray("badges");
                    JSONArray frames = got.optJSONArray("frames");
                    JSONArray perks = got.optJSONArray("perks");
                    JSONArray presents = got.optJSONArray("presents");
                    JSONArray fonts = got.optJSONArray("fonts");
                    int coins = got.optInt("coins");
                    if (coins > 0) list.append("\n• ").append(GiftSheets.coinsCount(coins));
                    for (int i = 0; fonts != null && i < fonts.length(); i++)
                        list.append("\n• ").append(Local.of("шрифт ника")).append(" «").append(fonts.optJSONObject(i).optString("title")).append("»");
                    for (int i = 0; presents != null && i < presents.length(); i++)
                        list.append("\n• ").append(Local.of("подарок")).append(" «").append(presents.optJSONObject(i).optString("title")).append("»");
                    for (int i = 0; perks != null && i < perks.length(); i++)
                        list.append("\n• ").append(Local.of("доступ к градиенту ника"));
                    for (int i = 0; badges != null && i < badges.length(); i++)
                        list.append("\n• ").append(Local.of("значок")).append(" «").append(badges.optJSONObject(i).optString("title")).append("»");
                    for (int i = 0; frames != null && i < frames.length(); i++)
                        list.append("\n• ").append(Local.of("рамка")).append(" «").append(frames.optJSONObject(i).optString("title")).append("»");
                    said = Local.of("Код активирован! Ты получил:") + list;
                    ok = true;
                } else if (answer.code == 403) {
                    Proof.lost();
                    said = Mine.PROVE;
                } else if (answer.code == 404) {
                    said = Local.of("Такого кода нет. Проверь, что ввёл его правильно.");
                } else if (answer.code == 409 && answer.body != null && answer.body.contains("already have")) {
                    said = Local.of("У тебя уже есть всё, что даёт этот код.");
                } else if (answer.code == 409) {
                    said = Local.of("Ты уже активировал этот код.");
                } else if (answer.code == 410) {
                    said = Local.of("У этого кода закончились активации.");
                } else if (answer.code == 429) {
                    said = Local.of("Слишком много неверных кодов. Попробуй через 10 минут.");
                } else {
                    said = Local.of("Не получилось связаться с сервером. Попробуй ещё раз.");
                }
            } catch (Throwable error) {
                Diary.note("gift code: " + error);
                said = Local.of("Не получилось связаться с сервером. Попробуй ещё раз.");
            }
            final boolean result = ok;
            final String text = said;
            MAIN.post(() -> done.done(result, text));
        });
    }

    static void supporterChat(final Activity a) {
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || token.length() == 0 || !Proof.proved()) {
            Screen.say(Local.of("Сначала подтверди аккаунт: настройки KitsuneT, Профиль, Значки."));
            return;
        }
        Screen.say(Local.of("Готовлю твою ссылку..."));
        Net.away("supporter chat", () -> {
            String link = null;
            String trouble = Local.of("Не получилось получить ссылку. Попробуй позже.");
            try {
                Net.Said answer = Net.talk(Badges.SERVER + "/supporter/invite",
                        new JSONObject().put("uid", uid).put("token", token).toString());
                if (answer.ok()) link = new JSONObject(answer.body).optString("link", null);
                else if (answer.code == 403 && answer.body != null && answer.body.contains("supporters"))
                    trouble = Local.of("Чат только для тех, у кого есть значок саппортера.");
                else if (answer.code == 403)
                    trouble = Local.of("Сначала подтверди аккаунт: настройки KitsuneT, Профиль, Значки.");
            } catch (Throwable error) {
                Diary.note("supporter chat: " + error);
            }
            final String open = link;
            final String why = trouble;
            MAIN.post(() -> {
                if (open == null || open.length() == 0) {
                    Screen.say(why);
                    return;
                }
                try {
                    a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(open)));
                } catch (Throwable error) {
                    Screen.say(why);
                }
            });
        });
    }
}
