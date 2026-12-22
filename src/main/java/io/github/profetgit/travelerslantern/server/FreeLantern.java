package io.github.profetgit.travelerslantern.server;

import io.github.profetgit.travelerslantern.BeltAccessory;
import io.github.profetgit.travelerslantern.BeltSlot;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Lanterns;
import java.util.Set;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The lantern nobody has to carry (config freeLantern): a lantern in the mod's own belt slot, marked by a tag on the
 * player so it never turns into an item (no drop on death, no move to an accessory slot, nothing back on take off). A
 * real lantern on the belt or in the accessory slot replaces it. A second tag remembers that the player took it off.
 * Both tags are saved with the player.
 */
public final class FreeLantern {
    /** The lantern in the mod's own slot is the free one. */
    public static final String WORN = "travelers_lantern.free";
    /** The player took their lantern off while freeLantern was on: no new one until they hang one again. */
    public static final String OFF = "travelers_lantern.off";

    private static volatile boolean offerAgain;

    private FreeLantern() {
    }

    /** The option was just switched on: that brings the lantern back to players who had taken it off. */
    public static void offerAgain() {
        offerAgain = true;
    }

    static boolean takeOffer() {
        boolean offer = offerAgain;
        offerAgain = false;
        return offer;
    }

    static boolean takenOff(ServerPlayer p) {
        return tags(p).contains(OFF);
    }

    static void forgetTakeOff(ServerPlayer p) {
        p.removeTag(OFF);
    }

    static Set<String> tags(ServerPlayer p) {
        //? if >=26.1 {
        return p.entityTags();
        //?} else {
        /*return p.getTags();
        *///?}
    }

    public static boolean worn(ServerPlayer p) {
        return tags(p).contains(WORN);
    }

    /** No lantern of the player's own is on them: not in the mod's slot, not in the accessory one. */
    static boolean beltFree(ServerPlayer p) {
        BeltAccessory a = BeltAccessory.get();
        return (BeltSlot.get(p).isEmpty() || worn(p)) && (a == null || !a.has(p) || a.worn(p).isEmpty());
    }

    /** Every tick, after the accessory slot is looked at: gives the free lantern, or removes it when it no longer applies. */
    static void tick(ServerPlayer p) {
        if (!p.isAlive()) return;
        if (worn(p) && !Lanterns.is(BeltSlot.get(p))) p.removeTag(WORN);
        boolean wanted = Config.get().freeLantern && !tags(p).contains(OFF) && beltFree(p);
        if (worn(p) && !wanted) remove(p);
        else if (!worn(p) && wanted) give(p);
    }

    static void give(ServerPlayer p) {
        p.removeTag(OFF);
        BeltSlot.set(p, new ItemStack(Items.LANTERN));
        p.addTag(WORN);
    }

    static void remove(ServerPlayer p) {
        // never wipe something another mod has put there since
        if (Lanterns.is(BeltSlot.get(p))) BeltSlot.set(p, ItemStack.EMPTY);
        p.removeTag(WORN);
    }

    /** The player took a lantern off: with freeLantern on, that stays so. */
    static void tookOff(ServerPlayer p) {
        if (Config.get().freeLantern) p.addTag(OFF);
    }

    /** A respawned player is a new object: it keeps the choice (and, with keepInventory, which lantern it wore). */
    public static void carryOver(ServerPlayer from, ServerPlayer to) {
        for (String tag : new String[] {OFF, WORN, io.github.profetgit.travelerslantern.Unlit.TAG}) if (tags(from).contains(tag)) to.addTag(tag);
    }
}
