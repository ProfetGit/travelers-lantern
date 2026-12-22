package io.github.profetgit.travelerslantern.server;

import com.mojang.datafixers.util.Pair;
import io.github.profetgit.travelerslantern.BeltAccessory;
import io.github.profetgit.travelerslantern.BeltSlot;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.TravelersLantern;
import io.github.profetgit.travelerslantern.Unlit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * The belt, server side. The lantern is stored in the player's BODY equipment slot, which players don't otherwise use:
 * it's saved with the player, and vanilla already sends it to every client that sees the player (a client without the
 * mod ignores it). The player's own client isn't sent its equipment, so that one goes out here. Before 1.20.5 there is no
 * BODY slot: the belt is a field of the player (BeltSlot) and BeltNet sends it to the clients that have the mod.
 * With Curios (BeltAccessory) a player's lantern is in its belt slot instead; the death drop and the respawn copy below
 * only ever touch the mod's own slot, so Curios alone drops and keeps what it holds. With freeLantern on, the own slot
 * also holds the free lantern (FreeLantern), also for a player with an empty Curios slot.
 */
public final class Belt {
    /**
     * Per player: what their own client was last sent, and to which player object in which dimension. A respawn makes a
     * new player object and a dimension change a new client player, and either starts with an empty belt on the client.
     */
    private static final Map<UUID, Sent> SENT = new HashMap<>();

    private record Sent(ServerPlayer player, ServerLevel level, ItemStack stack) {
    }

    /** Per player with an accessory belt slot: whether a lantern was in it, for the hang and take-off sounds. */
    private static final Map<UUID, Worn> WORN = new HashMap<>();

    private record Worn(ServerPlayer player, net.minecraft.world.level.Level level, boolean on) {
    }

    /** Per player whose client has the mod: ticks until the join hint; below zero once it has had its turn. */
    private static final Map<UUID, Integer> JOINED = new HashMap<>();
    /** The join hint waits out the loading screen, which would swallow the message. */
    private static final int HINT_DELAY = 60;

    /** Test hooks: join hints sent so far and the key of the last one. */
    public static int hints;
    public static String hint;

    /** Whether the command trees the players hold say that everyone gets a lantern. */
    private static Boolean toldFree;

    private Belt() {
    }

    /** The lantern on the player's belt, or empty. */
    public static ItemStack get(Player p) {
        BeltAccessory a = BeltAccessory.get();
        if (a != null && a.has(p)) {
            ItemStack worn = a.worn(p);
            if (!worn.isEmpty() || !(p instanceof ServerPlayer sp && FreeLantern.worn(sp))) return worn;
        }
        ItemStack s = BeltSlot.get(p);
        return Lanterns.is(s) ? s : ItemStack.EMPTY;
    }

    /** Hangs a lantern (the held one first) or takes the one on the belt off. Returns 1 when something changed. */
    public static int toggle(ServerPlayer p) {
        if (p.isSpectator()) {
            say(p, "spectator", "Spectators can't carry a lantern");
            return 0;
        }
        BeltAccessory a = BeltAccessory.get();
        if (FreeLantern.worn(p)) {
            FreeLantern.remove(p);
            FreeLantern.tookOff(p);
            sound(p, false);
            say(p, "off", "Lantern off your belt");
            sync(p);
            return 1;
        }
        if (Config.get().freeLantern && FreeLantern.beltFree(p)) {
            p.removeTag(FreeLantern.OFF);
            // a lantern in a hand is hung instead of the free one (that's how to wear a soul or copper lantern)
            if (!Lanterns.is(p.getMainHandItem()) && !Lanterns.is(p.getOffhandItem())) {
                FreeLantern.give(p);
                sound(p, true);
                say(p, "on", "Lantern on your belt");
                sync(p);
                return 1;
            }
        }
        if (a != null && a.has(p)) return toggle(p, a);
        ItemStack on = BeltSlot.get(p);
        if (!on.isEmpty()) {
            if (!Lanterns.is(on)) {
                say(p, "taken", "Something else is worn there");
                return 0;
            }
            BeltSlot.set(p, ItemStack.EMPTY);
            giveBack(p, on);
            FreeLantern.tookOff(p);
            sound(p, false);
            say(p, "off", "Lantern off your belt");
            sync(p);
            return 1;
        }
        ItemStack src = find(p);
        if (src.isEmpty()) {
            say(p, "none", "No lantern to hang on your belt");
            return 0;
        }
        BeltSlot.set(p, src.split(1));
        sound(p, true);
        say(p, "on", "Lantern on your belt");
        sync(p);
        return 1;
    }

