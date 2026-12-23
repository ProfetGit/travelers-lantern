package io.github.profetgit.travelerslantern.client;

import com.mojang.blaze3d.systems.RenderSystem;
import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.compat.Flywheel;
import it.unimi.dsi.fastutil.ints.Int2FloatOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Smooth light from belt lanterns, drawn by this client: no light blocks, so it moves with the lantern instead of a
 * block at a time. Light from a lantern at distance d is level × (1 − (d / r)²), r = 7.5 blocks for a full lantern, and
 * it is added (as the brighter of the two) wherever the game looks up block light: chunk meshes (vanilla through
 * LightCoordsUtil, Sodium per vertex), entities, particles and block entities. The level may be fractional: the
 * lightmap's block coordinate has sixteenths. Meshes only take light when they are built, so the chunk sections a
 * lantern's light touches are rebuilt whenever it moves, up to lightUpdatesPerSecond times a second (20 by default:
 * measured on a patch of ground the light slides over, the biggest brightness step was 5.3 levels of 255 with light
 * blocks, 3.0 at 20 updates a second and 2.1 at 60, which costs up to three times the rebuilds), and a lantern far from
 * the camera waits for a bigger move. Light passes through walls, as in other dynamic light mods; Sodium's per-vertex light skips
 * faces turned away from the lantern.
 * Shader mode (26.4, 1.21.1 and 1.20.1 with vanilla's renderer, Sodium or Embeddium, no shader pack; see TerrainLight.
 * 26.3 Fabric with Sodium: LanternShader): the terrain shader draws the same light, so the sources move every frame and no
 * section is rebuilt or meshed with lantern light. Entities, particles and block entities still ask this class.
 * Adaptive light (config softInDaylight, off by default): the world's own light at the lantern (sky light minus the time of day and the
 * weather, or block light from torches) sets how strong it is. Around light 12 and up (daylight, a lit room) it gives
 * DIM of its level over DIM_REACH of its radius; below about 4 (night, caves) full level over DARK_REACH. It eases
 * between the two over EASE seconds, so walking into a cave brightens it gradually instead of switching.
 */
public final class DynamicLight {
    /** Radius per light level: a lantern (15) reaches 7.5 blocks. */
    static final float RADIUS_PER_LEVEL = 0.5F;
    /** A lantern that moved less than this since its light was last rebuilt waits; farther than FAR from the camera, FAR_MOVE. */
    static final double MOVE = 0.08, FAR = 24, FAR_MOVE = 0.5;
    /** Adaptive light: level and reach in bright surroundings, reach in the dark, and the easing time in seconds. */
    static final float DIM = 0.45F, DIM_REACH = 0.8F, DARK_REACH = 1.15F, EASE = 0.7F;
    /** A lantern whose level drifted by more than this (adaptive light easing) has its light rebuilt. */
    static final float LEVEL_STEP = 0.25F;
    /** Floats per source in `sources`: x, y, z, level, radius, and the wearer's x and z (see atFace). */
    static final int STRIDE = 7;
    /**
     * Faces: light arriving at this cosine to the normal (behind the plane) gives nothing, at this one all of it. The
     * facing test sees the lantern FACE_RAISE blocks higher than it hangs (the light is around the player, not at the
     * hip), so the tops of ledges and floors above hip height still get light. It also sees it on the wearer's own
     * axis, not where it swings: a lantern swings into the wall its wearer stands at, and from in there the wall's face
     * counted as turned away, so the wall went dark and lit up again with every swing.
     */
    static final double FACE_BEHIND = -1.0, FACE_FRONT = 0.2, FACE_RAISE = 1.2;
    /** Easing time (seconds) of the light's height behind the lantern's. */
    static final float LIFT = 0.15F;

