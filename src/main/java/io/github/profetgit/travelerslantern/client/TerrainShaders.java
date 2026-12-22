package io.github.profetgit.travelerslantern.client;

/**
 * Text patches that put the lanterns' light into the terrain's vertex shaders: right before a corner's colour is looked
 * up in the lightmap, its block light is raised to the brightest lantern there. The one lightmap lookup the shader does
 * anyway turns that into brightness, so nothing is added per pixel and no mesh is ever rebuilt for a lantern. Only a line
 * is added, the shader's own lines stay as they are, so other mods' patches still find theirs.
 *
 * <p>The shader gets up to MAX lanterns as two vec4 each: position relative to the camera and level, then the falloff
 * (level / radius²) and three spare numbers. Same curve as DynamicLight.falloff, without its square root or a normal.
 */
public final class TerrainShaders {
    static final int MAX = 16;
    private static final String MAIN = "void main()";

    private static final String LEVEL = """

        float tl_level(vec3 pos) {
            float best = 0.0;
            for (int i = 0; i < tl_Count; i++) {
                vec3 d = pos - tl_Lantern[2 * i].xyz;
                best = max(best, tl_Lantern[2 * i].w - dot(d, d) * tl_Lantern[2 * i + 1].x);
            }
            return min(best, 15.0);
        }

        """;
    private static final String UNIFORMS = "uniform int tl_Count;\nuniform vec4 tl_Lantern[" + 2 * MAX + "];\n" + LEVEL;
    private static final String BLOCK = "layout(std140) uniform TlLanterns {\n    ivec4 tl_Meta;\n    vec4 tl_Lantern[" + 2 * MAX + "];\n};\n#define tl_Count tl_Meta.x\n" + LEVEL;

    private TerrainShaders() {
    }

    /** Sodium's (all versions) and Embeddium's block_layer_opaque.vsh; null when the text is not the one this knows. */
    static String sodium(String text, boolean block) {
        String lit = "v_Color = _vert_color * ";
        if (!once(text, MAIN) || !once(text, lit) || !once(text, "vec3 position = ") || !text.contains("_vert_tex_light_coord")) return null;
        // Embeddium hands the raw 0..255 light to its own lookup, Sodium one that is already a texture coordinate
        String raise = text.contains("_sample_lightmap(u_LightTex")
            ? "_vert_tex_light_coord.x = max(_vert_tex_light_coord.x, int(tl_level(position) * 16.0 + 0.5));"
            : "_vert_tex_light_coord.x = max(_vert_tex_light_coord.x, (tl_level(position) * 16.0 + 8.0) / 256.0);";
        return patched(text, block, lit, raise + "\n    " + lit);
    }

    /** Vanilla 26.4's core/terrain.vsh. */
    static String vanilla(String text) {
        String lit = "vertexColor = vertexData.color * ";
        if (!once(text, MAIN) || !once(text, lit) || !once(text, "vec3 pos = ")) return null;
        return patched(text, true, lit, "vertexData.UV2.x = max(vertexData.UV2.x, tl_level(pos) * (16.0 / 255.0));\n    " + lit);
    }

    /** The five vanilla terrain layers' vertex shaders before 1.21.2 (rendertype_solid.vsh and so on); any other text comes back as it is. */
    static String vanillaLayer(String text) {
        String lit = "minecraft_sample_lightmap(Sampler2, UV2)", pos = "vec3 pos = Position + ChunkOffset;";
        if (!once(text, MAIN) || !once(text, lit) || !once(text, pos)) return text;
        return patched(text, false, lit, "minecraft_sample_lightmap(Sampler2, ivec2(max(UV2.x, int(tl_level(pos) * 16.0 + 0.5)), UV2.y))");
    }

    private static String patched(String text, boolean block, String from, String to) {
        return text.replace(from, to).replace(MAIN, (block ? BLOCK : UNIFORMS) + MAIN);
    }

    private static boolean once(String text, String part) {
        int at = text.indexOf(part);
        return at >= 0 && text.indexOf(part, at + 1) < 0;
    }
}
