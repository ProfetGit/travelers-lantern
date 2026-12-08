package io.github.profetgit.travelerslantern;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Common entry: runs on both sides. Client setup lives in client/BeltClient, started by a client mixin. */
public final class TravelersLantern {
    public static final String MOD_ID = "travelers_lantern";
    /** The server command; a client that sees it in the server's command tree knows the server has the mod. */
    public static final String COMMAND = "travelerslantern";
    /** A subcommand only a server that keeps lanterns in an accessory slot (Curios) lists: its clients leave the key alone. */
    public static final String SLOT_COMMAND = "slot";
    /** A subcommand only a server that gives everyone a lantern (config freeLantern) lists. */
    public static final String FREE_COMMAND = "unlocked";
    /** Subcommand that puts the belt lantern out or lights it; a server without it leaves that to each client. */
    public static final String FLAME_COMMAND = "flame";
    public static final Logger LOG = LoggerFactory.getLogger("Traveler's Lantern");
    private static String loader = "?";

    private TravelersLantern() {
    }

    public static void init(String loaderName) {
        loader = loaderName;
        LOG.info("Traveler's Lantern loaded on {}", loader);
    }

    public static String loader() {
        return loader;
    }
}