    /** STRIDE floats per lantern (see STRIDE): read by the chunk-building threads, replaced (never changed) each tick. */
    private static volatile float[] sources = new float[0];
    static final Int2ObjectOpenHashMap<Lit> LIT = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<Lit> SEEN = new Int2ObjectOpenHashMap<>();
    private static final LongOpenHashSet DIRTY = new LongOpenHashSet();
    private static ClientLevel level;
    private static volatile boolean on;
    /** A light that has come to rest this far from where Flywheel last heard of it is told once more. */
    static final double SETTLED = 0.01;
    /** Per lantern: the light Flywheel was last told about, and the light at the last tick. */
    private static final Int2ObjectOpenHashMap<Lit> TOLD = new Int2ObjectOpenHashMap<>();
    private static final Int2ObjectOpenHashMap<Lit> LAST_TICK = new Int2ObjectOpenHashMap<>();
    private static final LongOpenHashSet CHANGED = new LongOpenHashSet();
    private static ClientLevel toldLevel;
    /** Test hooks: sections marked for a rebuild so far, updates that rebuilt anything, most other players' lanterns lit at once. */
    public static long rebuilt, busyTicks;
    public static int mostOthers;

    /** Per lantern: how bright its surroundings are, eased (0 dark .. 1 bright). */
    private static final Int2FloatOpenHashMap AMBIENT = new Int2FloatOpenHashMap();
    /** Per lantern: the eased height of its light (see LIFT). */
    private static final Int2FloatOpenHashMap HEIGHT = new Int2FloatOpenHashMap();
    /**
     * Seconds of Minecraft's frame clock (its real-time delta, summed per frame). The easing and the update rate run on
     * it, not on the wall clock, so a recorder that steps the game one frame at a time sees them at real speed.
     */
    private static double clock;
    private static double lastAmbient = Double.NaN;

    private static volatile boolean shaderMode;
    private static boolean stealing;
    /** Test hooks: terrain draws in shader mode with a lantern in them; per-frame update cost (dev runs only). */
    public static long shaderDraws, shaderUpdates, shaderNanos, shaderBytes;

    record Lit(double x, double y, double z, float level, float radius, double wearerX, double wearerZ) {
    }

    private DynamicLight() {
    }

    public static boolean enabled() {
        return Config.get().clientLight && Config.get().smoothLight && !hookFailed;
    }

    /**
     * Safety net for a game where another mod builds chunk meshes without asking the block-light hooks (the players
     * who only saw mobs lit): the own lantern is lit and has had sections rebuilt next to it, on ground, for HOOK_WAIT
     * seconds, and not one mesh light lookup reached a hook. Then this client lights with light blocks instead, as if
     * smooth light were off. A lookup that arrives after that (chunk building had only stalled) brings smooth light back.
     */
    static final double HOOK_WAIT = 4;
    static final boolean NO_BLOCK_HOOK = Boolean.getBoolean("travelers_lantern.test.noBlockHook");
    /** Test hook: while set, the hooks answer nothing, as when chunk building stalls for a while. */
    public static volatile boolean silentHooks;
    private static volatile boolean meshCalled;
    private static volatile boolean hookFailed;
    /** Capped, so hooks that only answer now and then cannot keep flipping between the two kinds of light. */
    private static int recoveries;
    /** Dev runs only count what the hooks did: a shared counter written by every chunk-building thread costs time. */
    static final boolean COUNT = System.getProperty("travelers_lantern.demo") != null;
    private static double waitSince = Double.NaN;

    /** Every hook that lights chunk-mesh blocks calls this first; false only with the test switch that makes them do nothing. */
    public static boolean meshHook() {
        // in shader mode a chunk mesh gets no lantern light; what the render thread draws itself (moving blocks) still does
        if (NO_BLOCK_HOOK || silentHooks || shaderMode && (stealing || !RenderSystem.isOnRenderThread())) return false;
        if (!meshCalled) meshCalled = true;
        return true;
    }

    /** The same for vanilla's chunk meshes, some of which the render thread builds itself. */
    public static boolean sectionHook() {
        return !shaderMode && meshHook();
    }

    /** Test hook: the safety net has switched this client to light blocks. */
    public static boolean hookFailed() {
        return hookFailed;
    }

