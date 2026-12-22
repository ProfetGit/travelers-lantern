package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.BeltLayer;
import io.github.profetgit.travelerslantern.client.Keys;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;

/**
 * The director on a server (dev/server/mp.py). -Dtravelers_lantern.demo.mp=wear: this client hangs a lantern, walks and takes
 * it off, and checks what it sees (on a vanilla server the client-only belt and light, on a modded one the server's).
 * mp=watch: this client stands by and checks that it draws the other player's lantern. The script ops the players
 * and sets the time.
 */
final class MpDirector {
    static final String ROLE = System.getProperty("travelers_lantern.demo.mp", "wear");
    static final int SECONDS = Integer.getInteger("travelers_lantern.demo.mp.seconds", 60);
    /** Players the wearer waits for (itself and any watchers) before it starts, at most two minutes. */
    static final int PLAYERS = Integer.getInteger("travelers_lantern.demo.mp.players", 1);
    /** The case runs with Curios on both sides. */
    static final boolean CURIOS = Boolean.getBoolean("travelers_lantern.demo.curios");
    /** The server gives everyone a lantern (freeLantern): nobody carries one, before or after. */
    static final boolean FREE = Boolean.getBoolean("travelers_lantern.demo.free");
    static int tick = -1, drawnAtStart, othersAtStart, startAt = -1;
    /** The script reads these lines to check the server's side. */
    static BlockPos lastLight;
    private static boolean sawUnlit;

    private MpDirector() {
    }

    static void onTick(Minecraft mc) {
        tick++;
        if (tick == 1) {
            ModTestHook.audit();
            Director.scene = 0;
            System.out.println("[bldemo] joined a server as " + ROLE + ", server mod " + BeltClient.serverHasMod());
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            Director.record();
        }
        if ("watch".equals(ROLE)) {
            if (tick == 60) othersAtStart = BeltLayer.drawnOthers;
            for (var other : mc.level.players()) if (other != mc.player && BeltClient.unlit(other)) sawUnlit = true;
            if (tick >= SECONDS * 20) {
                int n = BeltLayer.drawnOthers - othersAtStart;
                Director.check("mp", "sees_other", n > 0, n + " lanterns drawn on other players");
                int lit = io.github.profetgit.travelerslantern.client.DynamicLight.mostOthers;
                Director.check("mp", "lights_other", lit > 0, lit + " other players' lanterns lit at once by this client");
                if (serverMod(mc)) Director.check("mp", "sees_unlit", sawUnlit, "another player's lantern seen put out: " + sawUnlit);
                Director.finish();
            }
            return;
        }
        boolean serverMod = BeltClient.serverHasMod();
        // the script ops the player and gives it two lanterns first; a watcher must be in before anything happens
        if (startAt < 0) {
            if (tick >= 100 && (mc.level.players().size() >= PLAYERS || tick > 2400)) {
                startAt = tick;
                System.out.println("[bldemo] starting with " + mc.level.players().size() + " players in view");
            }
            return;
        }
        int t = tick - startAt;
        if (t == 0) {
            drawnAtStart = BeltLayer.drawnLocal;
            mc.player.getInventory().setSelectedSlot(0);
            send(mc, "tp @s 0.5 -60 0.5 -90 0");
        }
        if (t == 10) {
            if (CURIOS) check(mc, "accessory", io.github.profetgit.travelerslantern.BeltAccessory.active(mc.player), "the lantern goes in the Curios belt slot");
            if (!FREE) toggle(mc);
        }
        if (t == 40) {
            check(mc, "belt", !BeltClient.beltOf(mc.player).isEmpty(), "belt " + BeltClient.beltOf(mc.player) + ", server mod " + serverMod);
            int held = Lanterns.is(mc.player.getMainHandItem()) ? mc.player.getMainHandItem().getCount() : 0;
            // client-only: the whole stack left the hand (a shift-click); on a modded server one lantern went to the belt
            if (FREE) check(mc, "no_item", carried(mc) == 0, carried(mc) + " lantern items carried with the belt on");
            else check(mc, "hand", serverMod ? held == 1 : held == 0, held + " lanterns left in the hand");
            check(mc, "drawn", BeltLayer.drawnLocal > drawnAtStart, (BeltLayer.drawnLocal - drawnAtStart) + " draws");
            lightCheck(mc, serverMod, "light");
        }
        if (t > 50 && t < 90) Director.hold(mc.options.keyUp, true);
        if (t == 90) Director.release(mc);
        if (t == 110) {
            lightCheck(mc, serverMod, "light_moved");
            check(mc, "rebuilt", io.github.profetgit.travelerslantern.client.DynamicLight.shaderMode()
                    ? io.github.profetgit.travelerslantern.client.DynamicLight.shaderDraws > 10 : io.github.profetgit.travelerslantern.client.DynamicLight.busyTicks > 10,
                io.github.profetgit.travelerslantern.client.DynamicLight.busyTicks + " ticks rebuilt the light, "
                    + io.github.profetgit.travelerslantern.client.DynamicLight.rebuilt + " sections");
        }
        boolean flame = serverMod && io.github.profetgit.travelerslantern.Unlit.SUPPORTED;
        if (flame && (t == 112 || t == 119)) send(mc, "travelerslantern flame");
        if (flame && t == 118) {
            boolean source = io.github.profetgit.travelerslantern.client.DynamicLight.sourceOf(mc.player.getId()) != null;
            check(mc, "put_out", BeltClient.unlit(mc.player) && !source, "unlit " + BeltClient.unlit(mc.player) + ", light source " + source);
        }
        if (t == 120) toggle(mc);
        if (t == 150) {
            check(mc, "off", BeltClient.beltOf(mc.player).isEmpty(), "belt " + BeltClient.beltOf(mc.player));
            ItemStack hand = mc.player.getMainHandItem();
            if (FREE) check(mc, "nothing_back", carried(mc) == 0, carried(mc) + " lantern items carried after taking it off");
            else check(mc, "back_in_hand", Lanterns.is(hand), "hand " + hand);
            int lights = lightsNear(mc);
            check(mc, "dark", lights == 0, lights + " light blocks near the player");
            System.out.println("[bldemo] player at " + mc.player.blockPosition().toShortString());
        }
        if (t == 170) Director.finish();
    }

