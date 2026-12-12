package cat.narezany.kitsunet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Clips without Android in them, so they can be tested: what a clip is, which clips are
 * acceptable (the same rules the Worker keeps), how seconds are written and read, and how
 * the list is kept as text.
 */
final class ClipPlan {

    private ClipPlan() {}

    static final int CAPTION_MAX = 60;
    static final long LONGEST_MS = 600_000;
    static final long VIDEO_LONGEST_MS = 36_000_000;
    static final int KEPT_MAX = 500;
    static final String CODE_ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz";
    static final int CODE_LENGTH = 7;

    static final class Clip {
        final String aid;
        final long startMs, endMs, at;
        final String caption;

        Clip(String aid, long startMs, long endMs, String caption, long at) {
            this.aid = aid;
            this.startMs = startMs;
            this.endMs = endMs;
            this.caption = caption == null ? "" : caption;
            this.at = at;
        }

        /** The same clip: one video, one moment. */
        boolean same(Clip other) {
            return other != null && aid.equals(other.aid) && startMs == other.startMs && endMs == other.endMs;
        }
    }

    /** A caption as it is kept: trimmed, without control characters, or null when too long. */
    static String cleanCaption(String raw) {
        if (raw == null) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            out.append(c < 0x20 || c == 0x7f ? ' ' : c);
        }
        String text = out.toString().trim();
        return text.codePointCount(0, text.length()) > CAPTION_MAX ? null : text;
    }

    /** What is wrong with a clip, in words for the person, or "" when it can be kept. */
    static String problem(String aid, long startMs, long endMs, String caption) {
        if (aid == null || !aid.matches("\\d{10,25}")) return "Откройте видео в ленте";
        if (startMs < 0 || endMs <= startMs) return "Конец должен быть позже начала";
        if (endMs > VIDEO_LONGEST_MS) return "Слишком большое время";
        if (endMs - startMs > LONGEST_MS) return "Клип длиннее 10 минут";
        if (cleanCaption(caption) == null) return "Подпись длиннее " + CAPTION_MAX + " символов";
        return "";
    }

    /** "75", "75.5", "1:15", "1:15,5" or "1:01:15" as milliseconds; -1 when it is not a time. */
    static long parseSeconds(String text) {
        if (text == null) return -1;
        String t = text.trim().replace(',', '.');
        if (t.isEmpty()) return -1;
        String[] parts = t.split(":", -1);
        if (parts.length > 3) return -1;
        double total = 0;
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i];
            boolean last = i == parts.length - 1;
            if (!(last ? p.matches("\\d+(\\.\\d{1,3})?") : p.matches("\\d+"))) return -1;
            double v = Double.parseDouble(p);
            if (i > 0 && v >= 60) return -1;
            total = total * 60 + v;
        }
        return Math.round(total * 1000);
    }

    /** Milliseconds as "1:05" or "1:05.5"; hours when there are any. */
    static String formatSeconds(long ms) {
        if (ms < 0) ms = 0;
        long tenths = Math.round(ms / 100.0);
        long whole = tenths / 10, frac = tenths % 10;
        long h = whole / 3600, m = (whole / 60) % 60, s = whole % 60;
        String base = h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
                : String.format(Locale.ROOT, "%d:%02d", m, s);
        return frac == 0 ? base : base + "." + frac;
    }

    static String range(Clip c) { return formatSeconds(c.startMs) + "–" + formatSeconds(c.endMs); }

    /** Whether playback has reached the clip's end. */
    static boolean reachedEnd(Clip c, long positionMs) { return positionMs >= c.endMs - 150; }

    static boolean validCode(String code) {
        if (code == null) return false;
        String c = code.trim().toLowerCase(Locale.ROOT);
        if (c.length() != CODE_LENGTH) return false;
        for (int i = 0; i < c.length(); i++) if (CODE_ALPHABET.indexOf(c.charAt(i)) < 0) return false;
        return true;
    }

    /** The list with one more clip at its front: an identical one is replaced, at most KEPT_MAX. */
    static List<Clip> add(List<Clip> kept, Clip clip) {
        List<Clip> out = new ArrayList<Clip>();
        out.add(clip);
        if (kept != null) for (Clip c : kept) if (!c.same(clip) && out.size() < KEPT_MAX) out.add(c);
        return out;
    }

    static List<Clip> remove(List<Clip> kept, Clip clip) {
        List<Clip> out = new ArrayList<Clip>();
        if (kept != null) for (Clip c : kept) if (!c.same(clip)) out.add(c);
        return out;
    }

    /** One line per clip: aid, start, end, when, caption, separated by tabs. */
    static String encode(List<Clip> clips) {
        StringBuilder out = new StringBuilder();
        for (Clip c : clips) {
            out.append(c.aid).append('\t').append(c.startMs).append('\t').append(c.endMs).append('\t')
                    .append(c.at).append('\t').append(c.caption.replace('\t', ' ').replace('\n', ' ')).append('\n');
        }
        return out.toString();
    }

    static List<Clip> decode(String text) {
        List<Clip> out = new ArrayList<Clip>();
        if (text == null) return out;
        for (String line : text.split("\n")) {
            String[] f = line.split("\t", 5);
            if (f.length < 4) continue;
            try {
                Clip c = new Clip(f[0], Long.parseLong(f[1]), Long.parseLong(f[2]), f.length > 4 ? f[4] : "", Long.parseLong(f[3]));
                if (problem(c.aid, c.startMs, c.endMs, c.caption).isEmpty()) out.add(c);
            } catch (NumberFormatException skip) {
                // a damaged line is left out
            }
        }
        return out;
    }
}