    private static void watchHooks(Minecraft mc, boolean lit, boolean requested) {
        boolean called = meshCalled;
        if (called) meshCalled = false;
        if (hookFailed) {
            if (called && recoveries < 3) {
                recoveries++;
                hookFailed = false;
                io.github.profetgit.travelerslantern.TravelersLantern.LOG.info("Traveler's Lantern: chunk light lookups reach the smooth light again; back to smooth light.");
            }
            return;
        }
        if (!lit || called) {
            waitSince = Double.NaN;
            return;
        }
        if (Double.isNaN(waitSince)) {
            if (requested && onGround(mc)) waitSince = clock;
            return;
        }
        if (clock - waitSince < HOOK_WAIT) return;
        hookFailed = true;
        waitSince = Double.NaN;
        io.github.profetgit.travelerslantern.TravelersLantern.LOG.warn("Traveler's Lantern: no chunk light lookup reached the smooth light for {} s with the lantern lit; another mod builds the meshes itself. Using light blocks instead.", HOOK_WAIT);
    }

    private static boolean onGround(Minecraft mc) {
        BlockPos p = mc.player.blockPosition();
        for (int k = 1; k <= 3; k++) if (!mc.level.getBlockState(p.below(k)).isAir()) return true;
        return false;
    }

    private static volatile int tint = 0xFFC766;
    private static double lastUpdate;

    /** Client tick: at 20 updates a second (the light's rate setting), follow the lanterns. */
    public static void tick(Minecraft mc) {
        if (!shaderMode && Config.get().lightUpdatesPerSecond <= 20) update(mc);
    }

    /** Client tick, after tick(): lets Flywheel (Create) redo the light it keeps wherever a lantern's light changed. */
    public static void tellFlywheel(Minecraft mc) {
        if (!Flywheel.present()) return;
        if (mc.level != toldLevel) {
            toldLevel = mc.level;
            TOLD.clear();
            LAST_TICK.clear();
        }
        if (mc.level == null || mc.level != level) return;
        for (var e : LIT.int2ObjectEntrySet()) {
            Lit now = e.getValue(), told = TOLD.get(e.getIntKey()), last = LAST_TICK.put(e.getIntKey(), now);
            if (told != null && Math.abs(told.level() - now.level()) <= LEVEL_STEP) {
                double moved = sq(told.x() - now.x(), told.y() - now.y(), told.z() - now.z());
                boolean resting = last != null && sq(last.x() - now.x(), last.y() - now.y(), last.z() - now.z()) < SETTLED * SETTLED;
                if (moved <= MOVE * MOVE && !(resting && moved > SETTLED * SETTLED)) continue;
            }
            if (told != null) sections(told.x(), told.y(), told.z(), told.radius(), CHANGED);
            sections(now.x(), now.y(), now.z(), now.radius(), CHANGED);
            TOLD.put(e.getIntKey(), now);
        }
        for (var i = TOLD.int2ObjectEntrySet().iterator(); i.hasNext(); ) {
            var e = i.next();
            if (LIT.containsKey(e.getIntKey())) continue;
            Lit told = e.getValue();
            sections(told.x(), told.y(), told.z(), told.radius(), CHANGED);
            LAST_TICK.remove(e.getIntKey());
            i.remove();
        }
        if (CHANGED.isEmpty()) return;
        Flywheel.lightChanged(mc.level, CHANGED);
        CHANGED.clear();
    }

    /** Every frame: at a higher rate setting, follow the lanterns up to that many times a second. */
    public static void frame(Minecraft mc) {
        clock += Math.min(0.25, io.github.profetgit.travelerslantern.Compat.realtimeDeltaTicks(mc) / 20.0);
        int rate = Config.get().lightUpdatesPerSecond;
        if (shaderMode || rate <= 20) return;
        if (clock - lastUpdate < 1.0 / rate - 0.0005) return;
        lastUpdate = clock;
        update(mc);
    }

    public static boolean shaderMode() {
        return shaderMode;
    }

    /** The render thread is building a chunk mesh itself (Sodium takes a queued job when it cannot wait for it). */
    public static void stealing(boolean now) {
        stealing = now;
    }

