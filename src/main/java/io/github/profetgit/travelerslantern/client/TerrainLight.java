package io.github.profetgit.travelerslantern.client;

import io.github.profetgit.travelerslantern.TravelersLantern;
import io.github.profetgit.travelerslantern.compat.Iris;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
//? if >=26.4 {
/*import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.ShaderSource;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import com.mojang.renderpearl.api.pipeline.UniformType;
import java.nio.ByteBuffer;
import java.util.function.Function;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;
*///?} else if <1.21.2 {
/*import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;
import java.nio.FloatBuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL20C;
*///?}

/**
 * The lanterns' light drawn by the terrain's own vertex shader (TerrainShaders): the vanilla renderer, Sodium 0.5 to 0.9
 * and Embeddium. Once a frame, before the terrain is drawn, the lanterns near the camera are written down for the shader.
 * DynamicLight goes into shader mode only when a patched terrain shader has really been compiled (26.4) or drawn with
 * (1.21.1, 1.20.1); with a shader pack, or a renderer whose shader looks different, chunk meshes light themselves as before.
 * 26.3 Fabric keeps its own LanternShader.
 */
public final class TerrainLight {
    private static final boolean OFF = Boolean.getBoolean("travelers_lantern.test.noShaderLight") || DynamicLight.NO_BLOCK_HOOK
        // it stores a colour in the light coordinates and draws them with its own terrain shader
        || TerrainLight.class.getClassLoader().getResource("colorful_lighting.mixins.json") != null;
    private static final int MAX = TerrainShaders.MAX;
    private static final float[] DATA = new float[MAX * 8];
    private static int count;
    private static volatile boolean patched, failed;

    private TerrainLight() {
    }

    /** Once a frame, before the terrain is drawn. The camera's place and where it looks. */
    public static void frame(double x, double y, double z, float lookX, float lookY, float lookZ) {
        if (OFF) return;
        Minecraft mc = Minecraft.getInstance();
        boolean on = patched && !failed && DynamicLight.enabled() && !Iris.packInUse();
        DynamicLight.shaderMode(mc, on);
        count = 0;
        if (on) {
            DynamicLight.shaderFrame(mc);
            collect(x, y, z, lookX, lookY, lookZ);
        }
        write();
    }

    private static void collect(double x, double y, double z, float lookX, float lookY, float lookZ) {
        Iterable<DynamicLight.Lit> lit = DynamicLight.LIT.values();
        if (DynamicLight.LIT.size() > MAX) {
            List<DynamicLight.Lit> near = new ArrayList<>(DynamicLight.LIT.values());
            near.sort(Comparator.comparingDouble(l -> (l.x() - x) * (l.x() - x) + (l.y() - y) * (l.y() - y) + (l.z() - z) * (l.z() - z)));
            lit = near;
        }
        for (DynamicLight.Lit l : lit) {
            float dx = (float) (l.x() - x), dy = (float) (l.y() - y), dz = (float) (l.z() - z);
            // all of its light is behind the camera
            if (dx * lookX + dy * lookY + dz * lookZ < -l.radius()) continue;
            int at = count * 8;
            DATA[at] = dx;
            DATA[at + 1] = dy;
            DATA[at + 2] = dz;
            DATA[at + 3] = l.level();
            DATA[at + 4] = l.level() / (l.radius() * l.radius());
            if (++count == MAX) return;
        }
    }

    private static void giveUp(String shader) {
        if (!failed) TravelersLantern.LOG.warn("Traveler's Lantern: the terrain shader {} is not one it knows; lighting the chunk meshes instead.", shader);
        failed = true;
    }