    private static boolean serverMod(Minecraft mc) {
        return BeltClient.serverHasMod() && io.github.profetgit.travelerslantern.Unlit.SUPPORTED;
    }

    static int carried(Minecraft mc) {
        return Director.count(mc.player.getInventory().getNonEquipmentItems()) + (Lanterns.is(mc.player.getOffhandItem()) ? 1 : 0);
    }

    /** The key, or with the Curios slot (where the key is idle) the command that moves the lantern in and out of it. */
    private static void toggle(Minecraft mc) {
        if (CURIOS) send(mc, "travelerslantern");
        else KeyMapping.click(Keys.TOGGLE.getDefaultKey());
    }

    /** This client lights its own lantern: the player and the ground beside it are lit, and no light block is involved. */
    static void lightCheck(Minecraft mc, boolean serverMod, String name) {
        float partial = io.github.profetgit.travelerslantern.Compat.partialTick(mc);
        int self = mc.getEntityRenderDispatcher().getPackedLightCoords(mc.player, partial);
        BlockPos ground = mc.player.blockPosition().relative(net.minecraft.core.Direction.NORTH, 2);
        int floor = net.minecraft.util.LightCoordsUtil.getLightCoords(mc.level, ground);
        int blocks = lightsNear(mc);
        check(mc, name, (self & 0xFFFF) >= 13 * 16 && (floor & 0xFFFF) >= 9 * 16 && blocks == 0,
            String.format(java.util.Locale.ROOT, "player lit %.2f, ground %.2f, %d light blocks on this client (server mod %b)",
                (self & 0xFFFF) / 16F, (floor & 0xFFFF) / 16F, blocks, serverMod));
        net.minecraft.world.phys.Vec3 bob = io.github.profetgit.travelerslantern.client.Swing.bobOf(mc.player.getId());
        if (bob != null) {
            BlockPos c = BlockPos.containing(bob);
            lastLight = c;
            System.out.println("[bldemo] lantern cell " + c.getX() + " " + c.getY() + " " + c.getZ() + " " + name);
        }
    }

    static BlockPos nearestLight(Minecraft mc) {
        BlockPos best = null;
        double d = 99;
        for (BlockPos p : BlockPos.betweenClosed(mc.player.blockPosition().offset(-3, -2, -3), mc.player.blockPosition().offset(3, 3, 3))) {
            if (mc.level.getBlockState(p).is(Blocks.LIGHT) && p.distSqr(mc.player.blockPosition()) < d) {
                d = p.distSqr(mc.player.blockPosition());
                best = p.immutable();
            }
        }
        return best;
    }

    static int lightsNear(Minecraft mc) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(mc.player.blockPosition().offset(-4, -3, -4), mc.player.blockPosition().offset(4, 4, 4))) {
            if (mc.level.getBlockState(p).is(Blocks.LIGHT)) n++;
        }
        return n;
    }

    static void send(Minecraft mc, String command) {
        mc.player.connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
    }

    static void check(Minecraft mc, String name, boolean pass, String detail) {
        Director.check("mp", name, pass, detail);
    }
}
