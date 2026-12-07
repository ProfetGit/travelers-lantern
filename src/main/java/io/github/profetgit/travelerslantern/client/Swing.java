package io.github.profetgit.travelerslantern.client;

import io.github.profetgit.travelerslantern.Config;
import io.github.profetgit.travelerslantern.compat.Iris;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The lantern as a pendulum: a weight on a rod hanging from the belt hook, simulated in world space, so everything the
 * hook does (walking, turning, jumping, a resource pack's body animation) swings it. Gravity is the game's item
 * gravity; the rod keeps its length; the weight bumps off the body, the hook-side leg and arm, and solid ground. A bump
 * is inelastic with a little bounce, and a moving limb hands on its own speed, so a stride kicks the lantern forward.
 * A second spring lets the lantern lag behind when the body turns. The clock is the entity's own age (ticks plus the
 * partial tick), so a paused game or frozen ticks stop it, and fixed 240 Hz steps keep it the same at any frame rate.
 */
public final class Swing {
    /** Blocks per second squared: a little heavier than item gravity (16), for a snappier swing. */
    static final double GRAVITY = Double.parseDouble(System.getProperty("travelers_lantern.tune.gravity", "24"));
    /** Damping per second of the swing (the lantern's speed relative to the hook: the hook's friction). */
    static final double DAMP = Double.parseDouble(System.getProperty("travelers_lantern.tune.damp", "2.0"));
    /** Bounce off a limb: the share of the approach speed it leaves with. */
    static final double BOUNCE = Double.parseDouble(System.getProperty("travelers_lantern.tune.bounce", "0.15"));
    /** How much of a limb's own speed a bump hands on (the hip and the cloth give a little). */
    static final double CARRY = Double.parseDouble(System.getProperty("travelers_lantern.tune.carry", "0.5"));
    /** Friction while touching a limb: sliding speed lost per unit of speed the bump took away. */
    static final double FRICTION = Double.parseDouble(System.getProperty("travelers_lantern.tune.friction", "0.5"));
    /** The handle's hinge: the lantern can't swing further than this from straight down. */
    static final double MAX_SWING = Math.toRadians(72);
    /**
     * The hips' own motion in a stride, in blocks at full walking speed: the lantern's hip swings forward and back with
     * its leg (the pelvis turns), dips at each footfall and sways toward the standing leg. Vanilla's body doesn't move
     * like this, so the swing adds it; a resource pack that animates the body (Fresh Animations) moves the hook itself.
     */
    static final double HIP_SURGE = Double.parseDouble(System.getProperty("travelers_lantern.tune.surge", "0.08")), HIP_DIP = 0.04, HIP_SWAY = 0.02;
    static final double STEP = 1.0 / 240;
    /** Twist spring (per second squared) and its damping (per second). */
    static final double TWIST_K = 70, TWIST_C = 5;
    static final double MAX_TWIST = Math.toRadians(50);
    /** Impact speed (blocks per second) for a clink. */
    static final double CLINK_SPEED = 0.8;
    /**
     * A hook that moves on the body faster than this (blocks per second, relative to the wearer) has had its pose
     * switched (sneak, a jump's tuck, an animation pack's cut): the whole pendulum moves with it instead of the weight
     * being left behind, which would fling the rod across in one frame.
     */
    static final double POSE_JUMP = Double.parseDouble(System.getProperty("travelers_lantern.tune.poseJump", "3"));
    /** The drawn rod follows the simulated one with this time constant (seconds) and at most this fast (radians per second). */
    static final double SHOW_TAU = Double.parseDouble(System.getProperty("travelers_lantern.tune.showTau", "0.03"));
    static final double SHOW_RATE = Math.toRadians(Double.parseDouble(System.getProperty("travelers_lantern.tune.showRate", "600")));
    static final double SHOW_TWIST_RATE = Math.toRadians(900);
    /**
     * Turning on the spot carries the hook round the body's axis. The weight goes with it, except for this share of the
     * turn: the rest is a natural sway (1 swings as before, 0 hangs as if the lantern were part of the body).
     */
    static final double TURN_KEEP = Double.parseDouble(System.getProperty("travelers_lantern.tune.turnKeep", "0.25"));