    //? if >=26.4 {
    /*private static final String BLOCK = "TlLanterns";
    private static final int SIZE = 16 + MAX * 32;
    private static final BindGroupLayout LAYOUT = BindGroupLayout.builder().withUniform(BLOCK, UniformType.UNIFORM_BUFFER).build();
    private static final Identifier VANILLA = Identifier.withDefaultNamespace("core/terrain");
    private static final Identifier SODIUM = Identifier.fromNamespaceAndPath("sodium", "blocks/block_layer_opaque");
    private static MappableRingBuffer ring;
    private static GpuBufferSlice current;
    private static int sent;

    private static void write() {
        if (ring == null) ring = new MappableRingBuffer(() -> "Traveler's Lantern lights", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, SIZE);
        else if (count == 0 && sent == 0) return;
        else ring.rotate();
        sent = count;
        GpuBuffer buffer = ring.currentBuffer();
        current = buffer.slice();
        try (GpuBufferSlice.MappedView view = buffer.map(0, 16 + Math.max(1, count) * 32, false, true)) {
            ByteBuffer out = view.data();
            int at = out.position();
            out.putInt(at, count);
            for (int i = 0; i < count * 8; i++) out.putFloat(at + 16 + i * 4, DATA[i]);
        }
    }

    // Every pass gets the block next to the game's own uniforms; one whose shader doesn't use it ignores it.
    public static void bind(RenderPass pass) {
        if (current == null) return;
        pass.setUniform(BLOCK, current);
        if (DynamicLight.COUNT && count > 0) DynamicLight.shaderDraws++;
    }

    private static boolean terrain(Identifier fragmentShader) {
        return !OFF && (VANILLA.equals(fragmentShader) || SODIUM.equals(fragmentShader));
    }

    // Terrain pipelines, vanilla's and Sodium's, declare the block their patched shader reads.
    public static void declare(Identifier fragmentShader, RenderPipeline.Builder builder) {
        if (terrain(fragmentShader)) builder.withBindGroupLayout(LAYOUT);
    }

    // Compiles a pipeline, a terrain one with the light in its shader. Vanilla's come from the resource reload's threads.
    public static CompiledRenderPipeline.Pending compile(RenderPipeline pipeline, ShaderSource source,
                                                         Function<ShaderSource, CompiledRenderPipeline.Pending> compiler) {
        Identifier shader = pipeline.getShaders().get(ShaderType.FRAGMENT);
        if (failed || !terrain(shader)) return compiler.apply(source);
        Patching patching = new Patching(source);
        CompiledRenderPipeline.Pending pending = compiler.apply(patching);
        if (!patching.missed && pending != CompiledRenderPipeline.Pending.NULL) {
            patched = true;
            return pending;
        }
        giveUp(shader.toString());
        return compiler.apply(source);
    }

    private static final class Patching implements ShaderSource {
        private final ShaderSource source;
        private volatile boolean missed;

        Patching(ShaderSource source) {
            this.source = source;
        }

        @Override
        public String getShader(Identifier id, ShaderType type) {
            String text = source.getShader(id, type);
            if (text == null || type != ShaderType.VERTEX || !terrain(id)) return text;
            String out = VANILLA.equals(id) ? TerrainShaders.vanilla(text) : TerrainShaders.sodium(text, true);
            if (out == null) missed = true;
            return out == null ? text : out;
        }

        @Override
        public ShaderSource.CachedIncludeSource getInclude(Identifier id) {
            return source.getInclude(id);
        }

        @Override
        public void close() {
        }
    }
    *///?} else if <1.21.2 {
    /*private static final FloatBuffer BUFFER = BufferUtils.createFloatBuffer(MAX * 8);
    private static final Int2ObjectOpenHashMap<Program> PROGRAMS = new Int2ObjectOpenHashMap<>();
    private static long serial;

    // One linked shader program: where its uniforms are, and what they hold.
    private static final class Program {
        int count, lanterns, sent;
        long serial = -1;
    }

    private static void write() {
        serial++;
        BUFFER.clear();
        BUFFER.put(DATA, 0, count * 8).flip();
    }

    // Sodium's or Embeddium's terrain vertex shader on its way to the compiler; any other shader comes back as it is.
    public static String sodiumSource(String text) {
        if (OFF || text == null || !text.contains("_vert_init();") || !text.contains("gl_Position")) return text;
        PROGRAMS.clear();
        String out = TerrainShaders.sodium(text, false);
        if (out == null) {
            giveUp("of Sodium or Embeddium");
            return text;
        }
        failed = false;
        return out;
    }

    // The same for vanilla's shaders.
    public static String vanillaSource(String text) {
        if (OFF || text == null) return text;
        PROGRAMS.clear();
        return TerrainShaders.vanillaLayer(text);
    }

    // A terrain program is bound: it gets this frame's lanterns. False when its shader is not patched.
    public static boolean use(int id) {
        if (OFF) return true;
        Program p = PROGRAMS.get(id);
        if (p == null) {
            p = new Program();
            p.count = GL20C.glGetUniformLocation(id, "tl_Count");
            p.lanterns = GL20C.glGetUniformLocation(id, "tl_Lantern");
            PROGRAMS.put(id, p);
        }
        if (p.count < 0 || p.lanterns < 0) return false;
        patched = true;
        if (DynamicLight.COUNT && count > 0) DynamicLight.shaderDraws++;
        if (p.serial == serial) return true;
        p.serial = serial;
        if (count == 0 && p.sent == 0) return true;
        GL20C.glUniform1i(p.count, count);
        if (count > 0) GL20C.glUniform4fv(p.lanterns, BUFFER);
        p.sent = count;
        return true;
    }

    // A vanilla terrain layer is about to be drawn.
    public static void layer(int id) {
        if (!use(id) && !Iris.packInUse()) giveUp("of the game");
    }

    // The layer is done: the same shader also draws falling and pushed blocks, whose light is in their vertices.
    public static void layerDone(int id) {
        Program p = PROGRAMS.get(id);
        if (p == null || p.sent == 0) return;
        GL20C.glUniform1i(p.count, 0);
        p.sent = 0;
        p.serial = -1;
    }
    *///?} else {
    private static void write() {
    }
    //?}
}
