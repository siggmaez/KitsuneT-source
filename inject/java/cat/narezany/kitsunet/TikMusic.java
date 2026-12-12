package cat.narezany.kitsunet;

import org.json.JSONArray;
import org.json.JSONObject;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

final class TikMusic {
    private TikMusic() {}

    private static final java.util.Map<Class<?>, Object> services = new java.util.HashMap<>();

    private static synchronized Object service(String name) throws Exception {
        Class<?> api = Class.forName(name);
        Object made = services.get(api);
        if (made != null) return made;
        Class<?> manager = Class.forName("com.ss.android.ugc.aweme.framework.services.ServiceManager");
        Object hub = manager.getMethod("get").invoke(null);
        Class<?> factoryType = Class.forName("com.bytedance.ies.ugc.aweme.network.IRetrofitFactory");
        Object factory = hub.getClass().getMethod("getService", Class.class).invoke(hub, factoryType);
        Object builder = factoryType.getMethod("createBuilder", String.class).invoke(factory, host());
        Object retrofit = builder.getClass().getMethod("build").invoke(builder);
        made = retrofit.getClass().getMethod("create", Class.class).invoke(retrofit, api);
        services.put(api, made);
        return made;
    }

    private static String host() throws Exception {
        for (Field field : Class.forName("com.ss.android.ugc.aweme.app.api.Api").getDeclaredFields()) {
            if (!Modifier.isStatic(field.getModifiers()) || field.getType() != String.class) continue;
            field.setAccessible(true);
            Object value = field.get(null);
            if (value instanceof String && ((String) value).startsWith("https://") && ((String) value).indexOf('/', 8) < 0) return (String) value;
        }
        throw new IllegalStateException("no API host");
    }

    private static Object await(Object future) throws Exception {
        if (future instanceof Future) return ((Future<?>) future).get(20, TimeUnit.SECONDS);
        Class<?> base = future.getClass();
        while (base.getSuperclass() != null && base.getSuperclass() != Object.class) base = base.getSuperclass();
        for (Method method : base.getDeclaredMethods()) {
            int flags = method.getModifiers();
            if (method.getParameterTypes().length != 0 || method.getReturnType() != Object.class
                    || Modifier.isStatic(flags) || !Modifier.isPublic(flags) || Modifier.isAbstract(flags)) continue;
            return method.invoke(future);
        }
        throw new IllegalStateException("no blocking read");
    }

    static Tune detail(String id) throws Exception {
        Object api = service("com.ss.android.ugc.aweme.music.api.MusicApi$MusicService");
        Method query = api.getClass().getMethod("queryMusic", String.class, int.class);
        Object detail = await(query.invoke(api, id, 0));
        Object music = NativeRead.get(detail, "getMusic");
        if (music == null) throw new IllegalStateException("no music in answer");
        return fromModel(music);
    }

    static Tune fromModel(Object music) {
        String id = NativeRead.string(NativeRead.get(music, "getMid"));
        if (id.isEmpty()) id = NativeRead.string(NativeRead.get(music, "getIdStr"));
        if (id.isEmpty()) {
            long number = NativeRead.number(NativeRead.get(music, "getId"));
            if (number != 0) id = Long.toString(number);
        }
        Tune tune = new Tune(Tune.TIKTOK, id);
        tune.title = NativeRead.string(NativeRead.get(music, "getMusicName"));
        tune.artist = NativeRead.string(NativeRead.get(music, "getAuthorName"));
        if (tune.artist.isEmpty()) tune.artist = NativeRead.string(NativeRead.get(music, "getOwnerNickName"));
        tune.cover = first(NativeRead.get(music, "getCoverLarge"));
        if (tune.cover == null) tune.cover = first(NativeRead.get(music, "getCoverMedium"));
        if (tune.cover == null) tune.cover = first(NativeRead.get(music, "getCoverThumb"));
        tune.duration = NativeRead.number(NativeRead.get(music, "getDuration")) * 1000L;
        tune.stream = first(NativeRead.get(music, "getPlayUrl"));
        tune.streamAt = System.currentTimeMillis();
        return tune;
    }

    private static String first(Object url) {
        if (url == null) return null;
        Object list = NativeRead.get(url, "getUrlList");
        if (list instanceof List) for (Object one : (List<?>) list) {
            if (one instanceof String && ((String) one).startsWith("http")) return (String) one;
        }
        return null;
    }

