package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.BeltAccessory;
import io.github.profetgit.travelerslantern.BeltSlot;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.server.Belt;
import io.github.profetgit.travelerslantern.server.FreeLantern;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Scene "elytraslot" (ModTest addon "elytraslot": Curios, Caelus, Elytra Slot): an elytra put into the Curios back slot
 * and the chest slot and taken out again must leave the lantern where it was.
 */
final class ElytraSlotScene {
    private static final int STEP = 8, STEPS = 13;
    private static final String[] PHASES = {"off_inventory", "off_belt", "on_inventory", "on_belt"};
    private static String baseline;

    private ElytraSlotScene() {
    }

    static void tick(Minecraft mc, int t) {
        BeltAccessory a = BeltAccessory.get();
        if (a == null) {
            if (t == 5) Director.check("slot", false, "no accessory installed: run with the elytraslot addon");
            return;
        }
        if (t < 5 || (t - 5) % STEP != 0) return;
        int phase = (t - 5) / STEP / STEPS, step = (t - 5) / STEP % STEPS;
        if (phase >= PHASES.length) return;
        String name = PHASES[phase];
        AbstractContainerMenu menu = mc.player.containerMenu;
        switch (step) {
            case 0 -> {
                Config.get().freeLantern = name.startsWith("on");
                server(mc, sp -> {
                    a.take(sp);
                    back(sp, ItemStack.EMPTY);
                    BeltSlot.set(sp, ItemStack.EMPTY);
                    Belt.forget(sp);
                    sp.removeTag(FreeLantern.OFF);
                    sp.removeTag(FreeLantern.WORN);
                    sp.getInventory().clearContent();
                    sp.getInventory().setItem(9, new ItemStack(Items.ELYTRA));
                    sp.getInventory().setItem(10, new ItemStack(Items.LANTERN, 2));
                    if (name.endsWith("belt")) a.insert(sp, sp.getInventory().getItem(10).split(1));
                });
            }
            case 2 -> {
                baseline = null;
                log(mc, a, name + "/start");
                for (KeyMapping k : mc.options.keyMappings) {
                    if (k.getName().contains("curios") && k.getName().contains("open")) KeyMapping.click(k.getDefaultKey());
                }
            }
            case 3, 6 -> {
                Director.check(name + "/menu_" + step, menu != mc.player.inventoryMenu, menu.getClass().getSimpleName());
                click(mc, menu, elytra(mc, menu), ContainerInput.PICKUP);
                click(mc, menu, curio(menu, "back"), ContainerInput.PICKUP);
            }
            case 4 -> {
                log(mc, a, name + "/back_in");
                click(mc, menu, curio(menu, "back"), ContainerInput.PICKUP);
                click(mc, menu, empty(mc, menu), ContainerInput.PICKUP);
            }
            case 5 -> log(mc, a, name + "/back_out");
            case 7 -> {
                log(mc, a, name + "/back_in_again");
                click(mc, menu, curio(menu, "back"), ContainerInput.QUICK_MOVE);
            }
            case 8 -> {
                log(mc, a, name + "/back_shift_out");
                mc.player.closeContainer();
            }
            // shift-clicking it out of the back slot put it on the chest: off again first
            case 9 -> click(mc, mc.player.inventoryMenu, 6, ContainerInput.QUICK_MOVE);
            case 10 -> {
                log(mc, a, name + "/chest_off");
                click(mc, mc.player.inventoryMenu, elytra(mc, mc.player.inventoryMenu), ContainerInput.QUICK_MOVE);
            }
            case 11 -> {
                log(mc, a, name + "/chest_shift_in");
                // the chest armour slot of the inventory menu
                click(mc, mc.player.inventoryMenu, 6, ContainerInput.QUICK_MOVE);
            }
            case 12 -> log(mc, a, name + "/chest_shift_out");
            default -> {
            }
        }
    }

    /** The server's side. The lantern (own slot, belt, how many) must stay as it was before the elytra was touched. */
    private static void log(Minecraft mc, BeltAccessory a, String name) {
        boolean start = name.endsWith("/start");
        Director.onServer(mc, name, sp -> {
            int inventory = Director.count(sp.getInventory().getNonEquipmentItems());
            String now = BeltSlot.get(sp) + " | " + a.worn(sp) + " | " + inventory;
            if (start) baseline = now;
            return now.equals(baseline);
        }, sp -> "own slot " + BeltSlot.get(sp) + (FreeLantern.worn(sp) ? " (free)" : "") + ", curios belt " + a.worn(sp)
            + ", curios back " + back(sp, null) + ", chest " + sp.getItemBySlot(EquipmentSlot.CHEST) + ", inventory lanterns "
            + Director.count(sp.getInventory().getNonEquipmentItems()));
    }

    /** The Curios back slot, read (set null) or written by reflection: Curios is not on every target's classpath. */
    private static ItemStack back(ServerPlayer sp, ItemStack set) {
        try {
            Class<?> api = Class.forName("top.theillusivec4.curios.api.CuriosApi");
            Object inventory = ((java.util.Optional<?>) api.getMethod("getCuriosInventory", net.minecraft.world.entity.LivingEntity.class)
                .invoke(null, sp)).orElseThrow();
            Object handler = ((java.util.Optional<?>) Class.forName("top.theillusivec4.curios.api.type.capability.ICuriosItemHandler")
                .getMethod("getStacksHandler", String.class).invoke(inventory, "back")).orElseThrow();
            Object stacks = Class.forName("top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler").getMethod("getStacks").invoke(handler);
            Class<?> dynamic = Class.forName("top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler");
            if (set != null) dynamic.getMethod("setStackInSlot", int.class, ItemStack.class).invoke(stacks, 0, set);
            return (ItemStack) dynamic.getMethod("getStackInSlot", int.class).invoke(stacks, 0);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static int curio(AbstractContainerMenu menu, String id) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            if (!s.getClass().getSimpleName().equals("CurioSlot")) continue;
            try {
                if (id.equals(s.getClass().getMethod("getIdentifier").invoke(s))) return i;
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        return -1;
    }

    private static int elytra(Minecraft mc, AbstractContainerMenu menu) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            if (s.container == mc.player.getInventory() && s.getItem().is(Items.ELYTRA) && s.getContainerSlot() < 36) return i;
        }
        return -1;
    }

    private static int empty(Minecraft mc, AbstractContainerMenu menu) {
        for (int i = 0; i < menu.slots.size(); i++) {
            Slot s = menu.slots.get(i);
            if (s.container == mc.player.getInventory() && !s.hasItem() && s.getContainerSlot() >= 9 && s.getContainerSlot() < 36) return i;
        }
        return -1;
    }

    private static void click(Minecraft mc, AbstractContainerMenu menu, int slot, ContainerInput how) {
        if (slot < 0) {
            Director.check("click", false, "slot not found in " + menu.getClass().getSimpleName());
            return;
        }
        mc.gameMode.handleContainerInput(menu.containerId, slot, 0, how, mc.player);
    }

    private static void server(Minecraft mc, java.util.function.Consumer<ServerPlayer> run) {
        var s = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        s.execute(() -> run.accept(s.getPlayerList().getPlayer(id)));
    }
}
