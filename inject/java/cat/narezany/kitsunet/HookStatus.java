package cat.narezany.kitsunet;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class HookStatus {
    private HookStatus() {}

    private static final class Family {
        final LinkedHashMap<String, Integer> found = new LinkedHashMap<>();
        final LinkedHashMap<String, String> missing = new LinkedHashMap<>();
        String failure;
    }

    private static final LinkedHashMap<String, Family> families = new LinkedHashMap<>();

    private static Family family(String name) {
        Family one = families.get(name);
        if (one == null) {
            one = new Family();
            families.put(name, one);
        }
        return one;
    }

    static synchronized void bound(String name, String member) {
        Family one = family(name);
        Integer seen = one.found.get(member);
        one.found.put(member, seen == null ? 1 : seen + 1);
        one.missing.remove(member);
    }

    static synchronized void missing(String name, String member, String why) {
        Family one = family(name);
        if (!one.found.containsKey(member) && !one.missing.containsKey(member)) one.missing.put(member, why);
    }

    static synchronized void failed(String name, String member, Throwable error) {
        Family one = family(name);
        if (one.failure == null) one.failure = member + ": " + error.getClass().getSimpleName()
                + (error.getMessage() == null ? "" : " " + error.getMessage());
    }

    static synchronized boolean anyMissing() {
        for (Family one : families.values()) if (!one.missing.isEmpty() || one.failure != null) return true;
        return false;
    }

    static synchronized List<String> report() {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, Family> entry : families.entrySet()) {
            Family one = entry.getValue();
            StringBuilder line = new StringBuilder(entry.getKey()).append(": ")
                    .append(one.found.size()).append(" found, ").append(one.missing.size()).append(" missing");
            if (!one.missing.isEmpty()) {
                Map.Entry<String, String> first = one.missing.entrySet().iterator().next();
                line.append(". First missing: ").append(first.getKey()).append(" (").append(first.getValue()).append(')');
            }
            if (one.failure != null) line.append(". Failed: ").append(one.failure);
            out.add(line.toString());
        }
        if (out.isEmpty()) out.add("nothing reported yet");
        return out;
    }
}