    /** On a change of mode the meshes with lantern light baked in are rebuilt once, or the lanterns' sections are again. */
    static void shaderMode(Minecraft mc, boolean on) {
        if (on == shaderMode) return;
        shaderMode = on;
        if (on && mc.level == level) {
            for (Lit l : LIT.values()) sections(l.x(), l.y(), l.z(), l.radius(), DIRTY);
            rebuild(mc);
        }
        LIT.clear();
    }

    /** Shader mode, once a frame: following the lanterns costs no rebuild. */
    static void shaderFrame(Minecraft mc) {
        if (!COUNT) {
            update(mc);
            return;
        }
        var threads = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
        long bytes = threads.getCurrentThreadAllocatedBytes(), start = System.nanoTime();
        update(mc);
        shaderNanos += System.nanoTime() - start;
        shaderBytes += threads.getCurrentThreadAllocatedBytes() - bytes;
        shaderUpdates++;
    }

    private static void rebuild(Minecraft mc) {
        if (DIRTY.isEmpty()) return;
        busyTicks++;
        for (var i = DIRTY.iterator(); i.hasNext(); ) {
            long s = i.nextLong();
            mc.levelExtractor.setSectionDirty(SectionPos.x(s), SectionPos.y(s), SectionPos.z(s));
            rebuilt++;
        }
        DIRTY.clear();
    }

    /** Gather every belt lantern this client can see and rebuild the sections whose light changed. */
    static void update(Minecraft mc) {
        ClientLevel lv = mc.level;
        if (lv != level) {
            level = lv;
            LIT.clear();
            AMBIENT.clear();
            HEIGHT.clear();
            sources = new float[0];
        }
        if (lv == null) return;
        boolean enabled = enabled(), shader = shaderMode;
        LongOpenHashSet dirty = DIRTY;
        Int2ObjectOpenHashMap<Lit> seen = SEEN;
        dirty.clear();
        seen.clear();
        float partial = shader ? io.github.profetgit.travelerslantern.Compat.partialTick(mc) : 1;
        Vec3 cam = mc.gameRenderer.mainCamera().position();
        float dt = Double.isNaN(lastAmbient) ? 1 : (float) Math.min(1, clock - lastAmbient);
        lastAmbient = clock;
        boolean tinted = false;
        if (enabled) {
            for (Player p : lv.players()) {
                if (p.isSpectator() || !p.isAlive()) continue;
                ItemStack belt = BeltClient.beltOf(p);
                if (belt.isEmpty() || BeltClient.unlit(p)) continue;
                int base = Lanterns.light(belt);
                if (base <= 0) continue;
                if (!shader && (p == mc.player || !tinted)) {
                    tint = rgbOf(Lanterns.color(belt));
                    tinted = true;
                }
                Vec3 at = Swing.bobOf(p.getId());
                Vec3 wearer = at == null ? null : Swing.wearerOf(p.getId());
                if (at == null) at = shader ? estimate(p, partial) : estimate(p);
                if (wearer == null) wearer = shader ? p.getPosition(partial) : p.position();
                // the light's height trails the lantern a little (LIFT seconds), so a jump or a step up eases the light
                // over the new ground instead of snapping it; a teleport-sized move snaps
                float hy = HEIGHT.getOrDefault(p.getId(), (float) at.y);
                hy = Math.abs(at.y - hy) > 2 ? (float) at.y : hy + (float) (at.y - hy) * (1 - (float) Math.exp(-dt / LIFT));
                HEIGHT.put(p.getId(), hy);
                at = new Vec3(at.x, hy, at.z);
                float bright = 0;
                if (Config.get().softInDaylight) {
                    float target = ambient(lv, at);
                    float was = AMBIENT.getOrDefault(p.getId(), target);
                    bright = was + (target - was) * (1 - (float) Math.exp(-dt / EASE));
                    if (Math.abs(bright - target) < 0.01F) bright = target;
                }
                AMBIENT.put(p.getId(), bright);
                float light = levelIn(base, bright);
                float radius = radiusIn(base, bright);
                Lit was = LIT.get(p.getId());
                // a lantern far from the camera shows little of its motion: it waits for a bigger move (fewer rebuilds)
                double move = at.distanceToSqr(cam) > FAR * FAR ? FAR_MOVE : MOVE;
                if (shader) {
                    seen.put(p.getId(), new Lit(at.x, at.y, at.z, light, radius, wearer.x, wearer.z));
                } else if (was == null || Math.abs(was.level() - light) > LEVEL_STEP || sq(was.x() - at.x, was.y() - at.y, was.z() - at.z) > move * move) {
                    if (was != null) sections(was.x(), was.y(), was.z(), was.radius(), dirty);
                    sections(at.x, at.y, at.z, radius, dirty);
                    seen.put(p.getId(), new Lit(at.x, at.y, at.z, light, radius, wearer.x, wearer.z));
                } else {
                    seen.put(p.getId(), was);
                }
            }
        }
        // lanterns that went away (taken off, out of sight, the mod's light turned off) take their light along
        if (!shader) for (var e : LIT.int2ObjectEntrySet()) {
            if (!seen.containsKey(e.getIntKey())) {
                Lit was = e.getValue();
                sections(was.x(), was.y(), was.z(), was.radius(), dirty);
            }
        }
        AMBIENT.keySet().retainAll(seen.keySet());
        HEIGHT.keySet().retainAll(seen.keySet());
        LIT.clear();
        LIT.putAll(seen);
        // the positions the chunk meshes are built with: the ones whose light was just marked for a rebuild
        float[] pack = new float[seen.size() * STRIDE];
        int i = 0;
        for (Lit l : seen.values()) {
            pack[i++] = (float) l.x();
            pack[i++] = (float) l.y();
            pack[i++] = (float) l.z();
            pack[i++] = l.level();
            pack[i++] = l.radius();
            pack[i++] = (float) l.wearerX();
            pack[i++] = (float) l.wearerZ();
        }
        sources = pack;
        on = pack.length > 0;
        if (shader) waitSince = Double.NaN;
        else if (mc.player != null) watchHooks(mc, seen.containsKey(mc.player.getId()), !dirty.isEmpty());
        int others = seen.size() - (mc.player != null && seen.containsKey(mc.player.getId()) ? 1 : 0);
        mostOthers = Math.max(mostOthers, others);
        rebuild(mc);
    }

