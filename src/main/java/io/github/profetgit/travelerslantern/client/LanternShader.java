package io.github.profetgit.travelerslantern.client;

//? if >=26.3 && fabric {
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.pipeline.CompiledRenderPipeline;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.ShaderSource;
import com.mojang.renderpearl.api.pipeline.ShaderType;
import io.github.profetgit.travelerslantern.TravelersLantern;
import io.github.profetgit.travelerslantern.compat.Iris;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MappableRingBuffer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;

/**
 * The lanterns' light drawn by Sodium's terrain shader, per pixel, so nothing is rebuilt when a lantern moves. The shader
 * gets a uniform block with up to MAX lanterns, positions relative to the camera, and does what DynamicLight.atFace does,
 * with the face's normal taken from the screen-space derivatives of the position. Shader mode starts only once every
 * hook has run: the terrain draw asked for its pipeline through us, the patched shader compiled, and the block is written
 * from the level render. Anything missing, or a shader pack in use, leaves the chunk meshes to light themselves.
 */
public final class LanternShader {
    private static final boolean OFF = Boolean.getBoolean("travelers_lantern.test.noShaderLight") || DynamicLight.NO_BLOCK_HOOK;
    private static final String UNIFORM = "u_Lanterns";
    private static final Identifier TERRAIN = Identifier.fromNamespaceAndPath("sodium", "blocks/block_layer_opaque");
    private static final int MAX = 16, SIZE = 16 + MAX * 32;

    private static MappableRingBuffer ring;
    private static GpuBuffer current, none;
    private static int count;
    private static boolean binding, patched, failed;

    private LanternShader() {
    }

    /** Once a frame, after the entities have moved the swings and before the terrain is drawn. */
    public static void frame(Vec3 camera) {
        if (OFF) return;
        Minecraft mc = Minecraft.getInstance();
        boolean on = patched && !failed && DynamicLight.enabled() && !Iris.packInUse();
        DynamicLight.shaderMode(mc, on);
        if (on) DynamicLight.shaderFrame(mc);
        if (ring == null) ring = new MappableRingBuffer(() -> "Traveler's Lantern lights", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_MAP_WRITE, SIZE);
        else ring.rotate();
        current = ring.currentBuffer();
        try (GpuBufferSlice.MappedView view = current.map(false, true)) {
            count = write(view.data(), on ? camera : null);
        }
    }

    private static int write(ByteBuffer out, Vec3 camera) {
        int n = 0, start = out.position();
        if (camera != null) {
            Iterable<DynamicLight.Lit> lit = DynamicLight.LIT.values();
            if (DynamicLight.LIT.size() > MAX) {
                List<DynamicLight.Lit> near = new ArrayList<>(DynamicLight.LIT.values());
                near.sort(Comparator.comparingDouble(l -> camera.distanceToSqr(l.x(), l.y(), l.z())));
                lit = near.subList(0, MAX);
            }
            for (DynamicLight.Lit l : lit) {
                int at = start + 16 + n * 32;
                out.putFloat(at, (float) (l.x() - camera.x)).putFloat(at + 4, (float) (l.y() - camera.y))
                    .putFloat(at + 8, (float) (l.z() - camera.z)).putFloat(at + 12, l.level())
                    .putFloat(at + 16, l.radius()).putFloat(at + 20, (float) (l.wearerX() - camera.x))
                    .putFloat(at + 24, (float) (l.wearerZ() - camera.z)).putFloat(at + 28, 0);
                n++;
            }
        }
        out.putInt(start, n);
        return n;
    }

    /** A terrain draw asks for its pipeline: the block is bound for it, and a compile on the way is patched. */
    public static CompiledRenderPipeline terrain(RenderPass pass, Supplier<CompiledRenderPipeline> original) {
        // the layout declares the block, so every terrain draw binds one: with no lanterns while none has been written
        if (current == null) {
            if (none == null) none = RenderSystem.getDevice().createBuffer(() -> "Traveler's Lantern no lights", GpuBuffer.USAGE_UNIFORM, ByteBuffer.allocateDirect(SIZE));
            pass.setUniform(UNIFORM, none);
            return original.get();
        }
        pass.setUniform(UNIFORM, current);
        if (DynamicLight.COUNT && count > 0) DynamicLight.shaderDraws++;
        binding = true;
        try {
            return original.get();
        } finally {
            binding = false;
        }
    }

    //? if >=26.4 {
    /*public static CompiledRenderPipeline.Pending compile(RenderPipeline pipeline, ShaderSource source,
                                                         Function<ShaderSource, CompiledRenderPipeline.Pending> original) {
        if (!wanted(pipeline)) return original.apply(source);
        Patching patching = new Patching(source);
        CompiledRenderPipeline made = finish(original.apply(patching));
        if (made != null && !patching.missed) {
            patched = true;
            return () -> made;
        }
        giveUp(pipeline);
        return made != null ? () -> made : original.apply(source);
    }
    *///?} else {
    public static CompletableFuture<CompiledRenderPipeline.Pending> compile(GpuDevice device, RenderPipeline pipeline, ShaderSource source,
                                                                           Executor executor, Operation<CompletableFuture<CompiledRenderPipeline.Pending>> original) {
        if (!wanted(pipeline)) return original.call(device, pipeline, source, executor);
        Patching patching = new Patching(source);
        CompletableFuture<CompiledRenderPipeline.Pending> compiling = original.call(device, pipeline, patching, executor);
        return CompletableFuture.completedFuture(() -> {
            CompiledRenderPipeline made = finish(compiling.join());
            if (made != null && !patching.missed) {
                patched = true;
                return made;
            }
            giveUp(pipeline);
            return made != null ? made : original.call(device, pipeline, source, executor).join().finishCompile();
        });
    }
    //?}

