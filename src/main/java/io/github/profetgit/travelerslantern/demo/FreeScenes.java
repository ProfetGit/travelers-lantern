package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.profetsettings.ModDef;
import io.github.profetgit.travelerslantern.BeltAccessory;
import io.github.profetgit.travelerslantern.BeltSlot;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.TravelersLantern;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.BeltLayer;
import io.github.profetgit.travelerslantern.client.BeltSettings;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.server.Belt;
import io.github.profetgit.travelerslantern.server.FreeLantern;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Scenes "hidden" (showLantern off: no model, the light stays) and "free" (freeLantern: a lantern without an item, which
 * must never turn into one: take off, die, take off and die, a real soul lantern over it, switching the option off).
 */
final class FreeScenes {
    private static int drawn;
    private static int hintsBefore;

    private FreeScenes() {
    }

    static void start(Minecraft mc, String s) {
        hintsBefore = -1;
        String p = Director.name(mc);
        Director.cmd(mc, "gamerule keep_inventory false", "kill @e[type=item]", "clear " + p);
        server(mc, sp -> {
            // before 1.20.5 the belt isn't an armor slot a command can clear
            BeltSlot.set(sp, ItemStack.EMPTY);
            sp.removeTag(FreeLantern.OFF);
            sp.removeTag(FreeLantern.WORN);
        });
        if ("curios_free".equals(s)) {
            CuriosScenes.reset(mc);
            // the reset is not the player taking a lantern off; hello, as on joining: before 1.20.5 belts go only to clients that said it
            server(mc, sp -> {
                Belt.forget(sp);
                Belt.hello(sp);
            });
        }
        if ("hidden".equals(s)) Director.cmd(mc, "give " + p + " lantern 1");
        else Config.get().freeLantern = true;
    }

    static void end() {
        Config c = Config.get();
        c.freeLantern = false;
        c.showLantern = true;
        Config.save();
    }

    static void hidden(Minecraft mc, int t) {
        if (t == 2) key();
        if (t == 20) Config.get().showLantern = false;
        if (t == 24) drawn = BeltLayer.drawnLocal;
        if (t == 50) {
            float light = DynamicLight.at(mc.player.getX(), mc.player.getY() + 0.6, mc.player.getZ());
            Director.check("not_drawn", BeltLayer.drawnLocal == drawn && !BeltClient.beltOf(mc.player).isEmpty(),
                (BeltLayer.drawnLocal - drawn) + " draws while hidden, belt " + BeltClient.beltOf(mc.player));
            Director.check("still_lit", light >= 12, String.format(Locale.ROOT, "light at the hidden lantern's wearer %.2f", light));
            Director.still(mc, "hidden");
        }
        if (t == 55) {
            Config.get().showLantern = true;
            drawn = BeltLayer.drawnLocal;
        }
        if (t == 70) Director.check("drawn_again", BeltLayer.drawnLocal > drawn, (BeltLayer.drawnLocal - drawn) + " draws after showing it again");
    }

    static void free(Minecraft mc, int t) {
        String p = Director.name(mc);
        if (t == 2) drawn = BeltLayer.drawnLocal;
        if (t == 15) {
            expect(mc, "given", true, true, 0);
            Director.check("client", !BeltClient.beltOf(mc.player).isEmpty() && BeltLayer.drawnLocal > drawn && DynamicLight.active(),
                "client sees " + BeltClient.beltOf(mc.player) + ", " + (BeltLayer.drawnLocal - drawn) + " draws");
            Director.still(mc, "free");
        }
        if (t == 17) key();
        if (t == 30) expect(mc, "key_off", false, false, 0);
        if (t == 32) key();
        if (t == 45) expect(mc, "key_on", true, true, 0);
        if (t == 47) Director.cmd(mc, "kill " + p);
        if (t == 75) expect(mc, "death_no_drop", true, true, 0);
        if (t == 77) key();
        if (t == 90) Director.cmd(mc, "kill " + p);
        if (t == 115) expect(mc, "off_survives_death", false, false, 0);
        if (t == 117) Director.cmd(mc, "give " + p + " soul_lantern 1");
        if (t == 125) key();
        if (t == 138) {
            expect(mc, "own_lantern", true, false, 0);
            Director.onServer(mc, "own_soul", sp -> BeltSlot.get(sp).is(Items.SOUL_LANTERN), sp -> "belt " + BeltSlot.get(sp));
        }
        if (t == 140) key();
        if (t == 153) expect(mc, "own_back", false, false, 1);
        // hands empty again: the key brings the free one back
        if (t == 155) Director.cmd(mc, "clear " + p);
        if (t == 160) key();
        if (t == 173) expect(mc, "free_again", true, true, 0);
        if (t == 175) Director.cmd(mc, "travelerslantern free false");
        if (t == 195) {
            expect(mc, "switched_off", false, false, 0);
            Director.check("client_gone", BeltClient.beltOf(mc.player).isEmpty(), "client belt " + BeltClient.beltOf(mc.player));
        }
        if (t == 197) Director.cmd(mc, "travelerslantern free true");
        if (t == 212) expect(mc, "switched_on", true, true, 0);
        // taken off with the key, then the option switched off and on in the settings screen: the lantern comes back
        if (t == 214) key();
        if (t == 227) expect(mc, "key_off_again", false, false, 0);
        if (t == 229) {
            BeltSettings.setFree(false);
            BeltSettings.setFree(true);
        }
        if (t == 244) expect(mc, "option_reoffers", true, true, 0);
        if (t == 246) presets();
        // the join hint: leaving forgets the player, and the mod's client says hello again on joining
        if (t == 248) key();
        if (t == 261) rejoin(mc);
        if (t == 340) hint(mc, "hint_off", 1, "off_hint");
        if (t == 342) mc.player.connection.sendCommand(TravelersLantern.COMMAND + " client smooth");
        if (t == 420) hint(mc, "hint_once", 1, "off_hint");
        if (t == 422) {
            server(mc, sp -> BeltSlot.set(sp, new ItemStack(Items.STICK)));
            rejoin(mc);
        }
        if (t == 500) {
            hint(mc, "hint_taken", 2, "taken");
            server(mc, sp -> BeltSlot.set(sp, ItemStack.EMPTY));
            Director.cmd(mc, "gamemode spectator " + p);
        }
        if (t == 505) rejoin(mc);
        if (t == 585) {
            hint(mc, "hint_not_spectator", 2, "taken");
            Director.cmd(mc, "gamemode survival " + p, "travelerslantern free false");
        }
        if (t == 590) rejoin(mc);
        if (t == 670) hint(mc, "hint_not_when_option_off", 2, "taken");
    }

