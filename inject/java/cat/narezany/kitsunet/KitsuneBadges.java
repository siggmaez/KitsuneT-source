package cat.narezany.kitsunet;

/**
 * Who wears which of KitsuneT's three badges.
 *
 * Nothing here is asked of a server: the list is these three arrays, compiled
 * into the app. Adding somebody means adding their account id below and
 * building a new release -- the same trade the author's own badge file used
 * to make before it grew a server behind it.
 *
 * An id here is the numeric account id, not the @handle: open the mod's own
 * settings, Diagnostics, to read an account's id off the phone it is signed
 * in on.
 */
final class KitsuneBadges {

    private KitsuneBadges() {}

    static final String SCHEME = "kitsunet:";

    /**
     * The free admin feed: badges KitsuneAdmin granted after this build, read
     * from a small public repository rather than compiled in. Empty until
     * {@link KitsuneAdmin#REPO} is set up, and then nothing but
     * raw.githubusercontent.com -- no token, no account id, nobody asked.
     */
    static String adminFeed() {
        if (KitsuneAdmin.REPO.length() == 0) return null;
        return "https://raw.githubusercontent.com/" + KitsuneAdmin.REPO + "/"
                + KitsuneAdmin.BRANCH + "/" + KitsuneAdmin.PATH;
    }

    /** Made KitsuneT. */
    static final String[] CREATORS = {
    };

    /** Supported KitsuneT. */
    static final String[] SUPPORTERS = {
    };

    /** A friend of the person who made it. */
    static final String[] FRIENDS = {
    };

    static final String JSON = build();

    private static String build() {
        StringBuilder out = new StringBuilder();
        out.append("{\"badges\":[");
        badge(out, "creator", "F6C945",
                "Создатель KitsuneT", "Зробив KitsuneT", "Made KitsuneT",
                CREATORS);
        out.append(',');
        badge(out, "supporter", "FF8DBE",
                "Поддержал KitsuneT", "Підтримав KitsuneT", "Supported KitsuneT",
                SUPPORTERS);
        out.append(',');
        badge(out, "friend", "6ED3C4",
                "Друг создателя", "Друг автора", "A friend of the author",
                FRIENDS);
        out.append("]}");
        return out.toString();
    }

    private static void badge(StringBuilder out, String id, String colour,
                               String ru, String uk, String en, String[] users) {
        out.append("{\"id\":\"").append(id).append('"');
        out.append(",\"image\":\"").append(SCHEME).append(id).append('"');
        out.append(",\"colour\":\"#").append(colour).append('"');
        out.append(",\"title_ru\":\"").append(escape(ru)).append('"');
        out.append(",\"title_uk\":\"").append(escape(uk)).append('"');
        out.append(",\"title\":\"").append(escape(en)).append('"');
        out.append(",\"users\":[");
        for (int i = 0; i < users.length; i++) {
            if (i > 0) out.append(',');
            out.append('"').append(escape(users[i])).append('"');
        }
        out.append("]}");
    }

    private static String escape(String text) {
        return text.replace("\\", "\\\\").replace("\"", "\\\"");
    }

    /** The embedded picture a "kitsunet:id" path names, or null. */
    static String art(String path) {
        if (!path.startsWith(SCHEME)) return null;
        String id = path.substring(SCHEME.length());
        switch (id) {
            case "creator": return KitsuneBadgeArt.CREATOR;
            case "supporter": return KitsuneBadgeArt.SUPPORTER;
            case "friend": return KitsuneBadgeArt.FRIEND;
            default: return null;
        }
    }
}
