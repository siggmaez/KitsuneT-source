package cat.narezany.kitsunet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Posts whose description advertises something without saying so (casinos, betting, "drops") are
 * left out of the feed. A built-in list of words and the person's own.
 */
final class AdWords {

    static final String HIDE = "adwords_hide", LIST = "adwords_list", DEFAULTS = "adwords_defaults";

    static final String[] BUILT_IN = {
            "казино", "casino", "1xbet", "1win", "мелбет", "melbet", "букмекер", "фрибет", "freebet",
            "слоты", "промокод на депозит", "ставки на спорт", "пинап", "pin up casino", "вавада", "vavada"};

    private AdWords() {}

    static boolean hides() {
        return flag(HIDE, false);
    }

    private static boolean flag(String key, boolean fallback) {
        try {
            return AccountAppearance.prefs(Kitsune.context()).getBoolean(key, fallback);
        } catch (Throwable ignored) {
            return fallback;
        }
    }

    static void set(String key, boolean on) {
        AccountAppearance.prefs(Kitsune.context()).edit().putBoolean(key, on).apply();
    }

    static String own() {
        try {
            return AccountAppearance.prefs(Kitsune.context()).getString(LIST, "");
        } catch (Throwable ignored) {
            return "";
        }
    }

    static boolean defaults() {
        return flag(DEFAULTS, true);
    }

    static void setWords(String own, boolean builtIn) {
        AccountAppearance.prefs(Kitsune.context()).edit().putString(LIST, own == null ? "" : own)
                .putBoolean(DEFAULTS, builtIn).apply();
    }

    /** Small letters, everything that is not a letter or a digit is one space, and a space at both ends. */
    static String normal(String text) {
        StringBuilder out = new StringBuilder(" ");
        String small = text == null ? "" : text.toLowerCase(Locale.ROOT).replace('ё', 'е');
        for (int i = 0; i < small.length(); i++) {
            char c = small.charAt(i);
            if (Character.isLetterOrDigit(c)) out.append(c);
            else if (out.charAt(out.length() - 1) != ' ') out.append(' ');
        }
        if (out.charAt(out.length() - 1) != ' ') out.append(' ');
        return out.toString();
    }

    /** The first of the words standing whole in the text, or null. */
    static String find(String text, List<String> words) {
        String where = normal(text);
        for (String word : words) {
            String sought = normal(word);
            if (sought.length() > 2 && where.contains(sought)) return word;
        }
        return null;
    }

    private static List<String> words() {
        List<String> words = new ArrayList<>();
        if (defaults()) java.util.Collections.addAll(words, BUILT_IN);
        for (String word : own().split("[,\n]")) if (word.trim().length() > 0) words.add(word.trim());
        return words;
    }

    static boolean hidesPost(Object post) {
        String text = NativeRead.string(NativeRead.get(post, "getDesc"));
        return text.length() > 0 && find(text, words()) != null;
    }
}
