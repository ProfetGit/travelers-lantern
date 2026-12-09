package io.github.profetgit.travelerslantern.client;

import io.github.profetgit.travelerslantern.TravelersLantern;
import io.github.profetgit.travelerslantern.BeltAccessory;
import io.github.profetgit.travelerslantern.BeltSlot;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.Unlit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Client side. Which belt counts depends on the server: when the server has the mod (it lists /travelerslantern among its
 * commands; singleplayer always does), the belt is the server's and the key runs the command. On any other server the
 * belt is this client's own (VirtualBelt). Either way this client lights every belt lantern it sees itself
 * (DynamicLight); with smooth light off, it takes the server's light blocks, or on a server without the mod its own
 * (GhostLight).
 */
public final class BeltClient {
    private static boolean serverMod;
    /** Tests: act as a client on a server without the mod. */
    public static boolean forceClientOnly;
    /** The server keeps lanterns in an accessory slot (an older server with the mod doesn't, whatever else adds one). */
    private static boolean serverSlot;
    /** The server gives everyone a lantern; with an empty accessory slot it hangs in the mod's own. */
    private static boolean serverFree;
    /** The server keeps whether a lantern is put out; elsewhere only this client's own can be, for itself. */
    private static boolean serverFlame;
    private static boolean worldPass;
    /** The connection that was last told how this client lights lanterns, and what it was told. */
    private static Object told;
    private static boolean toldSmooth;
    /** Test hook: frames Iris's off-hand light was the belt lantern. */
    public static long irisHeld;
    /** Test hook: the colour handed to the shader pack's held light the last time. */
    public static float[] irisColor;
    public static int irisId;

    private BeltClient() {
    }

    public static void init() {
        Config.load(Minecraft.getInstance().gameDirectory.toPath());
        io.github.profetgit.profetsettings.ProfetSettings.register(TravelersLantern.MOD_ID, BeltSettings::create);
    }

    public static boolean serverHasMod() {
        return serverMod;
    }

    public static void tick(Minecraft mc) {
        ClientPacketListener c = mc.getConnection();
        //? if >=26.4 {
        /*var command = c == null ? null : ((io.github.profetgit.travelerslantern.mixin.client.CommandBoxAccessor) c.commandSuggestions())
            .travelerslantern$dispatcher().getRoot().getChild(TravelersLantern.COMMAND);
        *///?} else {
        var command = c == null ? null : c.getCommands().getRoot().getChild(TravelersLantern.COMMAND);
        //?}
        serverMod = command != null;
        serverSlot = serverMod && command.getChild(TravelersLantern.SLOT_COMMAND) != null;
        serverFree = serverMod && command.getChild(TravelersLantern.FREE_COMMAND) != null;
        serverFlame = serverMod && command.getChild(TravelersLantern.FLAME_COMMAND) != null;
        LocalPlayer p = mc.player;
        while (Keys.FLAME.consumeClick()) {
            if (p == null) continue;
            if (serverFlame) c.sendCommand(TravelersLantern.COMMAND + " " + TravelersLantern.FLAME_COMMAND);
            else VirtualBelt.toggleFlame(p);
        }
        while (Keys.TOGGLE.consumeClick()) {
            if (p == null || mc.gameMode == null) continue;
            if (keyIdle(p)) hintSlot(p);
            else if (serverMod) c.sendCommand(TravelersLantern.COMMAND);
            else VirtualBelt.toggle(mc, p);
        }
        // a server with the mod shows light blocks only to clients that don't draw the light themselves
        boolean smooth = DynamicLight.enabled();
        if (serverMod && (told != c || toldSmooth != smooth)) {
            c.sendCommand(TravelersLantern.COMMAND + " client " + (smooth ? "smooth" : "blocks"));
            told = c;
            toldSmooth = smooth;
        }
        GhostLight.tick(mc, (!serverMod || forceClientOnly) && !smooth);
        DynamicLight.tick(mc);
    }

    /**
     * The key does nothing when the lantern is worn in an accessory slot the server fills (Curios), unless that slot is
     * empty on a server that gives everyone a lantern: then the key takes the free one off and puts it back.
     */
    public static boolean keyIdle(LocalPlayer p) {
        return serverSlot && BeltAccessory.active(p) && (!serverFree || !BeltAccessory.get().worn(p).isEmpty());
    }

    /** Says once, the first time the idle key is pressed, where the lantern goes now. */
    private static void hintSlot(LocalPlayer p) {
        Config c = Config.get();
        if (c.slotHintShown) return;
        c.slotHintShown = true;
        Config.save();
        p.sendOverlayMessage(Component.translatable(TravelersLantern.MOD_ID + ".slot_hint"));
    }

    /** The lantern on this entity's belt (what lights up). */
    public static ItemStack beltOf(LivingEntity e) {
        Minecraft mc = Minecraft.getInstance();
        BeltAccessory a = BeltAccessory.get();
        if (a != null && a.has(e)) {
            ItemStack s = a.worn(e);
            // elsewhere an empty slot still leaves the server's belt or the client-only one below
            if (!s.isEmpty() || serverSlot && !serverFree) return s;
        }
        if (!serverMod && e == mc.player) return VirtualBelt.lantern(mc.player);
        ItemStack s = BeltSlot.get(e);
        return Lanterns.is(s) ? s : ItemStack.EMPTY;
    }

    /** This entity's belt lantern is put out: it hangs there and gives no light. */
    public static boolean unlit(LivingEntity e) {
        if (!Unlit.SUPPORTED) return false;
        if (serverFlame) return Unlit.marked(e);
        return Config.get().clientUnlit && e == Minecraft.getInstance().player;
    }

    /** The lantern to draw: an accessory slot can show a cosmetic one, or be set to hidden. */
    public static ItemStack lookOf(LivingEntity e) {
        if (!Config.get().showLantern) return ItemStack.EMPTY;
        BeltAccessory a = BeltAccessory.get();
        if (a != null) {
            ItemStack s = a.look(e);
            if (s != null) return s;
        }
        return beltOf(e);
    }

    /** Before 1.20.5: the server sent the belt of an entity (BeltNet). */
    public static void receive(int id, ItemStack stack) {
        Minecraft mc = Minecraft.getInstance();
        Entity e = mc.level == null ? null : mc.level.getEntity(id);
        if (e instanceof LivingEntity l) BeltSlot.set(l, stack);
    }

    /** True while the level's entities are being submitted (not the inventory preview or another GUI render). */
    public static boolean worldPass() {
        return worldPass;
    }

    public static void setWorldPass(boolean on) {
        worldPass = on;
        if (on) Swing.newFrame();
    }
}
