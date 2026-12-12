package cat.narezany.kitsunet;

import java.util.List;
import java.util.Locale;

/**
 * Hands-free control without Android in it, so it can be tested: which spoken words are which
 * command, and when listening ends for lack of anything said.
 */
final class CommandPlan {

    private CommandPlan() {}

    enum Command { NONE, NEXT, BACK, LIKE, SAVE, STOP }

    /** Listening ends after this long with no command heard. */
    static final long SILENCE_MS = 5 * 60_000L;

    /** Word stems for each command; a stem matches at the start of a spoken word. */
    private static final String[][] STEMS = {
            {"дальш", "следующ", "вперёд", "вперед", "некст", "листа", "next"},      // NEXT
            {"назад", "предыдущ", "обратно", "верни", "back"},                       // BACK
            {"лайк", "нрав", "сердечк", "like"},                                    // LIKE
            {"сохран", "оставь", "оставить", "save"},                               // SAVE
            {"стоп", "пауз", "хватит", "останов", "stop", "pause"},                 // STOP
    };
    private static final Command[] ORDER = {Command.NEXT, Command.BACK, Command.LIKE, Command.SAVE, Command.STOP};

    /** The command in one phrase the recognizer heard, or NONE. The first command word wins. */
    static Command parse(String phrase) {
        if (phrase == null) return Command.NONE;
        String[] words = phrase.toLowerCase(Locale.ROOT).replace('ё', 'е').split("[^\\p{L}\\p{N}]+");
        for (String w : words) {
            if (w.isEmpty()) continue;
            for (int c = 0; c < STEMS.length; c++)
                for (String stem : STEMS[c])
                    if (w.startsWith(stem.replace('ё', 'е'))) return ORDER[c];
        }
        return Command.NONE;
    }

    /** The command in the recognizer's guesses, best first: the first guess that has one. */
    static Command parseAny(List<String> guesses) {
        if (guesses == null) return Command.NONE;
        for (String g : guesses) {
            Command c = parse(g);
            if (c != Command.NONE) return c;
        }
        return Command.NONE;
    }

    /** Whether listening should end: nothing heard for SILENCE_MS. */
    static boolean silentTooLong(long lastHeardAt, long now) {
        return now - lastHeardAt >= SILENCE_MS;
    }

    /** "4 минуты" left before listening ends, for the indicator. */
    static String timeLeft(long lastHeardAt, long now) {
        long left = Math.max(0, SILENCE_MS - (now - lastHeardAt));
        long minutes = Math.max(1, (left + 59_999) / 60_000);
        return RuPlural.of(minutes, RuPlural.MINUTES);
    }

    /** What the person sees when a command is done. */
    static String said(Command c) {
        switch (c) {
            case NEXT: return "Дальше";
            case BACK: return "Назад";
            case LIKE: return "Лайк";
            case SAVE: return "Сохранено";
            case STOP: return "Пауза";
            default: return "";
        }
    }
}