    /** Test hooks: bumps hard enough to clink, and clinks actually played. */
    public static int impacts, clinksPlayed;

    private static final Int2ObjectOpenHashMap<Swing> ALL = new Int2ObjectOpenHashMap<>();
    private static int frame;
    private static ClientLevel level;

    /** World position of the weight, where it was one step ago, and the hook. */
    double bx, by, bz, px, py, pz, hx, hy, hz;
    double t = -1;
    /** The lantern's world yaw (radians), its speed, and the body yaw it follows. */
    double yaw, yawVel, bodyYaw;
    /** The body boxes (model to entity-relative world) and the entity's position at the last step. */
    Matrix4f[] lastBoxes;
    double lox, loy, loz;
    /** Stride phase (radians) and strength (0 to 1) at the last step, and where the hook was with the stride added. */
    double phase, stride, sx, sy, sz;
    /** Frames when this swing was last drawn, drawn in the world pass, and stepped. */
    int seen, drawnInWorld = -1000, stepped = -1000;
    /** Whether the last step took its pose from a world-pass draw. */
    private boolean steppedInWorld;
    double lastClink = -10, impact;
    /** The settings preview's pendulum: no ground under it and no sound; a bump hard enough to clink is left in `bumped`. */
    private boolean preview;
    private double bumped = -1;
    /** The rod as drawn: unit direction in world space, its twist, and the time it was last moved. */
    final Vector3f shown = new Vector3f(0, -1, 0);
    double shownTwist, shownT = -1;
    /** The rod as drawn in the hook frame of the draw being made. */
    final Vector3f local = new Vector3f(0, 1, 0);
    float twist;

    /**
     * One box of the body: the part's matrix in model space, centre and half size in the part's frame, in blocks. Out
     * 0 pushes the weight out the shortest way; +1 or -1 only out through the +x or -x side (a thigh: the lantern rests
     * against its outside, and the stride slides past it instead of flinging it).
     */
    record Box(Matrix4f part, float cx, float cy, float cz, float hx, float hy, float hz, int out) {
    }

    private Swing() {
    }

    static Swing preview() {
        Swing s = new Swing();
        s.preview = true;
        return s;
    }

    /** Steps a preview pendulum; returns the rotation as orient() does. */
    Quaternionf previewStep(double now, float bodyRotDeg, double ox, double oy, double oz, Matrix4fc hook, Matrix4fc toWorld, Box[] boxes,
                            float length, float radius, double walkPhase, double walkAmp, float side) {
        bumped = -1;
        step(false, now, bodyRotDeg, ox, oy, oz, hook, toWorld, boxes, length, radius, walkPhase, walkAmp, side);
        return rotation();
    }

    /** The strength (0 to 1) of a clink in the last preview step, or -1. */
    double previewBump() {
        return bumped;
    }

