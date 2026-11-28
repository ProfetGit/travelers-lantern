package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.BeltAccessory;
import io.github.profetgit.travelerslantern.BeltSlot;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.BeltLayer;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.server.Belt;
import io.github.profetgit.travelerslantern.server.Lights;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The scenes for the Curios belt slot (ModTest addon "curios"). Every step counts every lantern there is (inventory,
 * off hand, the mod's own slot, the Curios slot, items lying around), so a lantern lost or copied fails the scene.
 */
final class CuriosScenes {
    private static int drawn, sounds;

    private CuriosScenes() {
    }

    /** /clear leaves the Curios slots alone: empties the belt slot before a scene. */
    static void reset(Minecraft mc) {
        BeltAccessory a = BeltAccessory.get();
        if (a != null) server(mc, a::take);
    }

    static void tick(Minecraft mc, int t) {
        BeltAccessory a = BeltAccessory.get();
        String p = Director.name(mc);
        if (a == null) {
            if (t == 5) Director.check("slot", false, "no accessory installed: run with the curios addon");
            return;
        }
        switch (t) {
            case 5 -> {
                Config.get().slotHintShown = false;
                Director.onServer(mc, "slot", sp -> a.has(sp), sp -> "server: belt slot " + a.has(sp) + ", client: " + a.has(mc.player));
                Director.check("slot_client", a.has(mc.player) && BeltClient.keyIdle(mc.player), "client belt slot " + a.has(mc.player));
                sounds = Belt.sounds;
            }
            case 8 -> Director.cmd(mc, "execute as " + p + " run travelerslantern");
            case 20 -> {
                expect(mc, a, "command_hangs", 2, "lantern", true);
                Director.check("hang_sound", Belt.sounds == sounds + 1, (Belt.sounds - sounds) + " sounds");
            }
            case 22 -> KeyMapping.click(Keys.TOGGLE.getDefaultKey());
            case 40 -> {
                expect(mc, a, "key_idle", 2, "lantern", true);
                Director.check("hint", Config.get().slotHintShown, "the one-time hint was shown: " + Config.get().slotHintShown);
                drawn = BeltLayer.drawnLocal;
            }
            case 70 -> {
                Director.check("drawn", BeltLayer.drawnLocal > drawn && !BeltClient.lookOf(mc.player).isEmpty(), (BeltLayer.drawnLocal - drawn) + " draws");
                Director.lightChecks(mc, "lit", false);
            }
            case 72 -> a.testHide(mc.player, true);
            case 76 -> drawn = BeltLayer.drawnLocal;
            case 92 -> {
                Director.check("hidden", BeltLayer.drawnLocal == drawn && BeltClient.lookOf(mc.player).isEmpty(),
                    (BeltLayer.drawnLocal - drawn) + " draws with the slot set to hidden");
                Director.check("hidden_still_lit", !BeltClient.beltOf(mc.player).isEmpty() && DynamicLight.active(), "light " + DynamicLight.active());
                a.testHide(mc.player, false);
                drawn = BeltLayer.drawnLocal;
            }
            case 105 -> {
                Director.check("shown_again", BeltLayer.drawnLocal > drawn, (BeltLayer.drawnLocal - drawn) + " draws");
                sounds = Belt.sounds;
            }
            // a stack of five in the slot: one stays, four come back (1 in hand + 5)
            case 108 -> server(mc, sp -> {
                a.take(sp);
                a.insert(sp, new ItemStack(Items.LANTERN, 5));
            });
            case 120 -> expect(mc, a, "stack_trimmed", 6, "lantern", true);
            // a lantern left in the mod's own slot while the Curios slot is taken goes to the inventory
            case 122 -> server(mc, sp -> BeltSlot.set(sp, new ItemStack(Items.SOUL_LANTERN)));
            case 134 -> expect(mc, a, "move_occupied", 7, "lantern", true);
            // and with the Curios slot free it moves in
            case 136 -> server(mc, sp -> {
                a.take(sp);
                BeltSlot.set(sp, new ItemStack(Items.SOUL_LANTERN));
            });
            case 150 -> {
                expect(mc, a, "move_free", 7, "soul_lantern", true);
                Director.check("silent_moves", Belt.sounds == sounds, (Belt.sounds - sounds) + " sounds from moving lanterns between slots");
                sounds = Belt.sounds;
            }
            case 152 -> Director.cmd(mc, "execute as " + p + " run travelerslantern");
            case 175 -> {
                expect(mc, a, "command_takes_off", 7, "", false);
                Director.check("off_sound", Belt.sounds == sounds + 1, (Belt.sounds - sounds) + " sounds");
                Director.check("client_off", BeltClient.beltOf(mc.player).isEmpty() && !DynamicLight.active(), "client " + BeltClient.beltOf(mc.player));
                Director.onServer(mc, "no_light", sp -> Lights.cellOf(sp.getUUID()) == null, sp -> Lights.status());
            }
            default -> {
            }
        }
    }

    /** The way a player does it: opens the Curios screen with its key and clicks the lantern stack into the belt slot. */
    static void menuTick(Minecraft mc, int t) {
        BeltAccessory a = BeltAccessory.get();
        if (a == null) {
            if (t == 5) Director.check("slot", false, "no accessory installed: run with the curios addon");
            return;
        }
        if (t == 5) {
            for (KeyMapping k : mc.options.keyMappings) {
                if (k.getName().contains("curios") && k.getName().contains("open")) KeyMapping.click(k.getDefaultKey());
            }
        }
        if (t == 25 || t == 30) {
            AbstractContainerMenu menu = mc.player.containerMenu;
            int from = -1, to = -1;
            for (int i = 0; i < menu.slots.size(); i++) {
                Slot s = menu.slots.get(i);
                if (from < 0 && s.container == mc.player.getInventory() && Lanterns.is(s.getItem())) from = i;
                if (to < 0 && s.getClass().getSimpleName().equals("CurioSlot") && !s.hasItem() && s.mayPlace(new ItemStack(Items.LANTERN))) to = i;
            }
            if (t == 25) {
                Director.still(mc, "menu_open");
                Director.check("menu_slot", menu != mc.player.inventoryMenu && from >= 0 && to >= 0,
                    "menu " + menu.getClass().getSimpleName() + ", lantern in slot " + from + ", belt slot " + to);
                target = to;
                if (from >= 0) click(mc, menu, from);
            } else if (target >= 0) {
                click(mc, menu, target);
            }
        }
        if (t == 50) {
            // two clicked in: one stays on the belt, the other goes back to the inventory
            expect(mc, a, "menu_wears", 2, "lantern", true);
            Director.check("menu_client", !BeltClient.lookOf(mc.player).isEmpty() && mc.player.containerMenu.getCarried().isEmpty(),
                "client belt " + BeltClient.lookOf(mc.player) + ", cursor " + mc.player.containerMenu.getCarried());
            Director.still(mc, "menu_worn");
        }
        if (t == 55) mc.player.closeContainer();
    }

    private static int target = -1;

    private static void click(Minecraft mc, AbstractContainerMenu menu, int slot) {
        mc.gameMode.handleContainerInput(menu.containerId, slot, 0, ContainerInput.PICKUP, mc.player);
    }

    static void deathTick(Minecraft mc, String s, int t) {
        BeltAccessory a = BeltAccessory.get();
        if (a == null) {
            if (t == 5) Director.check("slot", false, "no accessory installed: run with the curios addon");
            return;
        }
        if (t == 8) Director.cmd(mc, "execute as " + Director.name(mc) + " run travelerslantern");
        if (t == 22) expect(mc, a, "worn", 2, "lantern", true);
        if (t == 25) Director.cmd(mc, "kill " + Director.name(mc));
        // before the respawned player can pick the drops up again (40-tick pickup delay)
        if (t == 32 && s.equals("curios_death")) {
            Director.onServer(mc, "dropped", sp -> Director.droppedLanterns(sp) == 2 && total(sp, a) == 2,
                sp -> Director.droppedLanterns(sp) + " lanterns lying at the death spot, " + total(sp, a) + " in all (belt + hand)");
        }
    }

    static void deathEnd(Minecraft mc, String s) {
        BeltAccessory a = BeltAccessory.get();
        if (a == null) return;
        if (s.equals("curios_keep")) {
            expect(mc, a, "kept", 2, "lantern", true);
        } else {
            Director.onServer(mc, "none_copied", sp -> a.worn(sp).isEmpty() && BeltSlot.get(sp).isEmpty() && total(sp, a) == 2,
                sp -> "respawned: belt " + a.worn(sp) + ", own slot " + BeltSlot.get(sp) + ", " + total(sp, a) + " lanterns in all");
        }
    }

    /** The server's side: this many lanterns in all, none in the mod's own slot, and this one (or none) in the belt slot. */
    private static void expect(Minecraft mc, BeltAccessory a, String name, int total, String worn, boolean on) {
        Director.onServer(mc, name, sp -> {
            ItemStack s = a.worn(sp);
            boolean belt = on ? s.getCount() == 1 && id(s).equals(worn) : s.isEmpty();
            return belt && BeltSlot.get(sp).isEmpty() && total(sp, a) == total;
        }, sp -> "belt slot " + a.worn(sp) + ", own slot " + BeltSlot.get(sp) + ", " + total(sp, a) + " lanterns in all (want " + total + ")");
    }

    private static String id(ItemStack s) {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(s.getItem()).getPath();
    }

    private static int total(ServerPlayer sp, BeltAccessory a) {
        ItemStack off = sp.getOffhandItem(), own = BeltSlot.get(sp);
        return Director.count(sp.getInventory().getNonEquipmentItems()) + (Lanterns.is(off) ? off.getCount() : 0)
            + (Lanterns.is(own) ? own.getCount() : 0) + a.worn(sp).getCount() + Director.droppedLanterns(sp);
    }

    private static void server(Minecraft mc, Consumer<ServerPlayer> what) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> what.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }
}
