package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadInfo;
import java.lang.management.ThreadMXBean;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Scene "lightperf": what the light costs at night with the frame cap off. Four segments (standing, walking and sprinting
 * in a circle, quick half turns), each after a warm-up: sections marked for a rebuild a second, frame times, and the CPU
 * time of the chunk-building threads and of all threads. Var perf=hand keeps the lantern in the hand and the belt empty
 * (no light of ours: the floor, or another dynamic light mod's cost). Measures only; nothing here passes or fails.
 */
final class LightPerfScene {
    private static final boolean HAND = "hand".equals(System.getProperty("travelers_lantern.demo.perf"));
    private static final String[] NAMES = {"idle", "walk", "sprint", "turn"};
    private static final int START = 40, WARM = 100, MEASURE = 300, SEGMENT = WARM + MEASURE;
    static final int LENGTH = START + NAMES.length * SEGMENT + 2;
    private static final Pattern BUILDERS = Pattern.compile("(?i)chunk|worker|sodium|embeddium");
    private static final ThreadMXBean THREADS = ManagementFactory.getThreadMXBean();

    private static final List<Long> frames = new ArrayList<>();
    private static final Map<Long, Long> cpu = new HashMap<>();
    private static boolean measuring;
    private static long lastFrame, since, sections, updates, frameUpdates, nanos, bytes;
    private static int cap;

    private LightPerfScene() {
    }

    static void start(Minecraft mc) {
        cap = mc.options.framerateLimit().get();
        mc.options.framerateLimit().set(260);
    }

    static void tick(Minecraft mc, int t) {
        if (t == 10 && !HAND && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t < START) return;
        int seg = (t - START) / SEGMENT, at = (t - START) % SEGMENT;
        if (seg >= NAMES.length) {
            Director.release(mc);
            return;
        }
        String name = NAMES[seg];
        Director.hold(mc.options.keyUp, "walk".equals(name) || "sprint".equals(name));
        Director.hold(mc.options.keySprint, "sprint".equals(name));
        float yaw = mc.player.getYRot();
        if ("walk".equals(name)) yaw += 1.5F;
        if ("sprint".equals(name)) yaw += 2F;
        if ("turn".equals(name)) {
            float u = Math.min(1, (at % 20) / 5F);
            yaw = -90 + 180 * (at / 20 % 2 == 0 ? u : 1 - u);
        }
        mc.player.setYRot(yaw);
        mc.player.setYHeadRot(yaw);
        if (at == WARM) begin();
        if (at == SEGMENT - 1) end(name);
    }

    static void onFrame() {
        if (!measuring) return;
        long now = System.nanoTime();
        if (lastFrame != 0) frames.add(now - lastFrame);
        lastFrame = now;
    }

    private static void begin() {
        frames.clear();
        cpu.clear();
        for (long id : THREADS.getAllThreadIds()) cpu.put(id, THREADS.getThreadCpuTime(id));
        sections = DynamicLight.rebuilt;
        updates = DynamicLight.busyTicks;
        frameUpdates = DynamicLight.shaderUpdates;
        nanos = DynamicLight.shaderNanos;
        bytes = DynamicLight.shaderBytes;
        lastFrame = 0;
        since = System.nanoTime();
        measuring = true;
    }

    private static void end(String name) {
        measuring = false;
        double s = (System.nanoTime() - since) / 1e9;
        long builders = 0, all = 0;
        Map<String, Long> byName = new HashMap<>();
        for (long id : THREADS.getAllThreadIds()) {
            ThreadInfo info = THREADS.getThreadInfo(id);
            long used = THREADS.getThreadCpuTime(id) - cpu.getOrDefault(id, 0L);
            if (info == null || used <= 0) continue;
            all += used;
            if (BUILDERS.matcher(info.getThreadName()).find()) builders += used;
            byName.merge(info.getThreadName().replaceAll("[-# ]*\\d+$", ""), used, Long::sum);
        }
        Collections.sort(frames);
        int n = frames.size();
        long ran = DynamicLight.shaderUpdates - frameUpdates;
        System.out.println(String.format(Locale.ROOT, "[bldemo] perf update %s shader=%b per_frame_us=%.2f per_frame_bytes=%d updates=%d", name,
            DynamicLight.shaderMode(), ran == 0 ? 0 : (DynamicLight.shaderNanos - nanos) / 1e3 / ran, ran == 0 ? 0 : (DynamicLight.shaderBytes - bytes) / ran, ran));
        Director.check("perf_" + name, n > 0, String.format(Locale.ROOT,
            "seconds=%.1f sections_per_s=%.1f updates_per_s=%.1f frames=%d p50_ms=%.2f p99_ms=%.2f builder_cpu_ms_per_s=%.1f all_cpu_ms_per_s=%.1f",
            s, (DynamicLight.rebuilt - sections) / s, (DynamicLight.busyTicks - updates) / s, n,
            n == 0 ? 0 : frames.get(n / 2) / 1e6, n == 0 ? 0 : frames.get(n * 99 / 100) / 1e6, builders / s / 1e6, all / s / 1e6));
        System.out.println("[bldemo] perf threads " + name + " " + byName.entrySet().stream()
            .sorted((a, b) -> Long.compare(b.getValue(), a.getValue())).limit(8)
            .map(e -> e.getKey() + "=" + e.getValue() / 1_000_000 + "ms").toList());
    }

    static void end(Minecraft mc) {
        mc.options.framerateLimit().set(cap);
    }
}