    public static void newFrame() {
        frame++;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != level) {
            level = mc.level;
            ALL.clear();
        }
        if ((frame & 255) == 0) ALL.values().removeIf(s -> frame - s.seen > 600);
    }

    /**
     * The weight's world position for an entity whose swing was stepped in the last couple of frames, or null. Being
     * drawn isn't enough: a shader pack's shadow pass and a GUI preview draw you too without moving the swing, and a
     * frozen swing kept the light where you last were in third person.
     */
    public static Vec3 bobOf(int entityId) {
        Swing s = ALL.get(entityId);
        if (s == null || s.t < 0 || frame - s.stepped > 2) return null;
        return new Vec3(s.bx, s.by, s.bz);
    }

    /** Where the wearer stood (its feet, as drawn) at the swing's last step, under the same condition as bobOf. */
    public static Vec3 wearerOf(int entityId) {
        Swing s = ALL.get(entityId);
        if (s == null || s.t < 0 || frame - s.stepped > 2) return null;
        return new Vec3(s.lox, s.loy, s.loz);
    }

    /** Test hook: weight xyz, hook xyz, lantern yaw, body yaw (degrees), twist (radians); null if not simulated. */
    public static double[] debug(int entityId) {
        Swing s = ALL.get(entityId);
        if (s == null || s.t < 0) return null;
        double len = Math.sqrt(sq(s.bx - s.hx, s.by - s.hy, s.bz - s.hz));
        return new double[] {s.hx + s.shown.x * len, s.hy + s.shown.y * len, s.hz + s.shown.z * len, s.hx, s.hy, s.hz, s.yaw,
            Math.toDegrees(s.bodyYaw), s.twist, s.t};
    }

    /**
     * Returns the rotation that turns the hook frame's +y (down along the body) onto the rod, twist included. The
     * pendulum is stepped by one draw a frame: the first in the world pass, or, when the world pass hasn't drawn this
     * entity for a frame (another mod draws your body in first person), the first draw at world scale. Every other draw
     * shows that same rod from its own hook. A shader pack's shadow pass never steps it: it draws you in plain first
     * person too, where the swing rests (no clinks, the light stays at the hip).
     *
     * @param hook    hook frame to entity-relative world space (the camera taken out), in blocks
     * @param toWorld model space to entity-relative world space
     * @param inWorld whether the draw is in blocks, as in the world, and not a GUI's pixels
     */
    public static Quaternionf orient(int id, boolean world, boolean inWorld, float age, float bodyRotDeg, double ox, double oy, double oz,
                                     Matrix4fc hook, Matrix4fc toWorld, Box[] boxes, float length, float radius,
                                     float walkPos, float walkSpeed, float hips, float side) {
        Swing s = ALL.computeIfAbsent(id, k -> new Swing());
        s.seen = frame;
        // before 1.21 the shadow pass runs inside the world's render, so it would pass for a world draw
        if (Iris.renderingShadows()) world = inWorld = false;
        if (world) s.drawnInWorld = frame;
        if (s.stepped != frame && (world || inWorld && frame - s.drawnInWorld > 1)) {
            s.step(world, age / 20.0, bodyRotDeg, ox, oy, oz, hook, toWorld, boxes, length, radius, walkPos * 0.6662, Math.min(1, walkSpeed) * hips, side);
            s.stepped = frame;
        }
        if (s.t >= 0) s.aim(hook, Math.toRadians(bodyRotDeg));
        return s.rotation();
    }

    /** Whether a render that started from this pose draws in blocks: a GUI's starts scaled up to pixels. */
    public static boolean inBlocks(Matrix4fc root) {
        return sq(root.m00(), root.m01(), root.m02()) < 4;
    }

    /** Puts the rod as drawn into a hook's frame, turned with the body this draw shows. */
    private void aim(Matrix4fc hook, double body) {
        Vector3f d = new Vector3f(shown).rotateY((float) wrap(bodyYaw - body));
        new Matrix4f(hook).invert().transformDirection(d);
        if (d.lengthSquared() > 1e-10) local.set(d.normalize());
    }

    private Quaternionf rotation() {
        return new Quaternionf().rotationTo(0, 1, 0, local.x, local.y, local.z).rotateY(twist);
    }

    private void step(boolean world, double now, float bodyRotDeg, double ox, double oy, double oz, Matrix4fc hook, Matrix4fc toWorld,
                      Box[] boxes, float length, float radius, double walkPhase, double walkAmp, float side) {
        if (now == t) return; // no time has passed: taking this draw's hook would count as a movement in the next step
        Vector3f h = hook.transformPosition(new Vector3f());
        double nx = ox + h.x, ny = oy + h.y, nz = oz + h.z;
        double body = Math.toRadians(bodyRotDeg);
        Matrix4f[] now3 = new Matrix4f[boxes.length];
        for (int i = 0; i < boxes.length; i++) now3[i] = new Matrix4f(toWorld).mul(boxes[i].part());
        double dt = now - t;
        boolean jump = t < 0 || dt < 0 || dt > 0.5 || sq(nx - hx, ny - hy, nz - hz) > 16 || lastBoxes == null
            || lastBoxes.length != boxes.length;
        if (jump) {
            hx = nx;
            hy = ny;
            hz = nz;
            bx = px = nx;
            by = py = ny - length;
            bz = pz = nz;
            yaw = bodyYaw = body;
            yawVel = 0;
            t = now;
            dt = 0;
            lastBoxes = now3;
            lox = ox;
            loy = oy;
            loz = oz;
            phase = walkPhase;
            stride = walkAmp;
            sx = nx;
            sy = ny;
            sz = nz;
        }
        if (!jump && world != steppedInWorld) takeOver(nx - ox - (hx - lox), ny - oy - (hy - loy), nz - oz - (hz - loz), body, now3);
        steppedInWorld = world;
        double ex = 0, ey = 0, ez = 0;
        if (dt > 0) {
            double rx = nx - ox - (hx - lox), ry = ny - oy - (hy - loy), rz = nz - oz - (hz - loz);
            double rl = Math.sqrt(rx * rx + ry * ry + rz * rz), allowed = POSE_JUMP * dt + 0.005;
            if (rl > allowed) {
                double k = (rl - allowed) / rl;
                ex = rx * k;
                ey = ry * k;
                ez = rz * k;
            }
            int n = Math.min(60, (int) Math.ceil(dt / STEP));
            double hs = dt / n, damp = Math.exp(-DAMP * hs), g = GRAVITY * hs * hs;
            double lastBody = bodyYaw, dBody = wrap(body - lastBody);
            // how far the hook went round the body's axis: the body's turn and, in a pose pack, the torso's own
            double fromX = hx - lox, fromZ = hz - loz, toX = nx - ox, toZ = nz - oz;
            double hookTurn = fromX * fromX + fromZ * fromZ > 0.0064 && toX * toX + toZ * toZ > 0.0064
                ? wrap(Math.atan2(toZ, toX) - Math.atan2(fromZ, fromX)) : dBody;
            impact = 0;
            Matrix4f[] before = lastBoxes, cur = new Matrix4f[boxes.length];
            for (int i = 0; i < boxes.length; i++) cur[i] = new Matrix4f(before[i]);
            double cox = lox, coy = loy, coz = loz;
            double dPhase = walkPhase - phase;
            if (Math.abs(dPhase) > 3) dPhase = 0; // the walk animation restarted
            for (int k = 1; k <= n; k++) {
                double f = (double) k / n;
                double ax = hx + (nx - ex - hx) * f, ay = hy + (ny - ey - hy) * f, az = hz + (nz - ez - hz) * f;
                // the hips' stride motion, in the body's frame: forward with this side's leg, down at footfalls, sideways
                double ph = phase + dPhase * f, amp = stride + (walkAmp - stride) * f, yw = lastBody + dBody * f;
                double hookX = ax, hookZ = az;
                double surge = HIP_SURGE * amp * Math.cos(ph) * side, dip = HIP_DIP * amp * (Math.cos(2 * ph) - 1) / 2;
                double sway = HIP_SWAY * amp * Math.sin(ph);
                ax += -Math.sin(yw) * surge + Math.cos(yw) * sway;
                ay += dip;
                az += Math.cos(yw) * surge + Math.sin(yw) * sway;
                double hvx = ax - sx, hvy = ay - sy, hvz = az - sz;
                sx = ax;
                sy = ay;
                sz = az;
                // the body boxes and the entity's position, part way through the frame
                Matrix4f[] prev = cur;
                cur = new Matrix4f[boxes.length];
                for (int i = 0; i < boxes.length; i++) cur[i] = before[i].lerp(now3[i], (float) f, new Matrix4f());
                double pox = cox, poy = coy, poz = coz;
                cox = lox + (ox - lox) * f;
                coy = loy + (oy - loy) * f;
                coz = loz + (oz - loz) * f;

                // the weight rides the hook round the body's axis when the body turns, all but TURN_KEEP of it
                double turn = (1 - TURN_KEEP) * hookTurn / n, tx = hookX - cox, tz = hookZ - coz;
                double dx = tx * (Math.cos(turn) - 1) - tz * Math.sin(turn), dz = tx * Math.sin(turn) + tz * (Math.cos(turn) - 1);
                bx += dx;
                px += dx;
                bz += dz;
                pz += dz;

                // the swing (speed relative to the hook) is damped, not the speed the lantern shares with its wearer
                double vx = hvx + (bx - px - hvx) * damp, vy = hvy + (by - py - hvy) * damp, vz = hvz + (bz - pz - hvz) * damp;
                px = bx;
                py = by;
                pz = bz;
                bx += vx;
                by += vy - g;
                bz += vz;
                rod(ax, ay, az, length);
                for (int i = 0; i < boxes.length; i++) collide(boxes[i], cur[i], prev[i], cox, coy, coz, pox, poy, poz, hs, radius);
                ground(ay, length, radius, hs);
                rod(ax, ay, az, length);
                hinge(ax, ay, az, length, hs);
                // the lantern's yaw lags the body's (the hook turns it through a springy loop)
                double target = lastBody + dBody * f;
                double acc = TWIST_K * wrap(target - yaw) - TWIST_C * yawVel;
                yawVel += acc * hs;
                yaw += yawVel * hs;
            }
            bodyYaw = body;
            double tw = wrap(yaw - body);
            if (Math.abs(tw) > MAX_TWIST) {
                yaw = body + Math.copySign(MAX_TWIST, tw);
                yawVel = 0;
            }
            if (impact > CLINK_SPEED && now - lastClink > 0.35) {
                double strength = Math.min(1, (impact - CLINK_SPEED) / 1.5);
                if (preview) {
                    lastClink = now;
                    bumped = strength;
                } else {
                    impacts++;
                    if (Config.get().clinks && Config.get().clinkVolume > 0) clink(now, strength);
                }
            }
            t = now;
            phase = walkPhase;
            stride = walkAmp;
            lastBoxes = now3;
            lox = ox;
            loy = oy;
            loz = oz;
            // the pose switch happened between two frames: everything that hangs from the hook went with it
            bx += ex;
            by += ey;
            bz += ez;
            px += ex;
            py += ey;
            pz += ez;
            sx += ex;
            sy += ey;
            sz += ez;
        }
        hx = nx;
        hy = ny;
        hz = nz;
        // the rod as drawn eases toward the simulated one, so no single frame can throw it across
        Vector3f w = new Vector3f((float) (bx - hx), (float) (by - hy), (float) (bz - hz));
        double tw = wrap(yaw - body);
        if (w.lengthSquared() > 1e-10) {
            w.normalize();
            double sdt = now - shownT;
            if (jump || shownT < 0 || sdt <= 0 || sdt > 0.5) {
                shown.set(w);
                shownTwist = tw;
            } else {
                double ang = Math.acos(Math.max(-1, Math.min(1, shown.dot(w))));
                double stepA = Math.min(ang * (1 - Math.exp(-sdt / SHOW_TAU)), SHOW_RATE * sdt);
                Vector3f axis = shown.cross(w, new Vector3f());
                if (ang > 1e-6 && axis.lengthSquared() > 1e-12) {
                    axis.normalize();
                    shown.rotateAxis((float) stepA, axis.x, axis.y, axis.z).normalize();
                } else if (ang > 1e-6) {
                    shown.set(w);
                }
                double dtw = wrap(tw - shownTwist);
                shownTwist = wrap(shownTwist + Math.copySign(Math.min(Math.abs(dtw) * (1 - Math.exp(-sdt / SHOW_TAU)), SHOW_TWIST_RATE * sdt), dtw));
            }
            shownT = now;
        }
        aim(hook, body);
        twist = (float) shownTwist;
    }

    /**
     * The other kind of draw takes the swing over, and its body may stand elsewhere: that is no movement, so everything
     * that hangs from the hook goes to the new pose at once, without a kick from the body.
     */
    private void takeOver(double rx, double ry, double rz, double body, Matrix4f[] boxes) {
        float turn = (float) wrap(bodyYaw - body);
        Vector3f b = new Vector3f((float) (bx - hx), (float) (by - hy), (float) (bz - hz)).rotateY(turn);
        Vector3f p = new Vector3f((float) (px - hx), (float) (py - hy), (float) (pz - hz)).rotateY(turn);
        Vector3f s = new Vector3f((float) (sx - hx), (float) (sy - hy), (float) (sz - hz)).rotateY(turn);
        hx += rx;
        hy += ry;
        hz += rz;
        bx = hx + b.x;
        by = hy + b.y;
        bz = hz + b.z;
        px = hx + p.x;
        py = hy + p.y;
        pz = hz + p.z;
        sx = hx + s.x;
        sy = hy + s.y;
        sz = hz + s.z;
        shown.rotateY(turn);
        yaw -= turn;
        bodyYaw = body;
        lastBoxes = boxes;
    }

    /** Keeps the weight at rod length from the hook. */
    private void rod(double ax, double ay, double az, double length) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1e-9) {
            by = ay - length;
            return;
        }
        double k = length / len;
        bx = ax + dx * k;
        by = ay + dy * k;
        bz = az + dz * k;
    }

    /**
     * Moves the weight out of one box (the shortest way out of the box grown by the weight's radius) and fixes its
     * velocity: the approach relative to the box's surface stops, with a little bounce, and a surface moving into the
     * weight carries it along.
     */
    private void collide(Box b, Matrix4f m, Matrix4f mPrev, double ox, double oy, double oz, double pox, double poy, double poz,
                         double hs, float radius) {
        Matrix4f inv = new Matrix4f(m).invert();
        Vector3f p = inv.transformPosition(new Vector3f((float) (bx - ox), (float) (by - oy), (float) (bz - oz)));
        float dx = p.x - b.cx(), dy = p.y - b.cy(), dz = p.z - b.cz();
        float ex = b.hx() + radius - Math.abs(dx), ey = b.hy() + radius - Math.abs(dy), ez = b.hz() + radius - Math.abs(dz);
        if (ex <= 0 || ey <= 0 || ez <= 0) return;
        if (b.out() != 0) p.x = b.cx() + b.out() * (b.hx() + radius);
        else if (ex <= ey && ex <= ez) p.x += Math.copySign(ex, dx);
        else if (ey <= ez) p.y += Math.copySign(ey, dy);
        else p.z += Math.copySign(ez, dz);
        Vector3f w = m.transformPosition(new Vector3f(p));
        Vector3f wPrev = mPrev.transformPosition(new Vector3f(p));
        double nbx = ox + w.x, nby = oy + w.y, nbz = oz + w.z;
        // the surface point's velocity, and the push direction as the contact normal
        double sx = CARRY * (nbx - (pox + wPrev.x)) / hs, sy = CARRY * (nby - (poy + wPrev.y)) / hs, sz = CARRY * (nbz - (poz + wPrev.z)) / hs;
        double nx = nbx - bx, ny = nby - by, nz = nbz - bz;
        double len = Math.sqrt(nx * nx + ny * ny + nz * nz);
        double vx = (bx - px) / hs, vy = (by - py) / hs, vz = (bz - pz) / hs;
        if (len > 1e-9) {
            nx /= len;
            ny /= len;
            nz /= len;
            double rx = vx - sx, ry = vy - sy, rz = vz - sz;
            double vn = rx * nx + ry * ny + rz * nz;
            if (vn < 0) {
                impact = Math.max(impact, -vn);
                double k = (1 + BOUNCE) * vn;
                vx -= k * nx;
                vy -= k * ny;
                vz -= k * nz;
                // friction: the sliding part of the relative speed loses up to FRICTION times what the bump took
                double tx = rx - vn * nx, ty = ry - vn * ny, tz = rz - vn * nz;
                double tl = Math.sqrt(tx * tx + ty * ty + tz * tz);
                if (tl > 1e-9) {
                    double cut = Math.min(tl, FRICTION * -vn) / tl;
                    vx -= tx * cut;
                    vy -= ty * cut;
                    vz -= tz * cut;
                }
            }
        }
        bx = nbx;
        by = nby;
        bz = nbz;
        px = bx - vx * hs;
        py = by - vy * hs;
        pz = bz - vz * hs;
    }

    /**
     * The hinge stop: past MAX_SWING from straight down the weight is put back on the limit and its outward speed
     * stops (the handle hits the hook).
     */
    private void hinge(double ax, double ay, double az, double length, double hs) {
        double dx = bx - ax, dy = by - ay, dz = bz - az;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        double angle = Math.atan2(horiz, -dy);
        if (angle <= MAX_SWING || horiz < 1e-9) return;
        double vx = (bx - px) / hs, vy = (by - py) / hs, vz = (bz - pz) / hs;
        double ux = dx / horiz, uz = dz / horiz;
        bx = ax + ux * Math.sin(MAX_SWING) * length;
        by = ay - Math.cos(MAX_SWING) * length;
        bz = az + uz * Math.sin(MAX_SWING) * length;
        // the outward normal of the limit cone at this point: away from straight down, across the rod
        double nx = ux * Math.cos(MAX_SWING), ny = Math.sin(MAX_SWING), nz = uz * Math.cos(MAX_SWING);
        double vn = vx * nx + vy * ny + vz * nz;
        if (vn > 0) {
            vx -= vn * nx;
            vy -= vn * ny;
            vz -= vn * nz;
        }
        px = bx - vx * hs;
        py = by - vy * hs;
        pz = bz - vz * hs;
    }

    /** For the tests: the furthest the ground check has moved a weight up in one step, and how often it did. */
    public static double maxLift;
    public static int groundHits;

    /** Keeps the weight above solid ground (a bed, the floor of a crawl space). */
    private void ground(double hookY, double length, float radius, double hs) {
        ClientLevel lv = level;
        if (lv == null || preview) return;
        BlockPos at = BlockPos.containing(bx, by - radius, bz);
        BlockState st = lv.getBlockState(at);
        if (st.isAir()) return;
        VoxelShape shape = st.getCollisionShape(lv, at);
        if (shape.isEmpty()) return;
        double top = at.getY() + shape.max(Direction.Axis.Y);
        if (by - radius >= top) return;
        // a top the weight could only lie on with the rod past its hinge stop (a block standing beside the wearer, as
        // high as the hip or higher) is that block's side, not ground: the lift and the hinge threw the weight to and
        // fro every step, and its light with it
        if (top + radius > hookY - Math.cos(MAX_SWING) * length) return;
        // a block with more block above it is a wall the weight swung into, not ground: lifting the weight onto its
        // top threw it up the wall and the rod pulled it back every step
        BlockPos above = at.above();
        if (!lv.getBlockState(above).getCollisionShape(lv, above).isEmpty()) return;
        maxLift = Math.max(maxLift, top + radius - by);
        groundHits++;
        double vy = Math.max(0, (by - py) / hs);
        by = top + radius;
        py = by - vy * hs;
    }

    private void clink(double now, double strength) {
        ClientLevel lv = level;
        if (lv == null) return;
        lastClink = now;
        clinksPlayed++;
        lv.playLocalSound(bx, by, bz, SoundEvents.LANTERN_HIT, SoundSource.PLAYERS, loudness(strength),
            1.6F + (float) (Math.random() * 0.3), false);
    }

    /** A clink's volume for a bump this hard (0 to 1) at the player's volume setting. */
    public static float loudness(double strength) {
        return (float) ((0.05 + 0.1 * strength) * Config.get().clinkVolume / 100.0);
    }

    private static double sq(double x, double y, double z) {
        return x * x + y * y + z * z;
    }

    private static double wrap(double a) {
        while (a > Math.PI) a -= 2 * Math.PI;
        while (a < -Math.PI) a += 2 * Math.PI;
        return a;
    }
}
