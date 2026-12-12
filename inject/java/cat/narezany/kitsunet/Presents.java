package cat.narezany.kitsunet;

import android.os.Handler;
import android.os.Looper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

final class Presents {
    private Presents() {}

    static final class Kind {
        String id, title, image, colour;
        int total, left, price, made;
        boolean live, collectible = true;

        String picture() {
            return image == null || image.isEmpty() ? null : Badges.SERVER + "/icon/" + image;
        }
    }

    static final class One {
        long id;
        String kind, from, origin, caption, backdrop, pattern, fromName, fromHandle, fromAvatar;
        String seller, sellerName, sellerHandle, sellerAvatar, owner;
        int num, value, sale, owners, sold;
        long got;
        boolean pinned, worn, hidden, plain, anon;
        int refund;
        long refundLeft;

        boolean collectible() {
            if (plain) return false;
            Kind known = kind(kind);
            return known == null || known.collectible;
        }

        boolean upgraded() {
            return backdrop != null && !backdrop.isEmpty();
        }

        String shown() {
            Kind known = kind(kind);
            if (known != null && known.total > 0 && num > known.total) return known.total + "+" + (num - known.total);
            return String.valueOf(num);
        }
    }

    static final class Market {
        final List<One> items = new ArrayList<>();
        int floor, count;
        final Map<String, Integer> floors = new java.util.HashMap<>();
    }

    static final class Person {
        String uid, username, nickname, avatar;
    }

    private static final Map<String, Integer> totals = new ConcurrentHashMap<>();

    static int total(String uid) {
        Integer have = uid == null ? null : totals.get(uid);
        return have == null ? 0 : have;
    }

    static One read(JSONObject one) {
        One present = new One();
        present.id = one.optLong("id");
        present.kind = one.optString("kind");
        present.num = one.optInt("num");
        present.got = one.optLong("got");
        present.from = one.optString("from");
        present.origin = one.optString("origin");
        present.caption = one.optString("caption");
        present.backdrop = one.optString("backdrop");
        present.pattern = one.optString("pattern");
        present.value = one.optInt("value");
        present.sale = one.optInt("sale");
        present.owners = one.optInt("owners");
        present.sold = one.optInt("sold");
        present.pinned = one.optBoolean("pinned");
        present.worn = one.optBoolean("worn");
        present.hidden = one.optBoolean("hidden");
        present.plain = !one.optBoolean("collectible", true);
        present.anon = one.optBoolean("anon");
        present.refund = one.optInt("refund");
        present.refundLeft = one.optLong("refund_left");
        present.owner = one.optString("owner", null);
        JSONObject face = one.optJSONObject("from_face");
        if (face != null) {
            present.fromName = face.optString("name");
            present.fromHandle = face.optString("handle");
            present.fromAvatar = face.optString("avatar");
        }
        present.seller = one.optString("seller", null);
        JSONObject seller = one.optJSONObject("seller_face");
        if (seller != null) {
            present.sellerName = seller.optString("name");
            present.sellerHandle = seller.optString("handle");
            present.sellerAvatar = seller.optString("avatar");
        }
        return present;
    }

    static final class Look {
        String id, name;
        int top, bottom;
        double chance;
    }

    private static volatile Map<String, Look> backdrops = new ConcurrentHashMap<>();
    private static volatile Map<String, Look> patterns = new ConcurrentHashMap<>();
    private static volatile int upgradeCost = 150;

    static List<Look> backdrops() {
        synchronized (backdrops) {
            return new ArrayList<>(backdrops.values());
        }
    }

    static List<Look> patterns() {
        synchronized (patterns) {
            return new ArrayList<>(patterns.values());
        }
    }

    static Look backdrop(String id) {
        return id == null ? null : backdrops.get(id);
    }

    static Look pattern(String id) {
        return id == null ? null : patterns.get(id);
    }

    static int upgradeCost() {
        return upgradeCost;
    }

    interface Got<T> {
        void got(T value, String trouble);
    }

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static volatile Map<String, Kind> kinds = new ConcurrentHashMap<>();
    private static volatile long kindsAt;
    private static final Map<String, List<One>> owned = new ConcurrentHashMap<>();
    private static final Map<String, Long> ownedAt = new ConcurrentHashMap<>();

    static Kind kind(String id) {
        return kinds.get(id);
    }

    static List<Kind> catalogue() {
        List<Kind> out = new ArrayList<>();
        for (Kind kind : kinds.values()) if (kind.live) out.add(kind);
        java.util.Collections.sort(out, (a, b) -> Integer.compare(b.price > 0 ? 1 : 0, a.price > 0 ? 1 : 0));
        return out;
    }

