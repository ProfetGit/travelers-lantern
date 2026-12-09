package io.github.profetgit.travelerslantern.client;

//? if >=26.3 || <1.21.2 {
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.profetgit.travelerslantern.TravelersLantern;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
//? if <26.4 {
import net.minecraft.client.renderer.texture.DynamicTexture;
//?}
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A put-out lantern: the block model's own shape, drawn with textures made from the active resource pack's (glow pixels
 * turned to dark glass). A pack can ship its own: assets/travelers_lantern/textures/block/&lt;block id path&gt;_off.png.
 * Made again whenever the models are (a resource reload).
 */
public final class UnlitModels {
    /** Test hooks: unlit lanterns drawn, glow pixels darkened in textures made so far, textures of the last one drawn. */
    public static long draws;
    public static int darkened;
    public static String last = "";

    /** One face: four corners (x, y, z, u, v within its texture) and its normal. */
    private record Face(float[] v, float nx, float ny, float nz) {
    }

    private record Made(Object model, Map<Identifier, List<Face>> faces) {
    }

    private static final Map<BlockState, Made> CACHE = new IdentityHashMap<>();

    private UnlitModels() {
    }

    //? if >=26.3 {
    public static void submit(BlockState state, PoseStack ps, net.minecraft.client.renderer.SubmitNodeCollector c, int light) {
        for (var e : made(state).faces().entrySet()) {
            c.submitCustomGeometry(ps, net.minecraft.client.renderer.rendertype.RenderTypes.entityCutout(e.getKey()),
                (pose, out) -> emit(e.getValue(), pose, out, light));
        }
        drew(state);
    }
    //?} else {
    /*public static void submit(BlockState state, PoseStack ps, net.minecraft.client.renderer.MultiBufferSource c, int light) {
        for (var e : made(state).faces().entrySet()) {
            emit(e.getValue(), ps.last(), c.getBuffer(net.minecraft.client.renderer.RenderType.entityCutout(e.getKey())), light);
        }
        drew(state);
    }
    *///?}

    private static void drew(BlockState state) {
        draws++;
        last = made(state).faces().keySet().toString();
    }

