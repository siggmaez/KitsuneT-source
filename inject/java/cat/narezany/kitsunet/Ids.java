package cat.narezany.kitsunet;

/** The shapes of the identifiers the mod takes from outside, checked before they are used. */
final class Ids {
    private Ids() {}

    /** A TikTok account or video id: 5 to 25 digits, the same rule our server applies. */
    static boolean uid(String text) {
        return digits(text, 5, 25);
    }

    /** Only the digits 0 to 9, and between `fewest` and `most` of them. */
    static boolean digits(String text, int fewest, int most) {
        if (text == null || text.length() < fewest || text.length() > most) return false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c < '0' || c > '9') return false;
        }
        return true;
    }

    /** A SHA-256 written out: 64 hexadecimal characters in either case. */
    static boolean sha256(String text) {
        if (text == null || text.length() != 64) return false;
        for (int i = 0; i < 64; i++) {
            if (Character.digit(text.charAt(i), 16) < 0 || text.charAt(i) > 'f') return false;
        }
        return true;
    }
}