    /** Puts the belt lantern out or lights it again. Returns 1 when something changed. */
    public static int toggleFlame(ServerPlayer p) {
        if (p.isSpectator() || get(p).isEmpty()) {
            say(p, "not_worn", "No lantern on your belt");
            return 0;
        }
        boolean out = !FreeLantern.tags(p).contains(Unlit.TAG);
        if (out) p.addTag(Unlit.TAG);
        else p.removeTag(Unlit.TAG);
        Unlit.mark(p, out);
        p.level().playSound(null, p.getX(), p.getY() + 0.8, p.getZ(), out ? SoundEvents.CANDLE_EXTINGUISH : SoundEvents.FLINTANDSTEEL_USE,
            SoundSource.PLAYERS, 0.6F, 1.0F);
        say(p, out ? "put_out" : "lit", out ? "Lantern put out" : "Lantern lit");
        return 1;
    }

    /** The same with the accessory slot (the command; the mod's client leaves its key alone then). Sounds: tick. */
    private static int toggle(ServerPlayer p, BeltAccessory a) {
        if (!a.worn(p).isEmpty()) {
            giveBack(p, a.take(p));
            FreeLantern.tookOff(p);
            say(p, "off", "Lantern off your belt");
            return 1;
        }
        ItemStack src = find(p);
        if (src.isEmpty()) {
            say(p, "none", "No lantern to hang on your belt");
            return 0;
        }
        ItemStack one = src.copy();
        one.setCount(1);
        if (!a.insert(p, one)) {
            say(p, "taken", "Something else is worn there");
            return 0;
        }
        src.shrink(1);
        say(p, "on", "Lantern on your belt");
        return 1;
    }

    /**
     * Every tick for a player with an accessory belt slot. A lantern still in the mod's own slot (worn before the other
     * mod was installed) moves over, or back to the inventory if the slot is taken; a stack in the belt slot is cut to
     * one; and putting a lantern on or taking it off sounds like it does with the key.
     */
    private static void accessoryTick(ServerPlayer p, BeltAccessory a) {
        if (!p.isAlive()) return;
        if (!a.has(p)) {
            WORN.remove(p.getUUID());
            return;
        }
        ItemStack own = BeltSlot.get(p);
        if (Lanterns.is(own) && !FreeLantern.worn(p)) {
            ItemStack moving = own.copy();
            BeltSlot.set(p, ItemStack.EMPTY);
            if (!a.insert(p, moving)) giveBack(p, moving);
            WORN.remove(p.getUUID());
        }
        ItemStack rest = a.trim(p);
        if (!rest.isEmpty()) giveBack(p, rest);
        boolean on = !a.worn(p).isEmpty();
        // nothing on the first look at a player object or dimension: logging in, respawning and travelling are silent
        Worn last = WORN.put(p.getUUID(), new Worn(p, p.level(), on));
        if (last != null && last.player() == p && last.level() == p.level() && last.on() != on && !p.isSpectator()) {
            // however it left the slot (the Curios screen too), that is taking it off
            if (!on) FreeLantern.tookOff(p);
            sound(p, on);
        }
    }