    private static void emit(List<Face> faces, PoseStack.Pose pose, VertexConsumer out, int light) {
        for (Face f : faces) {
            for (int i = 0; i < 20; i += 5) {
                float[] v = f.v();
                //? if >=1.21 {
                out.addVertex(pose, v[i], v[i + 1], v[i + 2]).setColor(-1).setUv(v[i + 3], v[i + 4])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, f.nx(), f.ny(), f.nz());
                //?} else {
                /*out.vertex(pose.pose(), v[i], v[i + 1], v[i + 2]).color(255, 255, 255, 255).uv(v[i + 3], v[i + 4])
                    .overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light).normal(pose.normal(), f.nx(), f.ny(), f.nz()).endVertex();
                *///?}
            }
        }
    }

    private static Made made(BlockState state) {
        Minecraft mc = Minecraft.getInstance();
        //? if >=26.3 {
        var model = mc.getModelManager().getBlockStateModelSet().get(state);
        //?} else {
        /*var model = mc.getBlockRenderer().getBlockModel(state);
        *///?}
        Made m = CACHE.get(state);
        if (m != null && m.model() == model) return m;
        Identifier block = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        Map<Identifier, List<Face>> faces = new LinkedHashMap<>();
        Map<TextureAtlasSprite, Identifier> textures = new IdentityHashMap<>();
        RandomSource random = RandomSource.create(42);
        //? if >=26.3 {
        TextureAtlasSprite main = model.particleMaterial().sprite();
        List<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(random, parts);
        List<net.minecraft.client.resources.model.geometry.BakedQuad> quads = new ArrayList<>();
        for (var part : parts) {
            for (Direction d : Direction.values()) quads.addAll(part.getQuads(d));
            quads.addAll(part.getQuads(null));
        }
        for (var q : quads) {
            TextureAtlasSprite sprite = q.materialInfo().sprite();
            float[] v = new float[20];
            for (int i = 0; i < 4; i++) {
                v[i * 5] = q.position(i).x();
                v[i * 5 + 1] = q.position(i).y();
                v[i * 5 + 2] = q.position(i).z();
                v[i * 5 + 3] = net.minecraft.client.model.geom.builders.UVPair.unpackU(q.packedUV(i));
                v[i * 5 + 4] = net.minecraft.client.model.geom.builders.UVPair.unpackV(q.packedUV(i));
            }
            add(faces, textures, block, sprite, sprite == main, v, q.direction());
        }
        //?} else {
        /*TextureAtlasSprite main = model.getParticleIcon();
        List<net.minecraft.client.renderer.block.model.BakedQuad> quads = new ArrayList<>();
        for (Direction d : Direction.values()) quads.addAll(model.getQuads(state, d, random));
        quads.addAll(model.getQuads(state, null, random));
        for (var q : quads) {
            int[] data = q.getVertices();
            float[] v = new float[20];
            for (int i = 0; i < 4; i++) {
                for (int k = 0; k < 3; k++) v[i * 5 + k] = Float.intBitsToFloat(data[i * 8 + k]);
                v[i * 5 + 3] = Float.intBitsToFloat(data[i * 8 + 4]);
                v[i * 5 + 4] = Float.intBitsToFloat(data[i * 8 + 5]);
            }
            add(faces, textures, block, q.getSprite(), q.getSprite() == main, v, q.getDirection());
        }
        // a model with no quads is drawn from the item (LanternModels): its sprite, flat, darkened
        if (quads.isEmpty()) flat(faces, block);
        *///?}
        m = new Made(model, faces);
        CACHE.put(state, m);
        return m;
    }

    /** v holds atlas coordinates; they become coordinates within the made texture (kept when there is none). */
    private static void add(Map<Identifier, List<Face>> faces, Map<TextureAtlasSprite, Identifier> textures, Identifier block,
                            TextureAtlasSprite sprite, boolean main, float[] v, Direction d) {
        Identifier texture = textures.computeIfAbsent(sprite, s -> texture(block, s, main));
        if (texture != null) {
            for (int i = 0; i < 20; i += 5) {
                v[i + 3] = (v[i + 3] - sprite.getU0()) / (sprite.getU1() - sprite.getU0());
                v[i + 4] = (v[i + 4] - sprite.getV0()) / (sprite.getV1() - sprite.getV0());
            }
        } else {
            texture = atlas();
        }
        faces.computeIfAbsent(texture, k -> new ArrayList<>()).add(new Face(v, d.getStepX(), d.getStepY(), d.getStepZ()));
    }

    private static Identifier atlas() {
        //? if >=26.3 {
        return net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS;
        //?} else {
        /*return net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;
        *///?}
    }

    //? if <1.21.2 {
    /*private static void flat(Map<Identifier, List<Face>> faces, Identifier block) {
        Identifier source = id(block.getNamespace(), "textures/item/" + block.getPath() + ".png");
        Identifier texture = id("travelers_lantern", "unlit/item/" + block.getNamespace() + "/" + block.getPath());
        try (NativeImage img = read(source)) {
            if (img == null) return;
            register(texture, dull(img, img.getWidth(), img.getWidth()));
        } catch (IOException e) {
            TravelersLantern.LOG.warn("Traveler's Lantern: cannot read {} ({})", source, e.toString());
            return;
        }
        faces.put(texture, List.of(
            new Face(new float[] {0.5F, 1, 0, 0, 0, 0.5F, 0, 0, 0, 1, 0.5F, 0, 1, 1, 1, 0.5F, 1, 1, 1, 0}, -1, 0, 0),
            new Face(new float[] {0.5F, 1, 1, 1, 0, 0.5F, 0, 1, 1, 1, 0.5F, 0, 0, 0, 1, 0.5F, 1, 0, 0, 0}, 1, 0, 0)));
    }
    *///?}

    /** The unlit texture for one sprite of a lantern model, or null if its file can't be read. */
    private static Identifier texture(Identifier block, TextureAtlasSprite sprite, boolean main) {
        Identifier name = sprite.contents().name();
        int w = sprite.contents().width(), h = sprite.contents().height();
        Identifier out = id("travelers_lantern", "unlit/" + block.getNamespace() + "/" + block.getPath() + "/" + name.getNamespace() + "/" + name.getPath());
        try {
            if (main) {
                try (NativeImage own = read(id("travelers_lantern", "textures/block/" + block.getPath() + "_off.png"))) {
                    if (own != null) {
                        NativeImage first = new NativeImage(own.getWidth(), Math.max(1, Math.min(own.getHeight(), own.getWidth() * h / w)), false);
                        for (int y = 0; y < first.getHeight(); y++) for (int x = 0; x < first.getWidth(); x++) set(first, x, y, get(own, x, y));
                        register(out, first);
                        return out;
                    }
                }
            }
            try (NativeImage img = read(id(name.getNamespace(), "textures/" + name.getPath() + ".png"))) {
                if (img == null) return null;
                register(out, dull(img, Math.min(w, img.getWidth()), Math.min(h, img.getHeight())));
                return out;
            }
        } catch (IOException e) {
            TravelersLantern.LOG.warn("Traveler's Lantern: cannot make the unlit texture of {} ({})", name, e.toString());
            return null;
        }
    }

    private static NativeImage read(Identifier file) throws IOException {
        var resource = Minecraft.getInstance().getResourceManager().getResource(file);
        if (resource.isEmpty()) return null;
        try (InputStream in = resource.get().open()) {
            return NativeImage.read(in);
        }
    }

    /**
     * The first animation frame with the flame out. The flame is what is bright and coloured, plus what touches it in
     * about its colour (and white): that turns to dark glass. Its colour elsewhere (light spilt on the cap) turns dull.
     * The rest, frame and chain, stays as it is.
     */
    private static NativeImage dull(NativeImage img, int w, int h) {
        int[] px = new int[w * h];
        float[][] hsv = new float[w * h][3];
        float top = 0;
        for (int i = 0; i < px.length; i++) {
            px[i] = get(img, i % w, i / w);
            java.awt.Color.RGBtoHSB(px[i] >> 16 & 255, px[i] >> 8 & 255, px[i] & 255, hsv[i]);
            if (px[i] >>> 24 != 0 && hsv[i][1] >= 0.2F) top = Math.max(top, hsv[i][2]);
        }
        float bright = top >= 0.88F ? 0.88F : top * 0.92F;
        boolean[] flame = new boolean[px.length];
        List<Float> hues = new ArrayList<>();
        java.util.ArrayDeque<Integer> open = new java.util.ArrayDeque<>();
        for (int i = 0; i < px.length; i++) {
            if (px[i] >>> 24 != 0 && hsv[i][1] >= 0.2F && hsv[i][2] >= bright) {
                flame[i] = true;
                hues.add(hsv[i][0]);
                open.add(i);
            }
        }
        while (!open.isEmpty()) {
            int i = open.poll();
            for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++) {
                int x = i % w + dx, y = i / w + dy, n = y * w + x;
                if (x < 0 || y < 0 || x >= w || y >= h || flame[n] || px[n] >>> 24 == 0) continue;
                boolean white = hsv[n][2] >= bright && hsv[n][1] < 0.2F;
                if (white || hsv[n][1] >= 0.3F && near(hues, hsv[n][0])) {
                    flame[n] = true;
                    open.add(n);
                }
            }
        }
        NativeImage out = new NativeImage(w, h, false);
        for (int i = 0; i < px.length; i++) {
            int p = px[i];
            float lum = (0.299F * (p >> 16 & 255) + 0.587F * (p >> 8 & 255) + 0.114F * (p & 255)) / 255F;
            if (flame[i]) {
                p = p & 0xFF000000 | java.awt.Color.HSBtoRGB(hsv[i][0], 0.18F, 0.10F + 0.16F * lum) & 0xFFFFFF;
                darkened++;
            } else if (p >>> 24 != 0 && hsv[i][1] >= 0.5F && near(hues, hsv[i][0])) {
                p = p & 0xFF000000 | java.awt.Color.HSBtoRGB(hsv[i][0], 0.2F, lum * 0.8F) & 0xFFFFFF;
                darkened++;
            }
            set(out, i % w, i / w, p);
        }
        return out;
    }

    private static boolean near(List<Float> hues, float hue) {
        for (float other : hues) {
            float d = Math.abs(other - hue);
            if (Math.min(d, 1 - d) <= 0.05F) return true;
        }
        return false;
    }

    /** ARGB, whichever way this version stores it. */
    private static int get(NativeImage img, int x, int y) {
        //? if >=26.3 {
        return img.getPixel(x, y);
        //?} else {
        /*return swap(img.getPixelRGBA(x, y));
        *///?}
    }

    private static void set(NativeImage img, int x, int y, int argb) {
        //? if >=26.3 {
        img.setPixel(x, y, argb);
        //?} else {
        /*img.setPixelRGBA(x, y, swap(argb));
        *///?}
    }

    //? if <1.21.2 {
    /*private static int swap(int c) {
        return c & 0xFF00FF00 | (c & 0xFF) << 16 | c >> 16 & 0xFF;
    }
    *///?}

    //? if >=26.4 {
    /*private static final java.util.Map<Identifier, net.minecraft.client.renderer.texture.TextureResources> OWN = new java.util.HashMap<>();
    *///?}

    private static void register(Identifier id, NativeImage img) {
        //? if >=26.4 {
        /*try (img) {
            var made = net.minecraft.client.renderer.texture.TextureResources.from2dImage(id::toString, img);
            Minecraft.getInstance().getTextureManager().registerProvider(id, new net.minecraft.client.renderer.texture.ExternalTextureProvider(made));
            var old = OWN.put(id, made);
            if (old != null) old.close();
        }
        *///?} elif >=26.3 {
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img));
        //?} else {
        /*Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(img));
        *///?}
    }

    private static Identifier id(String namespace, String path) {
        //? if >=1.21 {
        return Identifier.fromNamespaceAndPath(namespace, path);
        //?} else {
        /*return new Identifier(namespace, path);
        *///?}
    }
}
//?}
