package cat.narezany.kitsunet;

/**
 * Written by the build. Do not edit.
 *
 * MOD is this repository's VERSION file; TIKTOK is what the apk this
 * was built from calls itself. The first is compared against the
 * repository to know whether there is an update; the second is there
 * so a person reporting something can say which TikTok it happened on.
 *
 * TEST marks a build made for the people who paid for the work: it
 * carries their account id faintly on screen and opens the mod's
 * settings only for them. A release build has it false and none of
 * that code ever runs.
 */
final class Version {

    private Version() {}

    static final String MOD = "2.4.0";
    /** What the update is called, from VERSION-NAME; empty when it has no name. */
    static final String NAME = "Fluent Fox";
    static final String TIKTOK = "47.9.3";
    static final boolean TEST = false;
    /** A profiling build (KITSUNET_PROFILE=1): the mod's probes write to the log. */
    static final boolean PROFILE = false;
    /** Built into TikTok Lite: only what does not need TikTok's own classes runs. */
    static final boolean LITE = false;
    /** A preview of the birthday (KITSUNET_PARTY_PREVIEW=1): the game, the letter and the cake before the day. */
    static final boolean PARTY_PREVIEW = false;
    /** A beta for testers (KITSUNET_NO_PARTY=1): no game and no letter, the cake on show all the time. */
    static final boolean BETA = false;
    static final boolean ART = false;
}
