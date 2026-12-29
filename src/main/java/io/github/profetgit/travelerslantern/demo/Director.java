package io.github.profetgit.travelerslantern.demo;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.TravelersLantern;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.BeltLayer;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import io.github.profetgit.travelerslantern.client.Swing;
import io.github.profetgit.travelerslantern.server.Belt;
import io.github.profetgit.travelerslantern.server.Lights;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Dev-only scene director and check runner; does nothing unless the JVM runs with -Dtravelers_lantern.demo=<dir> (ModTest).
 * In the flat demo world (surface y -10) the real player hangs a lantern with the real key, walks, sprints, jumps,
 * turns and sneaks with the real movement keys, while a side-on camera follows (the player stays the camera entity,
 * so its movement reaches the server as usual). Every frame's swing is logged to <dir>/<scene>/timing.txt (and saved
 * as a PNG with frames on); the checks go to <dir>/results.json.
 */
public final class Director {
    private static final String DIR = System.getProperty("travelers_lantern.demo");
    public static final boolean ACTIVE = DIR != null;
    static final Path OUT = Path.of(ACTIVE ? DIR : ".");
    static final String[] SCENES = System.getProperty("travelers_lantern.demo.scenes", "hang,walk").split(",");
    static final boolean FRAMES = !"false".equals(System.getProperty("travelers_lantern.demo.frames"));
    /** Camera: side (the lantern's side, square to the walk), front (a 3/4 view from ahead), back. */
    static final String CAM = System.getProperty("travelers_lantern.demo.cam", "side");
    static final ExecutorService WRITER = Executors.newFixedThreadPool(4, r -> {
        Thread t = new Thread(r, "travelers_lantern-demo-writer");
        t.setDaemon(true);
        return t;
    });
    static final int G = -10;
    static final java.util.List<Float> stepLight = new java.util.ArrayList<>();
    /** Scenes played at midnight, where the lantern's light is at full strength. */
    static final java.util.Set<String> NO_FALLBACK = java.util.Set.of("light", "step", "wall_light", "climb", "body");
    static final java.util.Set<String> NIGHT = java.util.Set.of("light", "step", "idle", "curios", "hidden", "free", "wall_light", "mine", "climb", "look", "calmcell", "nohook", "hookstall", "colorlight", "emptymodel", "body", "unlit", "lightperf", "shaderlook", "packswitch", "create", "leftover");
    /** Flicker: per tick, the biggest change of the lantern's light at fixed ground corners around the start spot. */
    static final java.util.List<Float> flicker = new java.util.ArrayList<>();
    static float[] flickerPrev;
    static int flickerFlips;

    /**
     * Samples the lantern's light on the ground 1..5 blocks around the player, at points that move with the player and
     * turn with its body (Sodium's per-face path and the plain one): walking straight on, nothing there should jump.
     */
    static void sampleFlicker(Minecraft mc) {
        float[] now = new float[2 * 11 * 11];
        int k = 0;
        double yaw = Math.toRadians(mc.player.yBodyRot), c = Math.cos(yaw), sn = Math.sin(yaw);
        for (int a = -5; a <= 5; a++) for (int b = -5; b <= 5; b++) {
            double x = mc.player.getX() + a * c - b * sn, z = mc.player.getZ() + a * sn + b * c;
            now[k++] = DynamicLight.atFace(x, G + 1, z, 0, 1, 0);
            now[k++] = DynamicLight.at(x, G + 1.05, z);
        }
        if (flickerPrev != null) {
            float worst = 0;
            for (int i = 0; i < now.length; i++) worst = Math.max(worst, Math.abs(now[i] - flickerPrev[i]));
            // a flip: a corner jumping by 2+ levels one way and straight back the next tick
            if (flicker.size() >= 1 && flickerPrevDelta != null) {
                for (int i = 0; i < now.length; i++) {
                    float d = now[i] - flickerPrev[i], p = flickerPrevDelta[i];
                    if (Math.abs(d) >= 2 && Math.abs(p) >= 2 && d * p < 0) flickerFlips++;
                }
            }
            float[] delta = new float[now.length];
            for (int i = 0; i < now.length; i++) delta[i] = now[i] - flickerPrev[i];
            flickerPrevDelta = delta;
            flicker.add(worst);
        }
        flickerPrev = now;
    }
    static float[] flickerPrevDelta;

    static void flickerCheck(String name, int from) {
        float worst = 0;
        for (int i = from; i < flicker.size(); i++) worst = Math.max(worst, flicker.get(i));
        check(name, worst <= 3 && flickerFlips == 0, String.format(Locale.ROOT,
            "biggest change of the light at a ground corner in one tick %.2f, %d back-and-forth flips of 2+ levels", worst, flickerFlips));
    }
    static int tick = -1, scene = -1, sceneTick, frame;
    static boolean recording, done, stopped, hudHidden;
    static final AtomicInteger pending = new AtomicInteger();
    static long drainUntil;
    static final List<String> timing = new ArrayList<>();
    static final List<String> results = Collections.synchronizedList(new ArrayList<>());
    /** Largest and last rod angle from straight down (degrees) and largest twist, per scene. */
    static double maxAngle, lastAngle, maxTwist, walkAngle, restLo, restHi, restSpread;
    static int drawnAtStart;
    static long busyAtStart, busyAtWalkEnd;
    static int clinksAtStart, impactsAtStart;
    static final List<String> colourLog = new ArrayList<>();
    static final List<float[]> colourSeen = new ArrayList<>();
    static final List<Integer> colourIds = new ArrayList<>();
    /**
     * Smoothness of the swing, in the wearer's frame, per rendered frame: the angle the rod moved (degrees) over the
     * simulation time that passed, its change in speed, and the frames where it moved more than a person can follow.
     */
    static double pdx, pdy, pdz, plen, prevT = Double.NaN, prevOmega, maxOmega, maxAlpha, maxStep;
    static int snaps, smoothFrames, maxStepTick;
    /** A rod that moves more than this in one frame (1200 degrees a second at 60 fps) reads as a teleport. */
    static final double SNAP_DEG = 20;
    static final java.util.Set<String> SMOOTH = java.util.Set.of("walk", "sprint", "jump", "turn", "sneak", "dodge", "stop");
    static final double MAX_OMEGA = Double.parseDouble(System.getProperty("travelers_lantern.demo.maxOmega", "700"));

    private Director() {
    }