    private static void rejoin(Minecraft mc) {
        server(mc, sp -> {
            Belt.forget(sp);
            if (hintsBefore < 0) hintsBefore = Belt.hints;
            // sent only now: the server may handle a packet before a task queued earlier
            mc.execute(() -> mc.player.connection.sendCommand(TravelersLantern.COMMAND + " client smooth"));
        });
    }

    private static void hint(Minecraft mc, String name, int count, String key) {
        Director.onServer(mc, name, sp -> Belt.hints - hintsBefore == count && key.equals(Belt.hint),
            sp -> (Belt.hints - hintsBefore) + " join hints (want " + count + "), the last " + Belt.hint);
    }

    /** Every Quick setup button, picked the way the settings screen picks it, leaves "Show lantern" and "No item needed" alone. */
    private static void presets() {
        ModDef m = BeltSettings.create();
        Runnable restore = m.snapshot.get();
        List<String> wrong = new ArrayList<>();
        for (ModDef.Preset p : m.presets) {
            BeltSettings.setFree(true);
            Config.get().showLantern = false;
            m.applyPreset(p);
            if (!Config.get().freeLantern || Config.get().showLantern || m.currentPreset() == null) {
                wrong.add(p.name() + ": free " + Config.get().freeLantern + ", shown " + Config.get().showLantern + ", current " + m.currentPreset());
            }
        }
        restore.run();
        Director.check("presets_keep", m.presets.size() == 3 && wrong.isEmpty(),
            m.presets.size() + " presets picked with free on and the lantern hidden; changed: " + wrong);
    }

    /** With Curios: the free lantern stays out of the Curios slot, and a real one there replaces it. */
    static void curios(Minecraft mc, int t) {
        BeltAccessory a = BeltAccessory.get();
        if (a == null) {
            if (t == 5) Director.check("slot", false, "no accessory installed: run with the curios addon");
            return;
        }
        if (t == 15) {
            expect(mc, "given", true, true, 0);
            slot(mc, "slot_empty", false);
            Director.check("client", !BeltClient.beltOf(mc.player).isEmpty(), "client sees " + BeltClient.beltOf(mc.player));
            Director.still(mc, "curios-free");
        }
        if (t == 17) key();
        if (t == 30) expect(mc, "key_off", false, false, 0);
        if (t == 32) key();
        if (t == 45) expect(mc, "key_on", true, true, 0);
        if (t == 47) server(mc, sp -> a.insert(sp, new ItemStack(Items.SOUL_LANTERN)));
        if (t == 62) {
            expect(mc, "real_replaces", true, false, 0);
            slot(mc, "slot_full", true);
            Director.check("client_real", BeltClient.beltOf(mc.player).is(Items.SOUL_LANTERN), "client sees " + BeltClient.beltOf(mc.player));
        }
        if (t == 64) server(mc, a::take);
        // taken out some other way than the key (the Curios screen): that is taking it off, no free one behind its back
        if (t == 80) {
            expect(mc, "taken_stays_off", false, false, 0);
            slot(mc, "slot_empty_again", false);
        }
        if (t == 82) key();
        if (t == 95) expect(mc, "free_back", true, true, 0);
        if (t == 97) Director.cmd(mc, "travelerslantern free false");
        if (t == 115) {
            expect(mc, "switched_off", false, false, 0);
            Director.check("client_gone", BeltClient.beltOf(mc.player).isEmpty(), "client sees " + BeltClient.beltOf(mc.player));
        }
    }

    private static void slot(Minecraft mc, String name, boolean full) {
        Director.onServer(mc, name, sp -> !BeltAccessory.get().worn(sp).isEmpty() == full, sp -> "Curios belt slot: " + BeltAccessory.get().worn(sp));
    }

    private static void key() {
        KeyMapping.click(Keys.TOGGLE.getDefaultKey());
    }

    /** The server's belt, whether it's the free one, and how many real lanterns exist (carried or lying around). */
    private static void expect(Minecraft mc, String name, boolean worn, boolean free, int items) {
        Director.onServer(mc, name, sp -> !Belt.get(sp).isEmpty() == worn && FreeLantern.worn(sp) == free && items(sp) == items,
            sp -> "belt " + Belt.get(sp) + ", free " + FreeLantern.worn(sp) + ", " + items(sp) + " lantern items (want " + items + ")");
    }

    private static int items(ServerPlayer sp) {
        int n = Director.droppedLanterns(sp);
        for (var s : sp.getInventory().getNonEquipmentItems()) if (Lanterns.is(s)) n += s.getCount();
        if (Lanterns.is(sp.getOffhandItem())) n += sp.getOffhandItem().getCount();
        return n;
    }

    private static void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> run) {
        var s = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        s.execute(() -> run.accept(s.getPlayerList().getPlayer(id)));
    }
}
