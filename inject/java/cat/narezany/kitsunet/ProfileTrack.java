package cat.narezany.kitsunet;

import android.app.Activity;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class ProfileTrack {
    private ProfileTrack() {}

    private static final int TAG = 0x7e0c0a10;
    private static final long FRESH = 5 * 60000L;

    private static final class Held {
        final String music, name;
        final long at;
        Tune tune;

        Held(String music, String name) {
            this.music = music;
            this.name = name;
            at = System.currentTimeMillis();
        }
    }

    private static final Map<String, Held> held = new ConcurrentHashMap<>();
    private static final Map<String, Boolean> asking = new ConcurrentHashMap<>();
    private static final Map<String, Tune> tunes = new ConcurrentHashMap<>();
    static boolean pill(View view) {
        return view != null && view.getTag(TAG) != null;
    }

    static void show(final LinearLayout block, final String uid, final int ink) {
        if (uid == null || uid.isEmpty()) return;
        View had = null;
        for (int i = 0; i < block.getChildCount(); i++) if (block.getChildAt(i).getTag(TAG) != null) had = block.getChildAt(i);
        Held known = held.get(uid);
        if (known == null || System.currentTimeMillis() - known.at > FRESH) ask(block, uid, ink);
        if (known == null || known.music == null) {
            if (had != null) block.removeView(had);
            return;
        }
        Tune tune = tunes.get(known.music);
        if (tune == null) fetchTune(block, uid, ink, known.music);
        String key = uid + "|" + known.music + "|" + known.name + "|" + ink + "|" + (tune != null);
        if (had != null && key.equals(had.getTag(TAG))) {
            if (block.indexOfChild(had) != block.getChildCount() - 1) {
                block.removeView(had);
                block.addView(had);
            }
            return;
        }
        if (had != null) block.removeView(had);
        View pill = pill(block.getContext(), uid, known, tune, ink);
        pill.setTag(TAG, key);
        LinearLayout.LayoutParams where = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        where.gravity = Gravity.CENTER_HORIZONTAL;
        int d = TuneViews.dp(block.getContext(), 1);
        where.setMargins(16 * d, 10 * d, 16 * d, 6 * d);
        block.addView(pill, where);
    }

    private static void ask(final LinearLayout block, final String uid, final int ink) {
        if (asking.put(uid, Boolean.TRUE) != null) return;
        Net.away("profile track", () -> {
            try {
                String said = Net.text(Badges.SERVER + "/track?uid=" + uid);
                if (said != null) {
                    JSONObject answer = new JSONObject(said);
                    String music = answer.isNull("music") ? null : answer.optString("music", null);
                    held.put(uid, music == null ? new Held(null, null) : new Held(music, answer.optString("name", "")));
                    block.post(() -> show(block, uid, ink));
                }
            } catch (Throwable error) {
                Diary.detail("profile track: " + error);
            } finally {
                asking.remove(uid);
            }
        });
    }

    private static void fetchTune(final LinearLayout block, final String uid, final int ink, final String music) {
        if (asking.put("m" + music, Boolean.TRUE) != null) return;
        Net.away("profile track tune", () -> {
            try {
                tunes.put(music, TikMusic.detail(music));
                block.post(() -> show(block, uid, ink));
            } catch (Throwable error) {
                Diary.note("profile track tune: " + error);
            } finally {
                asking.remove("m" + music);
            }
        });
    }

    private static View pill(final Context context, final String uid, final Held known, final Tune tune, final int ink) {
        final boolean own = uid.equals(Account.id());
        boolean dark = NavBar.bright(ink) >= 0.5f;
        boolean m3 = !Design.frosted();
        int fill = m3 ? Design.m3SurfaceHigh(dark) : ((ink & 0xFFFFFF) | 0x14000000);
        int textInk = m3 ? Design.m3OnSurface(dark) : ink;
        int variantInk = m3 ? Design.m3OnSurfaceVariant(dark) : ((ink & 0xFFFFFF) | 0xB3000000);
        LinearLayout pill = new LinearLayout(context);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        int h = TuneViews.dp(context, 44);
        GradientDrawable ground = new GradientDrawable();
        ground.setColor(fill);
        if (!m3) ground.setStroke(Math.max(1, TuneViews.dp(context, 1)), (ink & 0xFFFFFF) | 0x26000000);
        ground.setCornerRadius(h / 2f);
        pill.setBackground(ground);
        pill.setMinimumHeight(h);
        pill.setPadding(TuneViews.dp(context, 6), TuneViews.dp(context, 6), TuneViews.dp(context, own ? 6 : 14), TuneViews.dp(context, 6));
        ImageView art = TuneViews.cover(context, 32, 16, fill);
        if (tune != null) Covers.into(art, tune.cover);
        pill.addView(art);
        android.widget.FrameLayout stateBox = new android.widget.FrameLayout(context);
        final ImageView state = new ImageView(context);
        state.setImageDrawable(SettingsGlyph.make(tune != null && TunePlayer.isCurrent(tune) && TunePlayer.playing() ? "pause_fill" : "play_arrow", textInk));
        stateBox.addView(state, TuneViews.fill());
        final TuneParts.Spinner spinner = new TuneParts.Spinner(context);
        spinner.colour(textInk);
        stateBox.addView(spinner, TuneViews.fill());
        boolean waiting = tune == null || (TunePlayer.isCurrent(tune) && TunePlayer.loading());
        spinner.setVisibility(waiting ? View.VISIBLE : View.GONE);
        state.setVisibility(waiting ? View.INVISIBLE : View.VISIBLE);
        LinearLayout.LayoutParams stateAt = new LinearLayout.LayoutParams(TuneViews.dp(context, 20), TuneViews.dp(context, 20));
        stateAt.leftMargin = TuneViews.dp(context, 10);
        pill.addView(stateBox, stateAt);
        String name = known.name != null && !known.name.isEmpty() ? known.name : tune == null ? null : tune.title;
        TextView words = TuneViews.text(context, name == null || name.isEmpty() ? Local.of("Трек") : name, textInk, 14, true);
        words.setMaxWidth(TuneViews.dp(context, 190));
        LinearLayout.LayoutParams wordsAt = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        wordsAt.leftMargin = TuneViews.dp(context, 6);
        pill.addView(words, wordsAt);
        if (tune == null) {
            pill.setPadding(pill.getPaddingLeft(), pill.getPaddingTop(), TuneViews.dp(context, 14), pill.getPaddingBottom());
            return pill;
        }
        if (own) {
            ImageView gear = new ImageView(context);
            gear.setImageDrawable(SettingsGlyph.make("settings", variantInk));
            int pad = TuneViews.dp(context, 7);
            gear.setPadding(pad, pad, pad, pad);
            LinearLayout.LayoutParams gearAt = new LinearLayout.LayoutParams(TuneViews.dp(context, 34), TuneViews.dp(context, 34));
            gearAt.leftMargin = TuneViews.dp(context, 6);
            gear.setOnClickListener(v -> settings(v, known, tune));
            pill.addView(gear, gearAt);
        } else {
            ImageView heart = new ImageView(context);
            boolean liked = Tunes.isLiked(tune);
            heart.setImageDrawable(SettingsGlyph.make(liked ? "favorite_fill" : "favorite", (ink & 0xFFFFFF) | 0xCC000000));
            LinearLayout.LayoutParams heartAt = new LinearLayout.LayoutParams(TuneViews.dp(context, 20), TuneViews.dp(context, 20));
            heartAt.leftMargin = TuneViews.dp(context, 10);
            heart.setOnClickListener(v -> {
                Tunes.toggle(tune);
                boolean now = Tunes.isLiked(tune);
                heart.setImageDrawable(SettingsGlyph.make(now ? "favorite_fill" : "favorite", (ink & 0xFFFFFF) | 0xCC000000));
                Screen.say(now ? Local.of("Трек в твоей музыке") : Local.of("Трек убран из твоей музыки"));
            });
            pill.addView(heart, heartAt);
        }
        final TunePlayer.Listener watch = () -> {
            boolean mine = TunePlayer.isCurrent(tune);
            boolean loading = mine && TunePlayer.loading();
            spinner.setVisibility(loading ? View.VISIBLE : View.GONE);
            state.setVisibility(loading ? View.INVISIBLE : View.VISIBLE);
            state.setImageDrawable(SettingsGlyph.make(mine && TunePlayer.playing() ? "pause_fill" : "play_arrow", ink));
        };
        pill.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View v) {
                TunePlayer.listen(watch);
                watch.changed();
            }

            @Override
            public void onViewDetachedFromWindow(View v) {
                TunePlayer.unlisten(watch);
            }
        });
        pill.setOnClickListener(v -> TunePlayer.toggle(tune));
        Motion.touch(pill);
        return pill;
    }

    private static void settings(final View anchor, final Held known, final Tune tune) {
        final Activity activity = Watch.here();
        if (activity == null) return;
        final Panel panel = Panel.with(activity, Skin.of(anchor.getRootView()), Local.of("Трек в профиле"));
        final android.widget.EditText field = panel.field(tune.title == null ? "" : tune.title);
        if (known.name != null) field.setText(known.name);
        panel.primaryKeepOpen(Local.of("Сохранить"), () -> {
            panel.busy(true, null);
            final String name = field.getText().toString().trim();
            put(known.music, name, (ok, said) -> {
                panel.busy(false, null);
                if (ok) {
                    panel.close();
                    Screen.say(Local.of("Название сохранено"));
                } else if (Mine.PROVE.equals(said)) {
                    panel.close();
                    prove(activity, () -> put(known.music, name, (again, why) -> Screen.say(again ? Local.of("Название сохранено") : Mine.PROVE.equals(why) ? Local.of("Не получилось подтвердить аккаунт") : why)));
                } else Screen.say(said);
            });
        });
        panel.keepOpen(Local.of("Убрать из профиля"), () -> {
            panel.busy(true, null);
            put(null, null, (ok, said) -> {
                panel.busy(false, null);
                if (ok) {
                    panel.close();
                    Screen.say(Local.of("Трек убран из профиля"));
                } else if (Mine.PROVE.equals(said)) {
                    panel.close();
                    prove(activity, () -> put(null, null, (again, why) -> Screen.say(again ? Local.of("Трек убран из профиля") : Mine.PROVE.equals(why) ? Local.of("Не получилось подтвердить аккаунт") : why)));
                } else Screen.say(said);
            });
        });
        panel.quiet(Text.CANCEL, null);
        panel.show();
    }

    interface Done {
        void done(boolean ok, String said);
    }

    static void put(final String music, final String name, final Done done) {
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || token.isEmpty()) {
            done.done(false, Mine.PROVE);
            return;
        }
        Net.away("profile track put", () -> {
            boolean ok = false;
            String said = Local.of("Не получилось, попробуй позже");
            try {
                JSONObject body = new JSONObject().put("uid", uid).put("token", token);
                if (music != null) body.put("music", music).put("name", name == null ? "" : name);
                else body.put("music", JSONObject.NULL);
                Net.Said answer = Net.talk(Badges.SERVER + "/track", body.toString());
                if (answer.ok()) {
                    ok = true;
                    held.put(uid, music == null ? new Held(null, null) : new Held(music, name == null ? "" : name));
                } else if (Mine.asksForProof(answer)) {
                    said = Mine.PROVE;
                } else if (answer.code == 429) {
                    said = Local.of("Подожди немного и попробуй ещё раз");
                }
            } catch (Throwable error) {
                Diary.note("profile track put: " + error);
            }
            final boolean result = ok;
            final String words = said;
            new android.os.Handler(android.os.Looper.getMainLooper()).post(() -> done.done(result, words));
        });
    }

    static void add(final Activity activity, final Tune tune) {
        if (tune == null || !Tune.TIKTOK.equals(tune.source)) return;
        tunes.put(tune.id, tune);
        if (Proof.proved()) {
            send(activity, tune, true);
            return;
        }
        prove(activity, () -> send(activity, tune, false));
    }

    private static void send(final Activity activity, final Tune tune, final boolean again) {
        put(tune.id, "", (ok, said) -> {
            if (ok) {
                Screen.say(Local.of("Трек теперь в твоём профиле"));
                return;
            }
            if (Mine.PROVE.equals(said) && again) {
                prove(activity, () -> send(activity, tune, false));
                return;
            }
            Screen.say(Mine.PROVE.equals(said) ? Local.of("Не получилось подтвердить аккаунт") : said);
        });
    }

    static void prove(final Activity activity, final Runnable then) {
        if (!CommentProof.available()) {
            Screen.say(Local.of("Подтверди аккаунт в настройках KitsuneT, раздел «Профиль»"));
            return;
        }
        final android.app.Dialog wait = Popup.shown(activity, Local.of("Подтверждаю аккаунт, это займёт до минуты"));
        CommentProof.start((proved, said) -> {
            try {
                if (wait != null && wait.isShowing()) wait.dismiss();
            } catch (Throwable ignored) {
            }
            if (proved) {
                Mine.ask(null);
                then.run();
            } else {
                Screen.say(Local.of("Не получилось подтвердить аккаунт автоматически. Подтверди его в настройках KitsuneT, раздел «Профиль»"));
            }
        });
    }
}