    static List<One> cached(String uid) {
        return owned.get(uid);
    }

    private static String localised(JSONObject one, String field) {
        String language = Locale.getDefault().getLanguage();
        String own = one.optString(field + "_" + language, "");
        if (own.length() > 0) return own;
        if (!"en".equals(language)) {
            String ru = one.optString(field + "_ru", "");
            if (ru.length() > 0 && ("ru".equals(language) || "be".equals(language) || "uk".equals(language))) return ru;
        }
        String plain = one.optString(field, "");
        return plain.length() > 0 ? plain : one.optString(field + "_ru", "");
    }

    static void loadKinds(boolean force, final Runnable then) {
        if (!force && !kinds.isEmpty() && System.currentTimeMillis() - kindsAt < 5 * 60000L) {
            if (then != null) MAIN.post(then);
            return;
        }
        Net.away("presents kinds", () -> {
            try {
                String said = Net.text(Badges.SERVER + "/presents/kinds");
                if (said != null) {
                    JSONArray list = new JSONObject(said).optJSONArray("kinds");
                    Map<String, Kind> made = new ConcurrentHashMap<>();
                    for (int i = 0; list != null && i < list.length(); i++) {
                        JSONObject one = list.optJSONObject(i);
                        if (one == null) continue;
                        Kind kind = new Kind();
                        kind.id = one.optString("id");
                        kind.title = localised(one, "title");
                        if (kind.title.isEmpty()) kind.title = kind.id;
                        kind.image = one.optString("image");
                        kind.colour = one.optString("colour");
                        kind.total = one.optInt("total");
                        kind.left = one.optInt("left", -1);
                        kind.price = one.optInt("price");
                        kind.made = one.optInt("made");
                        kind.live = one.optBoolean("live", true);
                        kind.collectible = one.optBoolean("collectible", true);
                        made.put(kind.id, kind);
                    }
                    kinds = made;
                    kindsAt = System.currentTimeMillis();
                    JSONObject looks = new JSONObject(said).optJSONObject("looks");
                    if (looks != null) {
                        upgradeCost = looks.optInt("upgrade", upgradeCost);
                        Map<String, Look> fresh = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>());
                        JSONArray drops = looks.optJSONArray("backdrops");
                        for (int i = 0; drops != null && i < drops.length(); i++) {
                            JSONObject one = drops.optJSONObject(i);
                            Look look = new Look();
                            look.id = one.optString("id");
                            look.name = one.optString("name");
                            look.top = 0xFF000000 | Integer.parseInt(one.optString("top", "888888"), 16);
                            look.bottom = 0xFF000000 | Integer.parseInt(one.optString("bottom", "444444"), 16);
                            look.chance = one.optDouble("chance");
                            fresh.put(look.id, look);
                        }
                        backdrops = fresh;
                        Map<String, Look> marks = java.util.Collections.synchronizedMap(new java.util.LinkedHashMap<>());
                        JSONArray pats = looks.optJSONArray("patterns");
                        for (int i = 0; pats != null && i < pats.length(); i++) {
                            JSONObject one = pats.optJSONObject(i);
                            Look look = new Look();
                            look.id = one.optString("id");
                            look.name = one.optString("name");
                            look.chance = one.optDouble("chance");
                            marks.put(look.id, look);
                        }
                        patterns = marks;
                    }
                }
            } catch (Throwable error) {
                Diary.note("presents kinds: " + error);
            }
            if (then != null) MAIN.post(then);
        });
    }

    static void load(final String uid, boolean force, final Got<List<One>> then) {
        Long at = ownedAt.get(uid);
        List<One> have = owned.get(uid);
        if (!force && have != null && at != null && System.currentTimeMillis() - at < 2 * 60000L) {
            MAIN.post(() -> then.got(have, null));
            return;
        }
        loadKinds(false, null);
        Net.away("presents of", () -> {
            List<One> out = null;
            String trouble = null;
            try {
                String said = null;
                String token = Mine.token();
                if (uid.equals(Account.id()) && !token.isEmpty()) {
                    Net.Said answer = Net.talk(Badges.SERVER + "/presents/own", new JSONObject().put("uid", uid).put("token", token).toString());
                    if (answer.ok()) said = answer.body;
                }
                if (said == null) said = Net.text(Badges.SERVER + "/presents?uid=" + uid);
                if (said == null) trouble = Local.of("Нет связи с сервером");
                else {
                    out = new ArrayList<>();
                    JSONObject root = new JSONObject(said);
                    JSONArray list = root.optJSONArray("presents");
                    for (int i = 0; list != null && i < list.length(); i++) {
                        JSONObject one = list.optJSONObject(i);
                        if (one != null) out.add(read(one));
                    }
                    totals.put(uid, root.optInt("total"));
                    owned.put(uid, out);
                    ownedAt.put(uid, System.currentTimeMillis());
                }
            } catch (Throwable error) {
                Diary.note("presents of: " + error);
                trouble = Local.of("Не получилось загрузить подарки");
            }
            final List<One> done = out;
            final String said = trouble;
            loadKinds(false, () -> then.got(done, said));
        });
    }

    static void buy(final String kind, final String caption, final String to, final boolean anon, final Got<One> then) {
        post("/presents/buy", body -> {
            body.put("kind", kind).put("caption", caption == null ? "" : caption).put("anon", anon);
            if (to != null) body.put("to", to);
        }, (answer, trouble) -> {
            if (answer == null) {
                then.got(null, trouble);
                return;
            }
            JSONObject made = answer.optJSONObject("present");
            One present = new One();
            if (made != null) {
                present.id = made.optLong("id");
                present.kind = made.optString("kind");
                present.num = made.optInt("num");
            }
            String uid = Account.id();
            if (uid != null) ownedAt.remove(uid);
            if (to != null) ownedAt.remove(to);
            kindsAt = 0;
            then.got(present, null);
        });
    }

    static void upgrade(final long present, final Got<JSONObject> then) {
        post("/presents/upgrade", body -> body.put("present", present), (answer, trouble) -> {
            String uid = Account.id();
            if (uid != null) ownedAt.remove(uid);
            then.got(answer, trouble);
        });
    }

    static void give(final long present, final String to, final boolean anon, final Got<Boolean> then) {
        post("/presents/give", body -> body.put("present", present).put("to", to).put("anon", anon), (answer, trouble) -> {
            String uid = Account.id();
            if (uid != null) ownedAt.remove(uid);
            ownedAt.remove(to);
            then.got(answer != null, trouble);
        });
    }

    private static void changed(String... others) {
        String uid = Account.id();
        if (uid != null) ownedAt.remove(uid);
        for (String one : others) if (one != null) ownedAt.remove(one);
    }

    static void pin(final long present, final boolean on, final Got<JSONObject> then) {
        post("/presents/pin", body -> body.put("present", present).put("on", on), (answer, trouble) -> {
            changed();
            then.got(answer, trouble);
        });
    }

    static void wear(final long present, final boolean on, final Got<JSONObject> then) {
        post("/presents/wear", body -> body.put("present", present).put("on", on), (answer, trouble) -> {
            changed();
            if (answer != null) Badges.refresh();
            then.got(answer, trouble);
        });
    }

    static void refund(final long present, final Got<JSONObject> then) {
        post("/presents/refund", body -> body.put("present", present), (answer, trouble) -> {
            changed();
            then.got(answer, trouble);
        });
    }

    static void hide(final long present, final boolean on, final Got<JSONObject> then) {
        post("/presents/hide", body -> body.put("present", present).put("on", on), (answer, trouble) -> {
            changed();
            if (answer != null) Badges.refresh();
            then.got(answer, trouble);
        });
    }

    static void sell(final long present, final int price, final Got<JSONObject> then) {
        post("/presents/sell", body -> body.put("present", present).put("price", price), (answer, trouble) -> {
            changed();
            then.got(answer, trouble);
        });
    }

    static void purchase(final One one, final Got<JSONObject> then) {
        purchase(one, null, false, then);
    }

    static void purchase(final One one, final String to, final boolean anon, final Got<JSONObject> then) {
        post("/presents/purchase", body -> {
            body.put("present", one.id).put("price", one.sale).put("anon", anon);
            if (to != null) body.put("to", to);
        }, (answer, trouble) -> {
            changed(one.seller, to);
            if (answer != null) Badges.refresh();
            then.got(answer, trouble);
        });
    }

    static void market(final String kind, final String backdrop, final String pattern, final String sort, final Got<Market> then) {
        loadKinds(false, null);
        Net.away("presents market", () -> {
            Market out = null;
            String trouble = null;
            try {
                StringBuilder url = new StringBuilder(Badges.SERVER + "/presents/market?sort=" + (sort == null ? "cheap" : sort));
                if (kind != null) url.append("&kind=").append(java.net.URLEncoder.encode(kind, "UTF-8"));
                if (backdrop != null) url.append("&backdrop=").append(java.net.URLEncoder.encode(backdrop, "UTF-8"));
                if (pattern != null) url.append("&pattern=").append(java.net.URLEncoder.encode(pattern, "UTF-8"));
                String said = Net.text(url.toString());
                if (said == null) trouble = Local.of("Нет связи с сервером");
                else {
                    JSONObject root = new JSONObject(said);
                    out = new Market();
                    JSONArray list = root.optJSONArray("items");
                    for (int i = 0; list != null && i < list.length(); i++) {
                        JSONObject one = list.optJSONObject(i);
                        if (one != null) out.items.add(read(one));
                    }
                    out.floor = root.optInt("floor");
                    out.count = root.optInt("count");
                    JSONObject floors = root.optJSONObject("floors");
                    if (floors != null) {
                        java.util.Iterator<String> keys = floors.keys();
                        while (keys.hasNext()) {
                            String key = keys.next();
                            out.floors.put(key, floors.optInt(key));
                        }
                    }
                }
            } catch (Throwable error) {
                Diary.note("presents market: " + error);
                trouble = Local.of("Не получилось загрузить маркет");
            }
            final Market done = out;
            final String said = trouble;
            loadKinds(false, () -> then.got(done, said));
        });
    }

    static void who(final String name, final Got<Person> then) {
        Net.away("presents who", () -> {
            Person out = null;
            String trouble = null;
            try {
                String said = Net.text(Badges.SERVER + "/presents/who?name=" + java.net.URLEncoder.encode(name, "UTF-8"));
                if (said != null && said.contains("\"uid\"")) {
                    JSONObject root = new JSONObject(said);
                    out = new Person();
                    out.uid = root.optString("uid");
                    out.username = root.optString("username");
                    out.nickname = root.optString("nickname");
                    out.avatar = root.optString("avatar");
                } else trouble = Local.of("Такого аккаунта нет");
            } catch (Throwable error) {
                Diary.note("presents who: " + error);
                trouble = Local.of("Не получилось найти");
            }
            final Person done = out;
            final String words = trouble;
            MAIN.post(() -> then.got(done, words));
        });
    }

    private interface Fill {
        void fill(JSONObject body) throws Exception;
    }

    private static void post(final String path, final Fill fill, final Got<JSONObject> then) {
        final String uid = Account.id();
        final String token = Mine.token();
        if (uid == null || token.isEmpty()) {
            MAIN.post(() -> then.got(null, Mine.PROVE));
            return;
        }
        Net.away("presents post", () -> {
            JSONObject result = null;
            String trouble = Local.of("Не получилось, попробуй позже");
            try {
                JSONObject body = new JSONObject().put("uid", uid).put("token", token);
                JSONObject face = new JSONObject();
                face.put("name", Account.profileName() == null ? "" : Account.profileName());
                face.put("handle", Account.profileHandle() == null ? "" : Account.profileHandle());
                face.put("avatar", Account.profileAvatar() == null ? "" : Account.profileAvatar());
                body.put("face", face);
                fill.fill(body);
                Net.Said said = Net.talk(Badges.SERVER + path, body.toString());
                if (said.ok()) {
                    result = new JSONObject(said.body);
                    Coins.know(result);
                }
                else if (Mine.asksForProof(said)) trouble = Mine.PROVE;
                else if (said.code == 410 && path.endsWith("/purchase")) trouble = Local.of("Подарок уже купили");
                else if (said.code == 410 && path.endsWith("/refund")) trouble = Local.of("Прошло больше 3 дней, обменять уже нельзя");
                else if (said.code == 410) trouble = Local.of("Подарки этого вида закончились");
                else if (said.code == 402) trouble = Local.of("Не хватает китсу-коинов");
                else if (said.code == 409 && path.endsWith("/pin")) trouble = Local.of("Закрепить можно не больше 6 подарков");
                else if (said.code == 409 && path.endsWith("/purchase")) trouble = Local.of("Цена изменилась, обнови маркет");
                else if (said.code == 409) trouble = Local.of("Уже улучшен");
                else if (said.code == 429) trouble = Local.of("Подожди немного и попробуй ещё раз");
                else if (said.code == 403) trouble = Local.of("Это не твоё");
                else if (said.code == 412) trouble = Local.of("Сначала улучши подарок");
                else if (said.code == 406) trouble = Local.of("Этот подарок не коллекционный");
            } catch (Throwable error) {
                Diary.note("presents " + path + ": " + error);
            }
            final JSONObject done = result;
            final String words = trouble;
            MAIN.post(() -> then.got(done, done == null ? words : null));
        });
    }
}