    /**
     * How bright the world is around a lantern, 0 (dark) to 1 (daylight, a lit room): the world's light at its cell (sky
     * light less the time of day and the weather, or block light), or the cell above when that one is solid. The lanterns'
     * smooth light isn't in the world's light, so it doesn't count itself.
     */
    static float ambient(ClientLevel lv, Vec3 at) {
        //? if <1.21.2 {
        /*lv.updateSkyBrightness();
        *///?}
        BlockPos pos = BlockPos.containing(at);
        return brightness(Math.max(lv.getMaxLocalRawBrightness(pos), lv.getMaxLocalRawBrightness(pos.above())));
    }

    /** The world's light level at a lantern as 0 (dark) .. 1 (bright). */
    public static float brightness(float raw) {
        float u = Math.max(0, Math.min(1, (raw - 4) / 8F));
        return u * u * (3 - 2 * u);
    }

    /** A lantern's light level in surroundings this bright. */
    public static float levelIn(int base, float bright) {
        return base * (1 + (DIM - 1) * bright);
    }

    /** A lantern's reach in blocks in surroundings this bright. */
    public static float radiusIn(int base, float bright) {
        return base * RADIUS_PER_LEVEL * (DARK_REACH + (DIM_REACH - DARK_REACH) * bright);
    }

    /** One lantern's light at a distance (squared) from it. */
    public static float falloff(float level, float radius, double d2) {
        double r2 = radius * radius;
        return d2 >= r2 ? 0 : (float) (level * (1 - d2 / r2));
    }