    private static boolean wanted(RenderPipeline pipeline) {
        return binding && !OFF && !failed && TERRAIN.equals(pipeline.getShaders().get(ShaderType.FRAGMENT)) && declared(pipeline);
    }

    private static CompiledRenderPipeline finish(CompiledRenderPipeline.Pending pending) {
        try {
            return pending.finishCompile();
        } catch (RuntimeException e) {
            TravelersLantern.LOG.warn("Traveler's Lantern: the terrain shader with the lantern light did not compile", e);
            return null;
        }
    }

    private static void giveUp(RenderPipeline pipeline) {
        failed = true;
        TravelersLantern.LOG.warn("Traveler's Lantern: cannot draw the light in the terrain shader ({}); lighting the chunk meshes instead.", pipeline.getLocation());
    }

    private static boolean declared(RenderPipeline pipeline) {
        return pipeline.getBindGroupLayouts().stream().anyMatch(group -> group.uniforms().stream().anyMatch(u -> u.name().equals(UNIFORM)));
    }

    private static final class Patching implements ShaderSource {
        private final ShaderSource source;
        volatile boolean missed;

        Patching(ShaderSource source) {
            this.source = source;
        }

        @Override
        public String getShader(Identifier id, ShaderType type) {
            String text = source.getShader(id, type);
            if (text == null || !TERRAIN.equals(id)) return text;
            String out = type == ShaderType.VERTEX ? vertex(text) : type == ShaderType.FRAGMENT ? fragment(text) : text;
            if (out == null) {
                missed = true;
                return text;
            }
            return out;
        }

        @Override
        public ShaderSource.CachedIncludeSource getInclude(Identifier id) {
            return source.getInclude(id);
        }

        @Override
        public void close() {
        }
    }

    private static final String MAIN = "void main()";

    private static String vertex(String text) {
        String lit = "v_Color = _vert_color * texture(u_LightTex, _vert_tex_light_coord);";
        if (!text.contains(MAIN) || !text.contains(lit)) return null;
        return text.replace(MAIN, """
            #ifndef OIT_ALPHA_ONLY
            layout(location = 4) out vec3 tl_Pos;
            layout(location = 5) out vec4 tl_VertColor;
            layout(location = 6) out vec2 tl_Light;
            #endif

            """ + MAIN).replace(lit, lit + """

                tl_Pos = position;
                tl_VertColor = _vert_color;
                tl_Light = _vert_tex_light_coord;""");
    }

    private static String fragment(String text) {
        String lit = "color *= v_Color;";
        if (!text.contains(MAIN) || !text.contains(lit)) return null;
        String light = String.format(Locale.ROOT, """
            #ifndef OIT_ALPHA_ONLY
            layout(location = 4) in vec3 tl_Pos;
            layout(location = 5) in vec4 tl_VertColor;
            layout(location = 6) in vec2 tl_Light;
            uniform sampler2D u_LightTex;
            layout(std140) uniform u_Lanterns {
                ivec4 tl_Count;
                vec4 tl_Source[%d];
            };

            vec4 tl_apply(vec4 lit) {
                if (tl_Count.x == 0) return lit;
                vec3 n = cross(dFdx(tl_Pos), dFdy(tl_Pos));
                float len = length(n);
                n = len > 1e-14 ? n / len : vec3(0.0);
                if (dot(n, tl_Pos) > 0.0) n = -n;
                float best = 0.0;
                for (int i = 0; i < tl_Count.x; i++) {
                    vec4 at = tl_Source[2 * i];
                    vec4 more = tl_Source[2 * i + 1];
                    vec3 d = tl_Pos - at.xyz;
                    float d2 = dot(d, d), r2 = more.x * more.x;
                    if (d2 >= r2) continue;
                    vec3 f = vec3(tl_Pos.x - more.y, d.y - %f, tl_Pos.z - more.z);
                    float facing = -dot(f, n) / sqrt(max(dot(f, f), 1e-4));
                    float front = smoothstep(0.0, 1.0, (facing - %f) / %f);
                    best = max(best, at.w * (1.0 - d2 / r2) * front);
                }
                float x = (min(best, 15.0) * 16.0 + 8.0) / 256.0;
                if (x <= tl_Light.x) return lit;
                // added as a difference, so it joins the per-vertex colour without a seam where the lantern's light ends
                vec3 gain = textureLod(u_LightTex, vec2(x, tl_Light.y), 0.0).rgb - textureLod(u_LightTex, tl_Light, 0.0).rgb;
                return vec4(lit.rgb + tl_VertColor.rgb * gain, lit.a);
            }
            #endif

            """, 2 * MAX, DynamicLight.FACE_RAISE, DynamicLight.FACE_BEHIND, DynamicLight.FACE_FRONT - DynamicLight.FACE_BEHIND);
        return text.replace(MAIN, light + MAIN).replace(lit, """
            #ifndef OIT_ALPHA_ONLY
                color *= tl_apply(v_Color);
            #else
                color *= v_Color;
            #endif""");
    }
}
//?}