    /** The lantern to hang: the main hand, the off hand, then the first one in the inventory. */
    private static ItemStack find(ServerPlayer p) {
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(h);
            if (Lanterns.is(s)) return s;
        }
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getNonEquipmentItems().size(); i++) {
            ItemStack s = inv.getNonEquipmentItems().get(i);
            if (Lanterns.is(s)) return s;
        }
        return ItemStack.EMPTY;
    }

    /** Into the empty main hand, else the inventory; what doesn't fit drops at the player's feet. */
    private static void giveBack(ServerPlayer p, ItemStack s) {
        if (p.getMainHandItem().isEmpty()) {
            p.setItemInHand(InteractionHand.MAIN_HAND, s);
            return;
        }
        p.getInventory().add(s);
        if (!s.isEmpty()) drop(p, s, false);
    }

    private static void drop(ServerPlayer p, ItemStack s, boolean scatter) {
        ServerLevel level = p.level();
        ItemEntity e = new ItemEntity(level, p.getX(), p.getEyeY() - 0.3, p.getZ(), s);
        if (scatter) {
            float speed = p.getRandom().nextFloat() * 0.5F, angle = p.getRandom().nextFloat() * Mth.TWO_PI;
            e.setDeltaMovement(-Mth.sin(angle) * speed, 0.2, Mth.cos(angle) * speed);
            e.setDefaultPickUpDelay();
        } else {
            e.setDeltaMovement(0, 0, 0);
            e.setNoPickUpDelay();
        }
        level.addFreshEntity(e);
    }

    /** Test hook: hang and take-off sounds played so far. */
    public static int sounds;

    private static void sound(ServerPlayer p, boolean hang) {
        sounds++;
        p.level().playSound(null, p.getX(), p.getY() + 0.8, p.getZ(), hang ? SoundEvents.LANTERN_PLACE : SoundEvents.LANTERN_HIT,
            SoundSource.PLAYERS, 0.6F, hang ? 1.25F : 1.05F);
    }

    private static void say(ServerPlayer p, String key, String english) {
        p.sendOverlayMessage(Component.translatableWithFallback(TravelersLantern.MOD_ID + ".msg." + key, english));
    }

    /** Sends the player's own belt to their client. */
    static void sync(ServerPlayer p) {
        ItemStack s = BeltSlot.get(p).copy();
        //? if >=1.20.5 {
        p.connection.send(new ClientboundSetEquipmentPacket(p.getId(), List.of(Pair.of(net.minecraft.world.entity.EquipmentSlot.BODY, s))));
        //?} else {
        /*BeltNet.broadcast(p, s);
        *///?}
        SENT.put(p.getUUID(), new Sent(p, p.level(), s));
    }

    /** Every tick: a belt that changed some other way (a command, a respawn, a new dimension) reaches its own client. */
    public static void tick(MinecraftServer server) {
        BeltAccessory a = BeltAccessory.get();
        boolean free = Config.get().freeLantern;
        if (toldFree != null && toldFree != free) {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) server.getCommands().sendCommands(p);
        }
        toldFree = free;
        // an option switched on from the main menu waits for the first tick that has someone to offer it to
        boolean offer = !server.getPlayerList().getPlayers().isEmpty() && FreeLantern.takeOffer() && free;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (offer) FreeLantern.forgetTakeOff(p);
            // first, so that a lantern just taken out of the accessory slot isn't replaced by a free one
            if (a != null) accessoryTick(p, a);
            FreeLantern.tick(p);
            Unlit.mark(p, FreeLantern.tags(p).contains(Unlit.TAG));
            Integer wait = JOINED.get(p.getUUID());
            if (wait != null && wait >= 0 && p.isAlive()) {
                JOINED.put(p.getUUID(), wait - 1);
                if (wait == 0) joinHint(p);
            }
            Sent s = SENT.get(p.getUUID());
            ItemStack cur = BeltSlot.get(p);
            if (s == null ? !cur.isEmpty() : s.player() != p || s.level() != p.level() || !ItemStack.matches(s.stack(), cur)) sync(p);
        }
    }

    /** Once per join, with freeLantern on: why there is no lantern on this player's belt, if something keeps it off. */
    private static void joinHint(ServerPlayer p) {
        if (!Config.get().freeLantern || p.isSpectator()) return;
        ItemStack own = BeltSlot.get(p);
        if (!own.isEmpty() && get(p).isEmpty()) {
            say(p, "taken", "Something else is worn there");
            hinted("taken");
        } else if (FreeLantern.takenOff(p) && FreeLantern.beltFree(p)) {
            p.sendOverlayMessage(Component.translatableWithFallback(TravelersLantern.MOD_ID + ".msg.off_hint",
                "Your belt lantern is off. Press %s to hang it again", Component.keybind("key." + TravelersLantern.MOD_ID + ".toggle")));
            hinted("off_hint");
        }
    }

    private static void hinted(String key) {
        hints++;
        hint = key;
    }

    /**
     * A client with the mod says so (/travelerslantern client ...): it gets the join hint, and before 1.20.5 the belts it
     * missed.
     */
    public static void hello(ServerPlayer p) {
        JOINED.putIfAbsent(p.getUUID(), HINT_DELAY);
        //? if <1.20.5 {
        /*BeltNet.hello(p);
        *///?}
    }

    public static void forget(ServerPlayer p) {
        //? if <1.20.5 {
        /*BeltNet.forget(p);
        *///?}
        SENT.remove(p.getUUID());
        WORN.remove(p.getUUID());
        JOINED.remove(p.getUUID());
    }

    public static void clear() {
        //? if <1.20.5 {
        /*BeltNet.clear();
        *///?}
        SENT.clear();
        WORN.clear();
        JOINED.clear();
        toldFree = null;
    }

    /** Death without keepInventory (Inventory.dropAll): the lantern drops with the rest. */
    public static void dropOnDeath(Player p) {
        if (!(p instanceof ServerPlayer sp)) return;
        ItemStack s = BeltSlot.get(sp);
        if (!Lanterns.is(s)) return;
        if (FreeLantern.worn(sp)) {
            FreeLantern.remove(sp);
            return;
        }
        BeltSlot.set(sp, ItemStack.EMPTY);
        drop(sp, s, true);
    }

    /** Respawn with keepInventory (or back from the End): Inventory.replaceWith copies only the inventory's own slots. */
    public static void carryOver(Player from, Player to) {
        ItemStack s = BeltSlot.get(from);
        if (Lanterns.is(s) && BeltSlot.get(to).isEmpty()) BeltSlot.set(to, s.copy());
    }
}