    /** Test hook: a lantern's eased brightness of its surroundings (0 dark .. 1 bright), or -1. */
    public static float ambientOf(int entityId) {
        return AMBIENT.containsKey(entityId) ? AMBIENT.get(entityId) : -1;
    }

    /** Where a lantern hangs on a player the swing hasn't simulated yet (not drawn this frame): the hip. */
    static Vec3 estimate(Player p) {
        return hip(p, p.position(), p.yBodyRot);
    }

    /** The same between ticks, for a light that moves every frame. */
    private static Vec3 estimate(Player p, float partial) {
        return hip(p, p.getPosition(partial), Mth.rotLerp(partial, p.yBodyRotO, p.yBodyRot));
    }

    private static Vec3 hip(Player p, Vec3 feet, float bodyRot) {
        double yaw = Math.toRadians(bodyRot), side = Config.get().leftSide ? 0.3 : -0.3;
        return feet.add(Math.cos(yaw) * side, p.getBbHeight() * 0.32, Math.sin(yaw) * side);
    }

    /**
     * Every section a lantern's light touches (it is 0 at r, so a vertex on the sphere gets nothing). A section's mesh
     * also asks for the light at the middle of the cells just outside it, half a block out.
     */
    private static void sections(double x, double y, double z, double r, LongOpenHashSet out) {
        double m = r + 0.5;
        int x0 = SectionPos.blockToSectionCoord(Math.floor(x - m)), x1 = SectionPos.blockToSectionCoord(Math.floor(x + m));
        int y0 = SectionPos.blockToSectionCoord(Math.floor(y - m)), y1 = SectionPos.blockToSectionCoord(Math.floor(y + m));
        int z0 = SectionPos.blockToSectionCoord(Math.floor(z - m)), z1 = SectionPos.blockToSectionCoord(Math.floor(z + m));
        for (int sx = x0; sx <= x1; sx++) for (int sy = y0; sy <= y1; sy++) for (int sz = z0; sz <= z1; sz++) {
            double dx = outside(x, sx * 16 - 0.5, sx * 16 + 16.5);
            double dy = outside(y, sy * 16 - 0.5, sy * 16 + 16.5);
            double dz = outside(z, sz * 16 - 0.5, sz * 16 + 16.5);
            if (dx * dx + dy * dy + dz * dz < r * r) out.add(SectionPos.asLong(sx, sy, sz));
        }
    }

    private static double outside(double v, double min, double max) {
        return v < min ? min - v : v > max ? v - max : 0;
    }

    /** Whether any lantern's light can reach a block's model, which may stick out up to one block on every side. */
    static boolean reaches(int x, int y, int z) {
        float[] s = sources;
        for (int i = 0; i < s.length; i += STRIDE) {
            double dx = outside(s[i], x - 1, x + 2), dy = outside(s[i + 1], y - 1, y + 2), dz = outside(s[i + 2], z - 1, z + 2);
            if (dx * dx + dy * dy + dz * dz < s[i + 4] * s[i + 4]) return true;
        }
        return false;
    }

    /** Light level (0 to 15, fractional) the lanterns give at a point. Safe from any thread. */
    public static float at(double x, double y, double z) {
        float[] s = sources;
        float best = 0;
        for (int i = 0; i < s.length; i += STRIDE) {
            double dx = x - s[i], dy = y - s[i + 1], dz = z - s[i + 2];
            best = Math.max(best, falloff(s[i + 3], s[i + 4], dx * dx + dy * dy + dz * dz));
        }
        return best;
    }