    static List<Tune> search(String words) throws Exception {
        Object api = service("com.ss.android.ugc.aweme.search.pages.result.core.repo.SearchApi$RealApi");
        Method call = null;
        for (Method method : api.getClass().getMethods()) {
            if (method.getName().equals("searchDynamicMusicList") && method.getParameterTypes().length == 21) call = method;
        }
        if (call == null) throw new IllegalStateException("no music search");
        Object[] args = new Object[21];
        Class<?>[] types = call.getParameterTypes();
        for (int i = 0; i < types.length; i++) {
            if (types[i] == long.class) args[i] = 0L;
            else if (types[i] == int.class) args[i] = 0;
        }
        args[1] = words;
        args[2] = "search_music";
        args[3] = 20;
        args[13] = new java.util.LinkedHashMap<String, Integer>();
        args[20] = new java.util.HashMap<String, String>();
        Object answer = await(call.invoke(api, args));
        String raw = null;
        for (Field field : answer.getClass().getDeclaredFields()) {
            if (field.getType().getName().startsWith("com.google.gson")) {
                field.setAccessible(true);
                Object value = field.get(answer);
                if (value != null) raw = value.toString();
            }
        }
        List<Tune> out = new ArrayList<>();
        if (raw == null) return out;
        collect(new JSONObject(raw), out, 0);
        return out;
    }

    private static void collect(Object node, List<Tune> out, int depth) {
        if (depth > 8 || out.size() >= 30) return;
        if (node instanceof JSONObject) {
            JSONObject one = (JSONObject) node;
            if (one.has("play_url") && (one.has("title") || one.has("music_name"))) {
                Tune tune = fromJson(one);
                if (tune != null) {
                    for (Tune had : out) if (had.same(tune)) return;
                    out.add(tune);
                }
                return;
            }
            JSONArray names = one.names();
            if (names == null) return;
            for (int i = 0; i < names.length(); i++) collect(one.opt(names.optString(i)), out, depth + 1);
        } else if (node instanceof JSONArray) {
            JSONArray list = (JSONArray) node;
            for (int i = 0; i < list.length(); i++) collect(list.opt(i), out, depth + 1);
        }
    }

    private static Tune fromJson(JSONObject one) {
        String id = one.optString("mid", one.optString("id_str", ""));
        if (id.isEmpty()) {
            long number = one.optLong("id");
            if (number != 0) id = Long.toString(number);
        }
        if (id.isEmpty()) return null;
        Tune tune = new Tune(Tune.TIKTOK, id);
        tune.title = one.optString("title", one.optString("music_name", ""));
        tune.artist = one.optString("author", one.optString("author_name", one.optString("owner_nickname", "")));
        tune.cover = url(one.optJSONObject("cover_large"));
        if (tune.cover == null) tune.cover = url(one.optJSONObject("cover_medium"));
        if (tune.cover == null) tune.cover = url(one.optJSONObject("cover_thumb"));
        tune.duration = one.optLong("duration") * 1000L;
        tune.stream = url(one.optJSONObject("play_url"));
        tune.streamAt = System.currentTimeMillis();
        return tune.stream == null ? null : tune;
    }

    private static String url(JSONObject model) {
        if (model == null) return null;
        JSONArray list = model.optJSONArray("url_list");
        if (list == null) return null;
        for (int i = 0; i < list.length(); i++) {
            String one = list.optString(i);
            if (one.startsWith("http")) return one;
        }
        return null;
    }

    static String musicIdOf(android.app.Activity activity) {
        android.content.Intent intent = activity.getIntent();
        if (intent == null) return null;
        for (String key : new String[]{"id", "music_id", "partnerMusicId"}) {
            String value = intent.getStringExtra(key);
            if (value != null && value.matches("[0-9]{5,25}")) return value;
        }
        android.os.Bundle extras = intent.getExtras();
        if (extras == null) return null;
        for (String key : extras.keySet()) {
            Object value = extras.get(key);
            if (value != null && key.toLowerCase(java.util.Locale.ROOT).contains("id") && String.valueOf(value).matches("[0-9]{15,25}")) return String.valueOf(value);
        }
        return null;
    }
}