    public static void onTick(Minecraft mc) {
        if (done) {
            if (!stopped && (pending.get() == 0 || System.currentTimeMillis() > drainUntil)) {
                stopped = true;
                System.out.println("[bldemo] done" + (pending.get() > 0 ? ", " + pending.get() + " frames not written" : ""));
                mc.stop();
            }
            return;
        }
        if (mc.gui.screen() instanceof DeathScreen && mc.player != null) {
            mc.player.respawn();
            mc.gui.setScreen(null);
        }
        //? if >=26.3 {
        if (PreviewShots.titleTick(mc)) return;
        //?}
        if (mc.level == null || mc.player == null) return;
        if (mc.getSingleplayerServer() == null) {
            MpDirector.onTick(mc);
            return;
        }
        tick++;
        if (!hudHidden) hud(mc, true);
        if (tick == 10) setup(mc);
        if (tick < 80) return;
        if (scene < 0 || sceneTick >= length(SCENES[scene])) {
            if (scene >= 0) {
                release(mc);
                finishScene(mc, SCENES[scene]);
                if (recording) stopRecording();
            }
            if (++scene >= SCENES.length) {
                finish();
                return;
            }
            sceneTick = -1;
            maxAngle = lastAngle = maxTwist = walkAngle = restSpread = 0;
            prevT = Double.NaN;
            prevOmega = maxOmega = maxAlpha = maxStep = 0;
            snaps = smoothFrames = 0;
            restLo = 999;
            restHi = -999;
            drawnAtStart = BeltLayer.drawnLocal;
            startScene(mc, SCENES[scene]);
            record();
            System.out.println("[bldemo] scene " + SCENES[scene]);
        }
        sceneTick++;
        tickScene(mc, SCENES[scene], sceneTick);
    }

    private static boolean clinksWere;

    static void setup(Minecraft mc) {
        ModTestHook.audit();
        cmd(mc, ModTestHook.commands().toArray(String[]::new));
        // Forge 1.21.1 runs --quickPlaySingleplayer before it starts its event bus, so the world's first datapack load
        // fires AddReloadListenerEvent into a stopped bus: no LootModifierManager, every loot table throws (no death
        // drops). Worlds opened from the menu load after the bus starts. A /reload gives Forge its reload event.
        var platform = io.github.profetgit.travelerslantern.platform.Platform.get();
        if ("forge".equals(platform != null ? platform.loader() : TravelersLantern.loader())) cmd(mc, "reload");
        String p = name(mc);
        cmd(mc, "gamerule advance_time false", "gamerule advance_weather false", "gamerule spawn_mobs false", "gamerule spawn_monsters false",
            "gamerule send_command_feedback false", "gamerule immediate_respawn true", "time set 6000", "weather clear", "difficulty peaceful",
            "gamemode survival " + p, "kill @e[type=!player]", "clear " + p, "give " + p + " lantern 2",
            "tp " + p + " 0.5 " + (G + 1) + " 0.5 -90 0");
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.player.getInventory().setSelectedSlot(0);
        EpicFightProbe.combatModel();
    }

    static int length(String s) {
        return switch (s) {
            case "hang", "off" -> 40;
            case "idle", "turn", "sneak", "fp" -> 90;
            case "walk", "light" -> 110;
            case "sprint", "jump" -> 120;
            case "stop", "dodge" -> 100;
            case "extra" -> 230;
            case "blocklight" -> 300;
            case "body" -> 110;
            case "wall_light" -> WallLight.LENGTH;
            case "mine" -> MineScene.LENGTH;
            case "climb" -> ClimbScene.LENGTH;
            case "nohook" -> NoHookScene.LENGTH;
            case "hookstall" -> HookStallScene.LENGTH;
            case "lightperf" -> LightPerfScene.LENGTH;
            case "shaderlook" -> ShaderLookScene.LENGTH;
            case "packswitch" -> PackSwitchScene.LENGTH;
            case "colorlight" -> ColorScene.LENGTH;
            case "create" -> CreateScene.LENGTH;
            case "leftover" -> LeftoverScene.LENGTH;
            case "crumbday" -> CrumbDayScene.LENGTH;
            case "emptymodel" -> EmptyModelScene.LENGTH;
            case "unlit" -> UnlitScene.LENGTH;
            case "look" -> LookScene.LENGTH;
            case "calmcell" -> CalmCellScene.LENGTH;
            case "mute" -> 120;
            case "colours" -> 66;
            case "settings" -> 130;
            case "hidden" -> 80;
            case "free" -> 680;
            //? if >=26.3 {
            case "previews" -> PreviewShots.length();
            // the last scene: it leaves the world and ends the run itself
            case "title" -> Integer.MAX_VALUE;
            //?}
            case "step" -> 70;
            case "wall" -> 110;
            case "crawl" -> 80;
            case "death", "keep", "curios_death", "curios_keep" -> 90;
            case "curios" -> 190;
            case "curios_menu" -> 80;
            case "elytraslot" -> 440;
            case "curios_free" -> 125;
            default -> 60;
        };
    }

    static void startScene(Minecraft mc, String s) {
        String p = name(mc);
        // every scene starts from the same spot, facing east, standing still
        cmd(mc, "tp " + p + " 0.5 " + (G + 1) + " 0.5 -90 0", "time set " + (NIGHT.contains(s) ? 18000 : 6000));
        flicker.clear();
        flickerPrev = null;
        // a 1-block ledge ahead to jump onto (removed again when the scene ends)
        if ("step".equals(s)) {
            cmd(mc, "fill 3 " + (G + 1) + " -4 9 " + (G + 1) + " 4 minecraft:stone");
            stepLight.clear();
        }
        mc.player.setYRot(-90);
        mc.player.setYHeadRot(-90);
        mc.player.yBodyRot = -90;
        // a one-block-wide tunnel to rub along, or a ceiling that makes the player crawl (both removed at the end)
        if ("wall".equals(s)) {
            for (int z = -1; z <= 1; z += 2) cmd(mc, "fill -2 " + (G + 1) + " " + z + " 20 " + (G + 3) + " " + z + " minecraft:stone");
        }
        if ("crawl".equals(s)) cmd(mc, "fill -2 " + (G + 2) + " -1 20 " + (G + 2) + " 1 minecraft:stone");
        if ("extra".equals(s)) ExtraDraw.start();
        if ("blocklight".equals(s)) CaveScenes.start(mc);
        if ("body".equals(s)) CaveScenes.startBody(mc);
        if ("wall_light".equals(s)) WallLight.start(mc);
        if ("mine".equals(s)) MineScene.start(mc);
        if ("climb".equals(s)) ClimbScene.start(mc);
        if ("nohook".equals(s)) NoHookScene.start(mc);
        if ("hookstall".equals(s)) HookStallScene.start(mc);
        if ("lightperf".equals(s)) LightPerfScene.start(mc);
        if ("shaderlook".equals(s)) ShaderLookScene.start(mc);
        if ("packswitch".equals(s)) PackSwitchScene.start(mc);
        if ("colorlight".equals(s)) ColorScene.start(mc);
        if ("create".equals(s)) CreateScene.start(mc);
        if ("leftover".equals(s)) LeftoverScene.start(mc);
        if ("crumbday".equals(s)) CrumbDayScene.start(mc);
        if ("emptymodel".equals(s)) EmptyModelScene.start(mc);
        if ("unlit".equals(s)) UnlitScene.start(mc);
        if ("look".equals(s)) LookScene.start();
        if ("calmcell".equals(s)) CalmCellScene.start(mc);
        if ("hidden".equals(s) || "free".equals(s) || "curios_free".equals(s)) FreeScenes.start(mc, s);
        if (s.startsWith("curios") && !"curios_free".equals(s)) {
            CuriosScenes.reset(mc);
            cmd(mc, "gamerule keep_inventory " + "curios_keep".equals(s), "kill @e[type=item]", "clear " + p, "give " + p + " lantern 2");
        }
        if ("keep".equals(s) || "death".equals(s)) {
            // a known inventory: two lanterns in hand, nothing on the belt, no drops lying around
            cmd(mc, "gamerule keep_inventory " + "keep".equals(s), "kill @e[type=item]", "clear " + p, "item replace entity " + p + " armor.body with air",
                "give " + p + " lantern 2");
        }
    }