    /**
     * Like at(), for a face (normal nx, ny, nz): a wearer behind the face's plane doesn't light it, so a wall's far side
     * stays dark. The cut is a fade over the angle the light arrives at (its cosine to the normal, FACE_BEHIND to
     * FACE_FRONT), not a switch: with a hard cut the whole top of a ledge lit up in one frame when the lantern rose past it
     * (jumping up a step). By the angle, light sweeps across a surface as the lantern rises, near spots first. The
     * brightness is by the distance to the lantern itself; only the angle is taken from the wearer's axis.
     */
    public static float atFace(double x, double y, double z, float nx, float ny, float nz) {
        float[] s = sources;
        float best = 0;
        for (int i = 0; i < s.length; i += STRIDE) {
            double dx = x - s[i], dy = y - s[i + 1], dz = z - s[i + 2];
            double d2 = dx * dx + dy * dy + dz * dz, r2 = s[i + 4] * s[i + 4];
            if (d2 >= r2) continue;
            double fx = x - s[i + 5], ty = dy - FACE_RAISE, fz = z - s[i + 6];
            double cos = -(fx * nx + ty * ny + fz * nz) / Math.sqrt(Math.max(fx * fx + ty * ty + fz * fz, 1e-4));
            double front = smooth((cos - FACE_BEHIND) / (FACE_FRONT - FACE_BEHIND));
            if (front <= 0) continue;
            best = Math.max(best, (float) (s[i + 3] * (1 - d2 / r2) * front));
        }
        return best;
    }

    private static double smooth(double u) {
        u = Math.max(0, Math.min(1, u));
        return u * u * (3 - 2 * u);
    }

    /** A packed light value with the lanterns' light as its block light, if brighter. */
    public static int apply(int packed, double x, double y, double z) {
        if (!on) return packed;
        return raise(packed, at(x, y, z));
    }

    public static int applyFace(int packed, double x, double y, double z, float nx, float ny, float nz) {
        if (!on) return packed;
        return raise(packed, atFace(x, y, z, nx, ny, nz));
    }

    /**
     * Colorful Lighting (Sodium/Embeddium edition, 1.20.1 Forge) packs a light as red | green << 8 | sky << 16 | blue << 20
     * with 15 in the top four bits; vanilla's packed light never has them set. The lantern's colour joins it per channel.
     */
    public static boolean colored(int packed) {
        return !NO_COLOR && packed >>> 28 == 15;
    }

    private static int rgbOf(float[] c) {
        float m = Math.max(c[0], Math.max(c[1], c[2]));
        if (m <= 0) return 0xFFFFFF;
        return Math.round(c[0] / m * 255) << 16 | Math.round(c[1] / m * 255) << 8 | Math.round(c[2] / m * 255);
    }

    static final boolean NO_COLOR = Boolean.getBoolean("travelers_lantern.test.noColor");
    /** Test hook: colored packed lights the lantern was merged into. */
    public static volatile long coloredMerges;

    private static int mixColored(int packed, int rgb, float level) {
        if (COUNT) coloredMerges++;
        float k = Math.min(1F, level / 15F);
        int r = Math.max(packed & 0xFF, Math.round((rgb >> 16 & 255) * k));
        int g = Math.max(packed >>> 8 & 0xFF, Math.round((rgb >> 8 & 255) * k));
        int b = Math.max(packed >>> 20 & 0xFF, Math.round((rgb & 255) * k));
        return (packed & 0xF00F0000) | r | g << 8 | b << 20;
    }

    /** A colored packed light with a lit lantern's glow (block level 0 to 15, its colour) on a model drawn by hand. */
    public static int glow(int packed, int level, float[] rgb) {
        return mixColored(packed, rgbOf(rgb), level);
    }

    private static int raise(int packed, float level) {
        if (level <= 0) return packed;
        if (colored(packed)) return mixColored(packed, tint, level);
        int dyn = Math.min(240, Math.round(level * 16));
        return (packed & 0xFFFF) >= dyn ? packed : (packed & 0xFFFF0000) | dyn;
    }

    public static boolean active() {
        // with the safety net tripped the mesh hooks still have to report their lookups (they add no light: see apply)
        return on || hookFailed;
    }

    /** Test hook: where an entity's lantern light is now, or null. */
    public static Vec3 sourceOf(int entityId) {
        Lit l = LIT.get(entityId);
        return l == null ? null : new Vec3(l.x(), l.y(), l.z());
    }

    private static double sq(double x, double y, double z) {
        return x * x + y * y + z * z;
    }
}
