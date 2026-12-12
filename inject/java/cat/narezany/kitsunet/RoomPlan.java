package cat.narezany.kitsunet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Watching together, without Android in it so it can be tested: what the room says against
 * what this phone plays, and what to do about it.
 */
final class RoomPlan {

    private RoomPlan() {}

    static final String CODE_ALPHABET = "23456789abcdefghjkmnpqrstuvwxyz";
    static final int CODE_LENGTH = 6;
    static final String[] EMOJI = {"❤️", "😂", "😮", "🔥", "👍", "😢"};
    /** How far this phone may drift from the room before it is put back, in milliseconds. */
    static final long DRIFT_MS = 3000;
    static final long POLL_MS = 700;
    static final long REACTION_SHOWN_MS = 2000;

    static boolean validCode(String code) {
        if (code == null) return false;
        String c = code.trim().toLowerCase(Locale.ROOT);
        if (c.length() != CODE_LENGTH) return false;
        for (int i = 0; i < c.length(); i++) if (CODE_ALPHABET.indexOf(c.charAt(i)) < 0) return false;
        return true;
    }

    static boolean validEmoji(String e) {
        for (String x : EMOJI) if (x.equals(e)) return true;
        return false;
    }

    /** What the room says, as the Worker answered. */
    static final class Remote {
        final String aid;
        final long position, at, serverNow, version;
        final boolean leaderOnly, owner;
        final int members;

        Remote(String aid, long position, long at, long serverNow, long version, boolean leaderOnly, boolean owner, int members) {
            this.aid = aid == null ? "" : aid;
            this.position = position;
            this.at = at;
            this.serverNow = serverNow;
            this.version = version;
            this.leaderOnly = leaderOnly;
            this.owner = owner;
            this.members = members;
        }

        /** Where the room's video is now: the position it was set to, plus the time since. */
        long expectedPosition() { return position + Math.max(0, serverNow - at); }
    }

    enum Kind { NONE, OPEN, SEEK }

    static final class Step {
        final Kind kind;
        final String aid;
        final long position;

        Step(Kind kind, String aid, long position) {
            this.kind = kind;
            this.aid = aid;
            this.position = position;
        }
    }

    static final Step NOTHING = new Step(Kind.NONE, "", 0);

    /**
     * What this phone does to follow the room. A new video in the room opens it here; the same
     * video too far away from where the room is gets put back. Nothing when the room has nothing
     * new, or nothing at all.
     */
    static Step follow(Remote r, String localAid, long localPosition, long lastVersion) {
        if (r == null || r.aid.isEmpty()) return NOTHING;
        String here = localAid == null ? "" : localAid;
        if (!r.aid.equals(here)) {
            return r.version > lastVersion ? new Step(Kind.OPEN, r.aid, r.expectedPosition()) : NOTHING;
        }
        long expected = r.expectedPosition();
        if (localPosition >= 0 && r.version > lastVersion && Math.abs(expected - localPosition) > DRIFT_MS)
            return new Step(Kind.SEEK, r.aid, expected);
        return NOTHING;
    }

    /**
     * Whether this phone tells the room about its video: it turned to one the room is not on,
     * that it has not just told, that it is not on its way to because the room asked, and it may.
     */
    static boolean shouldSend(Remote r, String localAid, String lastSent, String opening) {
        if (localAid == null || localAid.isEmpty()) return false;
        if (r != null && localAid.equals(r.aid)) return false;
        if (localAid.equals(lastSent)) return false;
        if (opening != null && !opening.isEmpty()) return false;
        return r == null || !r.leaderOnly || r.owner;
    }

    /** Reactions not shown yet, by their ids; the ids are remembered. */
    static List<String> fresh(List<long[]> idsAndAt, List<String> emoji, Set<Long> shown, long serverNow) {
        List<String> out = new ArrayList<String>();
        for (int i = 0; i < idsAndAt.size(); i++) {
            long id = idsAndAt.get(i)[0], at = idsAndAt.get(i)[1];
            if (shown.contains(id) || serverNow - at > REACTION_SHOWN_MS) continue;
            shown.add(id);
            if (validEmoji(emoji.get(i))) out.add(emoji.get(i));
        }
        if (shown.size() > 200) shown.clear();
        return out;
    }

    /** "2 человека в комнате". */
    static String membersText(int n) {
        return RuPlural.of(n, RuPlural.PEOPLE) + " в комнате";
    }
}