    static void tickScene(Minecraft mc, String s, int t) {
        var o = mc.options;
        if ("idle".equals(s) || "light".equals(s)) {
            if (t == 0) flickerFlips = 0;
            sampleFlicker(mc);
        }
        switch (s) {
            case "hang", "off" -> {
                if (t == 2) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
            }
            case "walk" -> hold(o.keyUp, t < 60);
            case "wall" -> {
                // walk into one wall, then the other, then stand against it
                float yaw = -90 + (t >= 35 && t < 60 ? -40 : 40);
                mc.player.setYRot(yaw);
                mc.player.setYHeadRot(yaw);
                hold(o.keyUp, t >= 5 && t < 80);
                if (t == 5) resetGround();
            }
            case "crawl" -> {
                hold(o.keyUp, t >= 30 && t < 60);
                // after the drop into the crawl, which carries the whole lantern down with the hip
                if (t == 25) resetGround();
            }
            case "light" -> {
                hold(o.keyUp, t < 60);
                if (t == 0) busyAtStart = DynamicLight.busyTicks;
                // the lantern still settles for a moment after the stop; count from when it hangs still
                if (t == 95) busyAtWalkEnd = DynamicLight.busyTicks;
            }
            case "step" -> {
                hold(o.keyUp, t < 32);
                hold(o.keyJump, t >= 8 && t < 12);
                // the lantern's light on the ledge's top face (Sodium's per-face path), where the player climbs on:
                // the mean over the corners of a 5x5 patch, so a sweep across the surface counts as smooth
                float sum = 0;
                for (int x = 3; x <= 7; x++) for (int z = -2; z <= 2; z++) sum += DynamicLight.atFace(x, G + 2, z, 0, 1, 0);
                // not the first ticks: the scene's teleport snaps the light onto the player, which is no step
                if (t >= 3) stepLight.add(sum / 25);
            }
            case "sprint" -> {
                hold(o.keyUp, t < 60);
                hold(o.keySprint, t < 60);
            }
            case "jump" -> {
                hold(o.keyUp, t < 70);
                hold(o.keySprint, t < 70);
                hold(o.keyJump, t < 70 && t % 14 < 2);
            }
            case "turn" -> {
                // a quick half turn, a pause, and a quick turn back
                float yaw = -90 + 180 * Mth.clamp((t - 10) / 5F, 0, 1) - 180 * Mth.clamp((t - 50) / 5F, 0, 1);
                mc.player.setYRot(yaw);
                mc.player.setYHeadRot(yaw);
            }
            case "fp" -> {
                // third person, then first person while walking on: the light must keep up with the player
                if (t == 20) mc.options.setCameraType(CameraType.FIRST_PERSON);
                hold(o.keyUp, t >= 30 && t < 70);
                if (t == 80) {
                    Vec3 src = DynamicLight.sourceOf(mc.player.getId());
                    double off = src == null ? 99 : src.distanceTo(mc.player.position().add(0, mc.player.getBbHeight() * 0.32, 0));
                    check("fp_follows", off < 0.8, src == null ? "no light source" : String.format(Locale.ROOT,
                        "light %.2f blocks from the hip after walking in first person", off));
                }
                if (t == 85) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            }
            case "sneak" -> {
                hold(o.keyShift, t > 8 && t < 70);
                hold(o.keyUp, t > 14 && t < 60);
                if (t == 6) EpicFightProbe.sample(mc, false);
                if (t == 66) EpicFightProbe.sample(mc, true);
                if (t == 6) still(mc, "stand");
                if (t == 40) still(mc, "crouch_walk");
                if (t == 66) still(mc, "crouch");
            }
            case "stop" -> hold(o.keyUp, t < 40);
            case "mute" -> {
                if (t == 0) {
                    Config.get().clinkVolume = 0;
                    clinksAtStart = Swing.clinksPlayed;
                    impactsAtStart = Swing.impacts;
                }
                hold(o.keyUp, t < 90);
                hold(o.keySprint, t < 90);
                hold(o.keyJump, t < 90 && t % 10 < 2);
            }
            case "colours" -> {
                // each kind of lantern hung on the belt in turn (and taken off again); what the shader's held light gets is read once it hangs
                String[] kinds = {"soul_lantern", "copper_lantern", "waxed_oxidized_copper_lantern", "lantern"};
                if (t == 0 && !BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
                int k = (t - 2) / 14, at = (t - 2) % 14;
                if (t >= 2 && k < kinds.length) {
                    if (at == 0) cmd(mc, "clear " + name(mc), "give " + name(mc) + " minecraft:" + kinds[k]);
                    if (at == 3) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
                    if (at == 11) {
                        float[] ic = BeltClient.irisColor;
                        colourLog.add(kinds[k] + (ic == null ? " none" : String.format(Locale.ROOT, " %.2f %.2f %.2f id %d", ic[0], ic[1], ic[2], BeltClient.irisId)));
                        colourSeen.add(ic == null ? null : ic.clone());
                        colourIds.add(BeltClient.irisId);
                    }
                    if (at == 12) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
                }
            }
            case "settings" -> {
                if (t == 5) mc.gui.setScreen(io.github.profetgit.travelerslantern.ConfigHook.create(null));
                if (t == 30) {
                    var hub = mc.gui.screen() instanceof io.github.profetgit.profetsettings.ProfetSettingsScreen h ? h : null;
                    String sel = hub == null ? String.valueOf(mc.gui.screen()) : hub.debugSelected().id;
                    check("screen_opens", TravelersLantern.MOD_ID.equals(sel), "settings screen shows " + sel);
                    if (hub == null) break;
                    var all = hub.debugSelected().all();
                    check("rows", all.size() == 9 && all.stream().noneMatch(r -> r.label.contains("travelers_lantern") || r.desc.contains("travelers_lantern") || r.desc.startsWith("Format error")),
                        all.size() + " rows: " + all.stream().map(r -> r.label).toList());
                }
                if (t == 31) {
                    String r;
                    try {
                        r = net.minecraft.locale.Language.getInstance().getOrDefault(null);
                    } catch (Throwable e) {
                        r = "threw " + e;
                    }
                    check("null_key", !String.valueOf(r).contains("startsWith"), "lookup of a null key gave " + r);
                }
                if (t == 36) still(mc, "screen");
                if (t == 62) still(mc, "changed");
                if (t == 38 && mc.gui.screen() instanceof io.github.profetgit.profetsettings.ProfetSettingsScreen hub) hub.debugRevealRow("clinks");
                if (t == 48 && mc.gui.screen() instanceof io.github.profetgit.profetsettings.ProfetSettingsScreen hub) {
                    clinksWere = Config.get().clinks;
                    click(hub, hub.debugPoint("clinks", -1f));
                }
                if (t == 52) {
                    check("switch_saves", Config.get().clinks != clinksWere && savedConfig(mc).contains("\"clinks\": " + !clinksWere),
                        "clinks " + clinksWere + " -> " + Config.get().clinks);
                }
                if (t == 64) {
                    Config.get().clinks = clinksWere;
                    Config.save();
                }
                if (t >= 66 && io.github.profetgit.travelerslantern.Unlit.SUPPORTED) keyRows(mc, t);
                if (t == 124) mc.gui.setScreen(null);
            }
            //? if >=26.3 {
            case "previews" -> PreviewShots.tick(mc, t);
            case "title" -> {
                if (t == 2) PreviewShots.leave(mc);
            }
            //?}
            case "dodge" -> {
                // sprint, then sudden turns, a sneak and a jump: every kind of hook movement in one go
                hold(o.keyUp, t < 80);
                hold(o.keySprint, t < 50);
                hold(o.keyShift, t >= 36 && t < 46);
                hold(o.keyJump, t >= 24 && t < 27);
                float yaw = -90 + 100 * Mth.clamp((t - 14) / 2F, 0, 1) - 190 * Mth.clamp((t - 50) / 2F, 0, 1);
                mc.player.setYRot(yaw);
                mc.player.setYHeadRot(yaw);
            }
            case "death", "keep" -> {
                if (t == 2) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
                if (t == 25) cmd(mc, "kill " + name(mc));
                // before the respawned player can pick the drops up again (40-tick pickup delay)
                if (t == 32 && s.equals("death")) onServer(mc, "dropped", sp -> droppedLanterns(sp) >= 2, sp -> droppedLanterns(sp) + " lanterns lying at the death spot (belt + hand)");
            }
            case "extra" -> ExtraDraw.tick(mc, t);
            case "blocklight" -> CaveScenes.tick(mc, t);
            case "body" -> CaveScenes.tickBody(mc, t);
            case "wall_light" -> WallLight.tick(mc, t);
            case "mine" -> MineScene.tick(mc, t);
            case "climb" -> ClimbScene.tick(mc, t);
            case "nohook" -> NoHookScene.tick(mc, t);
            case "hookstall" -> HookStallScene.tick(mc, t);
            case "lightperf" -> LightPerfScene.tick(mc, t);
            case "shaderlook" -> ShaderLookScene.tick(mc, t);
            case "packswitch" -> PackSwitchScene.tick(mc, t);
            case "colorlight" -> ColorScene.tick(mc, t);
            case "create" -> CreateScene.tick(mc, t);
            case "leftover" -> LeftoverScene.tick(mc, t);
            case "crumbday" -> CrumbDayScene.tick(mc, t);
            case "emptymodel" -> EmptyModelScene.tick(mc, t);
            case "unlit" -> UnlitScene.tick(mc, t);
            case "look" -> LookScene.tick(mc, t);
            case "calmcell" -> CalmCellScene.tick(mc, t);
            case "hidden" -> FreeScenes.hidden(mc, t);
            case "free" -> FreeScenes.free(mc, t);
            case "curios_free" -> FreeScenes.curios(mc, t);
            case "curios" -> CuriosScenes.tick(mc, t);
            case "curios_menu" -> CuriosScenes.menuTick(mc, t);
            case "elytraslot" -> ElytraSlotScene.tick(mc, t);
            case "curios_death", "curios_keep" -> CuriosScenes.deathTick(mc, s, t);
            default -> {
            }
        }
        if ((s.equals("walk") || s.equals("sprint") || s.equals("jump")) && t > 10 && t < 60) walkAngle = Math.max(walkAngle, lastAngle);
    }

    private static void resetGround() {
        io.github.profetgit.travelerslantern.client.Swing.maxLift = 0;
        io.github.profetgit.travelerslantern.client.Swing.groundHits = 0;
    }

    private static String ground() {
        return String.format(Locale.ROOT, "ground check moved the weight up %d times, at most %.3f blocks in one step; rod up to %.1f deg",
            io.github.profetgit.travelerslantern.client.Swing.groundHits, io.github.profetgit.travelerslantern.client.Swing.maxLift, maxAngle);
    }

    private static void click(io.github.profetgit.profetsettings.ProfetSettingsScreen hub, int[] p) {
        if (p == null) return;
        hub.debugPress(p[0], p[1]);
        hub.debugRelease(p[0], p[1]);
    }

    private static void keyRows(Minecraft mc, int t) {
        if (!(mc.gui.screen() instanceof io.github.profetgit.profetsettings.ProfetSettingsScreen hub)) {
            if (t == 122) check("key_screen_stays", false, "settings screen closed: " + mc.gui.screen());
            return;
        }
        if (t == 66) hub.debugRevealRow("keyToggle");
        if (t == 72) {
            String toggle = hub.debugButtonLabel("keyToggle"), flame = hub.debugButtonLabel("keyFlame");
            check("key_rows", "B".equalsIgnoreCase(toggle) && flame != null && Keys.FLAME.isUnbound(), "toggle " + toggle + ", flame " + flame);
            still(mc, "keys");
        }
        if (t == 74) click(hub, hub.debugPoint("keyToggle", -1f));
        if (t == 80) {
            check("key_capture", hub.debugCapturing(), "button says " + hub.debugButtonLabel("keyToggle"));
            still(mc, "capture");
        }
        if (t == 82) {
            hub.debugKey(InputConstants.KEY_K);
            check("key_binds", !hub.debugCapturing() && Keys.TOGGLE.saveString().equals("key.keyboard.k"), Keys.TOGGLE.saveString());
            check("key_persists", savedOption(mc, "key.travelers_lantern.toggle").equals("key.keyboard.k"), "options.txt: " + savedOption(mc, "key.travelers_lantern.toggle"));
        }
        if (t == 84) {
            // what the Controls screen does with a new key
            Keys.TOGGLE.setKey(InputConstants.getKey("key.keyboard.j"));
            KeyMapping.resetMapping();
        }
        if (t == 88) check("key_follows_game", "J".equalsIgnoreCase(hub.debugButtonLabel("keyToggle")), "row shows " + hub.debugButtonLabel("keyToggle"));
        if (t == 90) click(hub, hub.debugPoint("keyToggle", -1f));
        if (t == 92) {
            hub.debugKey(InputConstants.KEY_ESCAPE);
            check("key_esc_unbinds", mc.gui.screen() == hub && Keys.TOGGLE.isUnbound(), Keys.TOGGLE.saveString());
        }
        if (t == 98) click(hub, hub.debugReset("keyToggle"));
        if (t == 102) check("key_reset", savedOption(mc, "key.travelers_lantern.toggle").equals("key.keyboard.b"), Keys.TOGGLE.saveString());
        if (t == 104) click(hub, hub.debugPoint("keyFlame", -1f));
        if (t == 106) {
            click(hub, hub.debugPoint("keyFlame", -1f));
            check("key_mouse", savedOption(mc, "key.travelers_lantern.flame").equals("key.mouse.left") && !hub.debugCapturing(), Keys.FLAME.saveString());
        }
        if (t == 114) {
            KeyMapping[] sorted = mc.options.keyMappings.clone();
            java.util.Arrays.sort(sorted);
            int a = java.util.Arrays.asList(sorted).indexOf(Keys.TOGGLE), b = java.util.Arrays.asList(sorted).indexOf(Keys.FLAME);
            check("key_group", Math.abs(a - b) == 1 && Keys.TOGGLE.getCategory().equals(Keys.FLAME.getCategory()), "sorted at " + a + ", " + b);
        }
        if (t == 112) still(mc, "clash");
        if (t == 114) hub.debugSelected().resetAll();
        if (t == 115) check("reset_all_keeps_keys", Keys.FLAME.saveString().equals("key.mouse.left"), Keys.FLAME.saveString());
        if (t == 116) click(hub, hub.debugReset("keyFlame"));
        if (t == 120) check("key_unset_again", Keys.FLAME.isUnbound(), Keys.FLAME.saveString());
    }

    private static String savedOption(Minecraft mc, String name) {
        try {
            return java.nio.file.Files.readAllLines(mc.gameDirectory.toPath().resolve("options.txt")).stream()
                .filter(l -> l.startsWith("key_" + name + ":")).map(l -> l.substring(l.indexOf(':') + 1).split(":")[0]).findFirst().orElse("missing");
        } catch (java.io.IOException e) {
            return e.toString();
        }
    }

    private static String savedConfig(Minecraft mc) {
        try {
            return java.nio.file.Files.readString(mc.gameDirectory.toPath().resolve("config").resolve("travelers_lantern.json"));
        } catch (java.io.IOException e) {
            return e.toString();
        }
    }

    static void hold(KeyMapping k, boolean down) {
        k.setDown(down);
    }

    static void release(Minecraft mc) {
        var o = mc.options;
        for (KeyMapping k : new KeyMapping[] {o.keyUp, o.keySprint, o.keyJump, o.keyShift}) k.setDown(false);
        mc.player.setSprinting(false);
    }

    static void finishScene(Minecraft mc, String s) {
        int drawn = BeltLayer.drawnLocal - drawnAtStart;
        if (SMOOTH.contains(s)) {
            check("smooth_swing", smoothFrames > 20 && snaps == 0 && maxOmega < MAX_OMEGA, String.format(Locale.ROOT,
                "%d frames, biggest rod move in one frame %.1f deg (tick %d), fastest %.0f deg/s, sharpest change of speed %.0f deg/s2, %d frames over %.0f deg",
                smoothFrames, maxStep, maxStepTick, maxOmega, maxAlpha, snaps, SNAP_DEG));
        }
        if (NO_FALLBACK.contains(s)) check("no_fallback", !DynamicLight.hookFailed(), "the safety net that switches to light blocks has not tripped");
        switch (s) {
            case "hang" -> {
                onServer(mc, "belt", sp -> Lanterns.is(io.github.profetgit.travelerslantern.BeltSlot.get(sp)), sp -> "server belt: " + io.github.profetgit.travelerslantern.BeltSlot.get(sp));
                check("client_belt", !BeltClient.beltOf(mc.player).isEmpty(), "client sees " + BeltClient.beltOf(mc.player) + ", server mod " + BeltClient.serverHasMod());
                int left = count(mc.player.getInventory().getNonEquipmentItems());
                check("taken_one", left == 1, left + " lanterns left in the inventory (2 given)");
                check("drawn", drawn > 0, drawn + " lantern draws");
                boolean listed = java.util.Arrays.asList(mc.options.keyMappings).contains(Keys.TOGGLE);
                String label = net.minecraft.network.chat.Component.translatable(Keys.TOGGLE.getName()).getString();
                check("key", listed && label.equals("Hang / take off"), "in Controls " + listed + ", named '" + label + "', bound to " + Keys.TOGGLE.getTranslatedKeyMessage().getString());
                // this client draws the light itself: the server lights the cell but shows it no light block
                onServer(mc, "light", sp -> Lights.cellOf(sp.getUUID()) != null && Lights.smooth(sp.getUUID()) && Lights.shownTo(sp.getUUID()) == 0
                    && !sp.level().getBlockState(Lights.cellOf(sp.getUUID())).is(Blocks.LIGHT),
                    sp -> "cell " + Lights.cellOf(sp.getUUID()) + ", " + Lights.status());
                lightChecks(mc, "client_light", true);
            }
            case "idle" -> {
                flickerCheck("steady_light", 0);
                check("settled", restSpread < 1 && lastAngle < 15,
                String.format(Locale.ROOT, "rod %.1f deg from straight down at rest (moves %.2f deg over the last second), max %.1f", lastAngle, restSpread, maxAngle));
            }
            case "walk", "sprint", "jump" -> {
                check("swings", walkAngle > 4, String.format(Locale.ROOT, "rod up to %.1f deg while moving, %.1f max overall", walkAngle, maxAngle));
                check("finite", Double.isFinite(maxAngle) && maxAngle < 120, String.format(Locale.ROOT, "max %.1f deg", maxAngle));
                check("drawn", drawn > 0, drawn + " lantern draws");
            }
            case "step" -> {
                float jump = 0;
                for (int i = 1; i < stepLight.size(); i++) jump = Math.max(jump, Math.abs(stepLight.get(i) - stepLight.get(i - 1)));
                boolean onTop = mc.player.getY() >= G + 1.9;
                StringBuilder seq = new StringBuilder();
                for (int i = 0; i < Math.min(40, stepLight.size()); i++) seq.append(String.format(Locale.ROOT, "%.1f ", stepLight.get(i)));
                check("smooth_step", onTop && jump <= 4.5, String.format(Locale.ROOT,
                    "on the ledge %b, biggest change of the ledge top's light in one tick %.2f; per tick: %s", onTop, jump, seq.toString().trim()));
                cmd(mc, "fill 3 " + (G + 1) + " -4 9 " + (G + 1) + " 4 minecraft:air");
            }
            case "wall" -> {
                check("drawn", drawn > 0, drawn + " lantern draws");
                check("no_wall_lift", io.github.profetgit.travelerslantern.client.Swing.maxLift < 0.1, ground());
                for (int z = -1; z <= 1; z += 2) cmd(mc, "fill -2 " + (G + 1) + " " + z + " 20 " + (G + 3) + " " + z + " minecraft:air");
            }
            case "crawl" -> {
                check("drawn", drawn > 0, drawn + " lantern draws");
                check("floor_holds", mc.player.isVisuallyCrawling() && io.github.profetgit.travelerslantern.client.Swing.groundHits > 0
                    && io.github.profetgit.travelerslantern.client.Swing.maxLift < 0.25, "crawling " + mc.player.isVisuallyCrawling() + ", " + ground());
                cmd(mc, "fill -2 " + (G + 2) + " -1 20 " + (G + 2) + " 1 minecraft:air");
            }
            case "turn" -> {
                check("twist", maxTwist > 8 && maxTwist < 111, String.format(Locale.ROOT, "lantern lagged the turn by up to %.1f deg", maxTwist));
            }
            case "sneak" -> {
                check("drawn", drawn > 0, drawn + " lantern draws");
                // the player faces east (+x): on Epic Fight's kneeling body the hook stays at the hip (its idle stance turns
                // the body about 30 deg, so up to 0.15 back is the body itself); the vanilla crouch pose put it 0.48 behind
                if (EpicFightProbe.present()) check("ef_hip", Math.abs(EpicFightProbe.crouchX - EpicFightProbe.standX) < 0.25,
                    String.format(Locale.ROOT, "Epic Fight crouch moved the hook %.2f forward, %.2f down", EpicFightProbe.crouchX - EpicFightProbe.standX,
                        EpicFightProbe.standY - EpicFightProbe.crouchY));
            }
            case "colours" -> {
                if (!shadersOn()) {
                    check("colours", true, "no shader pack: skipped");
                } else {
                    float[] soul = colourSeen.size() > 0 ? colourSeen.get(0) : null, copper = colourSeen.size() > 2 ? colourSeen.get(2) : null, plain = colourSeen.size() > 3 ? colourSeen.get(3) : null;
                    boolean ok = soul != null && copper != null && plain != null && soul[2] > soul[0] && copper[1] > copper[0] && plain[0] > plain[2];
                    check("colours", ok, "soul blue, copper green, lantern amber: " + String.join("; ", colourLog));
                    boolean ids = colourIds.size() == 4 && colourIds.get(0) != 0 && colourIds.get(1) != 0 && colourIds.get(0) != colourIds.get(1) && colourIds.get(1).equals(colourIds.get(2));
                    check("colour_ids", ids, "item ids handed to the shader pack (soul, copper, waxed oxidized copper, lantern): " + colourIds);
                }
                cmd(mc, "item replace entity " + name(mc) + " armor.body with air");
            }
            case "mute" -> {
                int bumps = Swing.impacts - impactsAtStart, played = Swing.clinksPlayed - clinksAtStart;
                Config.get().clinkVolume = 100;
                check("muted", bumps > 0 && played == 0, bumps + " bumps hard enough to clink, " + played + " clinks played at volume 0");
            }
            case "light" -> {
                lightChecks(mc, "lit", false);
                // walking on at night with the lantern swinging, then standing: the light around the player must not jump
                flickerCheck("steady_light", 3);
                if (present("net.caffeinemc.mods.sodium.client.model.light.smooth.SmoothLightPipeline")
                        || present("me.jellysquid.mods.sodium.client.model.light.smooth.SmoothLightPipeline")
                        || present("org.embeddedt.embeddium.impl.model.light.smooth.SmoothLightPipeline")) {
                    long q = io.github.profetgit.travelerslantern.client.QuadLight.quads, d = DynamicLight.shaderDraws;
                    if (DynamicLight.shaderMode()) check("sodium", d > 0, d + " terrain draws with a lantern in the shader's block");
                    else check("sodium", q > 0, q + " quads lit through Sodium's or Embeddium's pipeline");
                }
                if (shadersOn()) {
                    check("iris", BeltClient.irisHeld > 0, BeltClient.irisHeld + " updates where the shader's off-hand light was the belt lantern");
                    float[] ic = BeltClient.irisColor;
                    check("iris_color", ic != null && ic[0] > ic[2], ic == null ? "no colour handed over" : String.format(Locale.ROOT, "the shader's held light is %.2f %.2f %.2f (amber for a lantern)", ic[0], ic[1], ic[2]));
                }
                long moved = DynamicLight.busyTicks - busyAtWalkEnd;
                check("still_is_free", moved == 0, moved + " light rebuilds while standing still after the walk");
                if (DynamicLight.shaderMode()) check("walk_rebuilds", busyAtWalkEnd == busyAtStart && DynamicLight.shaderUpdates > 100,
                    (busyAtWalkEnd - busyAtStart) + " ticks rebuilt light while walking, " + DynamicLight.shaderUpdates + " per-frame light updates");
                else check("walk_rebuilds", busyAtWalkEnd - busyAtStart > 10, (busyAtWalkEnd - busyAtStart) + " ticks rebuilt light while walking ("
                    + DynamicLight.rebuilt + " sections so far)");
            }
            case "off" -> {
                onServer(mc, "belt_empty", sp -> io.github.profetgit.travelerslantern.BeltSlot.get(sp).isEmpty(), sp -> "server belt: " + io.github.profetgit.travelerslantern.BeltSlot.get(sp));
                check("in_hand", Lanterns.is(mc.player.getMainHandItem()) || count(mc.player.getInventory().getNonEquipmentItems()) == 2,
                    "hand " + mc.player.getMainHandItem() + ", " + count(mc.player.getInventory().getNonEquipmentItems()) + " in the inventory");
                onServer(mc, "no_light", sp -> Lights.cellOf(sp.getUUID()) == null && lightsNear(sp) == 0,
                    sp -> Lights.status() + ", " + lightsNear(sp) + " light blocks near the player");
                check("client_off", BeltClient.beltOf(mc.player).isEmpty(), "client belt " + BeltClient.beltOf(mc.player));
                check("light_gone", !DynamicLight.active() && DynamicLight.at(mc.player.getX(), mc.player.getY() + 0.6, mc.player.getZ()) == 0,
                    "dynamic light " + DynamicLight.at(mc.player.getX(), mc.player.getY() + 0.6, mc.player.getZ()));
            }
            case "death" -> {
                onServer(mc, "belt_empty", sp -> io.github.profetgit.travelerslantern.BeltSlot.get(sp).isEmpty(), sp -> "respawned belt: " + io.github.profetgit.travelerslantern.BeltSlot.get(sp));
                onServer(mc, "no_light", sp -> Lights.cellOf(sp.getUUID()) == null && lightsNear(sp) == 0, sp -> Lights.status());
            }
            case "curios_death", "curios_keep" -> CuriosScenes.deathEnd(mc, s);
            case "hidden", "free", "curios_free", "elytraslot" -> FreeScenes.end();
            case "extra" -> ExtraDraw.end();
            case "blocklight" -> CaveScenes.end(mc);
            case "body" -> CaveScenes.endBody(mc);
            case "wall_light" -> WallLight.end(mc);
            case "mine" -> MineScene.end(mc);
            case "climb" -> ClimbScene.end(mc);
            case "nohook" -> NoHookScene.end(mc);
            case "hookstall" -> HookStallScene.end(mc);
            case "lightperf" -> LightPerfScene.end(mc);
            case "shaderlook" -> ShaderLookScene.end(mc);
            case "leftover" -> LeftoverScene.end(mc);
            case "crumbday" -> CrumbDayScene.end(mc);
            case "colorlight" -> ColorScene.end(mc);
            case "emptymodel" -> EmptyModelScene.end(mc);
            case "unlit" -> UnlitScene.end(mc);
            case "look" -> LookScene.finish();
            case "calmcell" -> CalmCellScene.end(mc);
            case "keep" -> {
                onServer(mc, "kept", sp -> Lanterns.is(io.github.profetgit.travelerslantern.BeltSlot.get(sp)), sp -> "respawned belt: " + io.github.profetgit.travelerslantern.BeltSlot.get(sp));
                check("client_kept", !BeltClient.beltOf(mc.player).isEmpty(), "client sees " + BeltClient.beltOf(mc.player));
            }
            default -> {
            }
        }
    }

    /**
     * The belt lantern lights the player (the entity light the renderer uses) and the ground beside it (the light a
     * chunk mesh is built with), and this client has no light block of its own there. With softInDaylight on: at noon on open
     * ground it glows softly (about 7 of 15 at the player), at midnight it is at full strength and reaches farther.
     */
    static void lightChecks(Minecraft mc, String name, boolean day) {
        float partial = io.github.profetgit.travelerslantern.Compat.partialTick(mc);
        float self = (mc.getEntityRenderDispatcher().getPackedLightCoords(mc.player, partial) & 0xFFFF) / 16F;
        BlockPos ground = mc.player.blockPosition().relative(net.minecraft.core.Direction.NORTH, 2);
        float floor = (net.minecraft.util.LightCoordsUtil.getLightCoords(mc.level, ground) & 0xFFFF) / 16F;
        int blocks = lightBlocks(mc);
        float amb = DynamicLight.ambientOf(mc.player.getId());
        boolean soft = day && io.github.profetgit.travelerslantern.Config.get().softInDaylight;
        boolean ok = soft ? self >= 5 && self <= 8.5 && floor >= 3 && floor <= 8 : self >= 13 && floor >= 12;
        check(name, ok && blocks == 0, String.format(Locale.ROOT,
            "player lit %.2f, ground 2 blocks off %.2f (sixteenths of block light), %d light blocks on this client (%s)",
            self, floor, blocks, soft ? "noon, dimmed" : day ? "noon, full" : "midnight, full"));
        check(name + "_ambient", soft ? amb > 0.95 : amb >= 0 && amb < 0.05,
            String.format(Locale.ROOT, "surroundings %.2f (0 dark .. 1 bright)", amb));
    }

    static int lightBlocks(Minecraft mc) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(mc.player.blockPosition().offset(-4, -3, -4), mc.player.blockPosition().offset(4, 4, 4))) {
            if (mc.level.getBlockState(p).is(Blocks.LIGHT)) n++;
        }
        return n;
    }

    /** Iris is installed and a shader pack is on (by reflection: Iris stays optional). */
    static boolean shadersOn() {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi", false, Director.class.getClassLoader());
            Object inst = api.getMethod("getInstance").invoke(null);
            return (Boolean) api.getMethod("isShaderPackInUse").invoke(inst);
        } catch (ReflectiveOperationException | LinkageError e) {
            return false;
        }
    }

    static boolean present(String cls) {
        try {
            Class.forName(cls, false, Director.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError e) {
            return false;
        }
    }

    static int count(List<ItemStack> items) {
        int n = 0;
        for (ItemStack s : items) if (Lanterns.is(s)) n += s.getCount();
        return n;
    }

    static int lightsNear(ServerPlayer sp) {
        int n = 0;
        for (BlockPos p : BlockPos.betweenClosed(sp.blockPosition().offset(-3, -2, -3), sp.blockPosition().offset(3, 3, 3))) {
            if (sp.level().getBlockState(p).is(Blocks.LIGHT)) n++;
        }
        return n;
    }

    static int droppedLanterns(ServerPlayer sp) {
        int n = 0;
        for (ItemEntity e : sp.level().getEntitiesOfClass(ItemEntity.class, new AABB(new BlockPos(0, G + 1, 0)).inflate(8))) {
            if (Lanterns.is(e.getItem())) n += e.getItem().getCount();
        }
        return n;
    }

    static BlockPos serverCell(Minecraft mc) {
        MinecraftServer server = mc.getSingleplayerServer();
        try {
            return server.submit(() -> Lights.cellOf(mc.player.getUUID())).get(2, TimeUnit.SECONDS);
        } catch (Exception e) {
            return null;
        }
    }

    interface Test {
        boolean ok(ServerPlayer sp);
    }

    interface Detail {
        String of(ServerPlayer sp);
    }

    /** A check that reads the server's side (on the server thread). */
    static void onServer(Minecraft mc, String name, Test test, Detail detail) {
        MinecraftServer server = mc.getSingleplayerServer();
        String sc = SCENES[scene];
        try {
            server.submit(() -> {
                ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
                check(sc, name, sp != null && test.ok(sp), sp == null ? "no server player" : detail.of(sp));
            }).get(2, TimeUnit.SECONDS);
        } catch (Exception e) {
            check(sc, name, false, "server check failed: " + e);
        }
    }

    /** Side-on follow camera (CameraMixin, after the game placed its third-person camera). */
    public static double[] camera(Entity e, float partial) {
        if (!recording || e != Minecraft.getInstance().player || "mine".equals(SCENES[scene])) return null;
        if ("shaderlook".equals(SCENES[scene])) return ShaderLookScene.camera();
        if ("create".equals(SCENES[scene])) return CreateScene.camera();
        if ("leftover".equals(SCENES[scene])) return LeftoverScene.camera();
        if ("crumbday".equals(SCENES[scene])) return CrumbDayScene.camera();
        if ("fixed".equals(CAM)) {
            // still, above the walk's lantern side, looking down at the ground the light slides over
            double dx = 0, dy = -3.2, dz = 6.5;
            return new double[] {7.5, G + 4.2, -6, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) Math.toDegrees(-Math.atan2(dy, Math.hypot(dx, dz)))};
        }
        double x = Mth.lerp(partial, e.xo, e.getX()), y = Mth.lerp(partial, e.yo, e.getY()), z = Mth.lerp(partial, e.zo, e.getZ());
        if ("climb".equals(SCENES[scene]) && !ClimbScene.hard) {
            // from inside the room, square to the north wall: wearer, ladder, vines and the floor all in frame
            double cz = Math.min(z + 4.2, 4.6), cy = y + 1.4;
            double dy = y + 1.0 - cy, dz = z - cz;
            return new double[] {x, cy, cz, 180, (float) Math.toDegrees(-Math.atan2(dy, Math.abs(dz)))};
        }
        if ("colorlight".equals(SCENES[scene])) {
            // behind and above the wearer, looking east along the ground between the lantern and the torch
            double cx = x - 2.5, cy = y + 1.8, cz = z + 3.0, dx = x + 4 - cx, dy = y - 0.3 - cy, dz = z - cz;
            return new double[] {cx, cy, cz, (float) Math.toDegrees(Math.atan2(-dx, dz)), (float) Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)))};
        }
        // offsets from the player (who faces east, +x; the lantern hangs on the north side, -z), aimed at the hip
        double[] off = switch (CAM) {
            case "front" -> new double[] {2.6, 1.1, -1.9};
            case "back" -> new double[] {-2.6, 1.2, -1.6};
            case "close" -> new double[] {0.3, 0.8, -1.6};
            default -> new double[] {0, 0.95, -3.1};
        };
        double dx = -off[0], dy = 0.75 - off[1], dz = -off[2];
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new double[] {x + off[0], y + off[1], z + off[2], yaw, pitch};
    }

    static void record() {
        recording = true;
        frame = 0;
        timing.clear();
    }

    static void stopRecording() {
        recording = false;
        Path dir = OUT.resolve(SCENES[scene]);
        List<String> lines = new ArrayList<>(timing);
        lines.add(0, "# frame nanos scene_tick partial x y z body_yaw angle fwd side twist");
        try {
            Files.createDirectories(dir);
            Files.write(dir.resolve("timing.txt"), lines);
        } catch (IOException e) {
            System.out.println("[bldemo] timing write failed: " + e);
        }
    }

    /** Called after every rendered frame. */
    public static void onFrame(Minecraft mc) {
        if (!recording || done || mc.player == null) return;
        Path dir = OUT.resolve(SCENES[scene]);
        int n = frame++;
        if ("extra".equals(SCENES[scene])) ExtraDraw.onFrame(mc, sceneTick);
        if ("lightperf".equals(SCENES[scene])) LightPerfScene.onFrame();
        if ("leftover".equals(SCENES[scene])) LeftoverScene.onFrame(mc);
        float partial = io.github.profetgit.travelerslantern.Compat.partialTick(mc);
        double[] sw = Swing.debug(mc.player.getId());
        String line = n + " " + System.nanoTime() + " " + sceneTick + " " + f(partial);
        if (sw != null) {
            double dx = sw[0] - sw[3], dy = sw[1] - sw[4], dz = sw[2] - sw[5];
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double angle = Math.toDegrees(Math.acos(Mth.clamp(-dy / Math.max(len, 1e-9), -1, 1)));
            double yaw = Math.toRadians(sw[7]);
            // forward is (-sin yaw, cos yaw), the player's left is (cos yaw, sin yaw)
            double fwd = Math.toDegrees(Math.atan2(-Math.sin(yaw) * dx + Math.cos(yaw) * dz, -dy));
            double side = Math.toDegrees(Math.atan2(Math.cos(yaw) * dx + Math.sin(yaw) * dz, -dy));
            double twist = Math.toDegrees(sw[8]);
            lastAngle = angle;
            double simT = sw[9];
            if (sceneTick >= 6 && !Double.isNaN(prevT) && simT - prevT > 1e-4 && simT - prevT < 0.2) {
                double dt = simT - prevT, step = Math.toDegrees(Math.acos(Mth.clamp((dx * pdx + dy * pdy + dz * pdz) / Math.max(len * plen, 1e-9), -1, 1))), omega = step / dt;
                if (step > maxStep) {
                    maxStep = step;
                    maxStepTick = sceneTick;
                }
                maxOmega = Math.max(maxOmega, omega);
                if (smoothFrames > 0) maxAlpha = Math.max(maxAlpha, Math.abs(omega - prevOmega) / dt);
                if (step > SNAP_DEG) snaps++;
                prevOmega = omega;
                smoothFrames++;
            }
            pdx = dx;
            pdy = dy;
            pdz = dz;
            plen = len;
            prevT = simT;
            if (sceneTick >= length(SCENES[scene]) - 20) {
                restLo = Math.min(restLo, angle);
                restHi = Math.max(restHi, angle);
                restSpread = restHi - restLo;
            }
            maxAngle = Math.max(maxAngle, angle);
            maxTwist = Math.max(maxTwist, Math.abs(twist));
            line += " " + f(sw[3]) + " " + f(sw[4]) + " " + f(sw[5]) + " " + f(sw[7]) + " " + f(angle) + " " + f(fwd) + " " + f(side) + " " + f(twist);
        }
        timing.add(line);
        if (!FRAMES) return;
        write(mc, dir.resolve(String.format("f%05d.png", n)));
    }

    /** One still of a screen, written with or without frame recording. */
    static void still(Minecraft mc, String name) {
        write(mc, OUT.resolve(SCENES[scene]).resolve(name + ".png"));
    }

    private static void write(Minecraft mc, Path out) {
        pending.incrementAndGet();
        io.github.profetgit.travelerslantern.Compat.screenshot(mc.gameRenderer.mainRenderTarget(), (NativeImage img) -> WRITER.execute(() -> {
            try (img) {
                Files.createDirectories(out.getParent());
                img.writeToFile(out);
            } catch (Exception e) {
                System.out.println("[bldemo] write failed " + out + ": " + e);
            } finally {
                pending.decrementAndGet();
            }
        }));
    }

    static void check(String name, boolean pass, String detail) {
        check(SCENES[scene], name, pass, detail);
    }

    static void check(String sc, String name, boolean pass, String detail) {
        String id = sc + "/" + name;
        results.add(String.format("{\"name\":\"%s\",\"pass\":%b,\"detail\":\"%s\"}", id, pass, detail.replace("\"", "'")));
        System.out.println("[bldemo] " + (pass ? "PASS " : "FAIL ") + id + "  " + detail);
    }

    static void finish() {
        done = true;
        try {
            Files.createDirectories(OUT);
            Files.writeString(OUT.resolve("results.json"), "{\"loader\":\"" + TravelersLantern.loader() + "\",\"results\":[\n"
                + String.join(",\n", results) + "\n]}\n");
        } catch (IOException e) {
            System.out.println("[bldemo] results write failed: " + e);
        }
        drainUntil = System.currentTimeMillis() + 120_000;
    }

    static String name(Minecraft mc) {
        return mc.player.getGameProfile().name();
    }

    static void cmd(Minecraft mc, String... commands) {
        MinecraftServer server = mc.getSingleplayerServer();
        server.execute(() -> {
            for (String c : commands) server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), c);
        });
    }

    static String f(double v) {
        return String.format(Locale.ROOT, "%.3f", v);
    }

    static void hud(Minecraft mc, boolean hidden) {
        try {
            Field f = mc.gui.hud.getClass().getDeclaredField("isHidden");
            f.setAccessible(true);
            f.setBoolean(mc.gui.hud, hidden);
        } catch (ReflectiveOperationException e) {
            System.out.println("[bldemo] cannot hide HUD: " + e);
        }
        hudHidden = true;
    }
}
