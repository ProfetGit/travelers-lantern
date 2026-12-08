package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Scene "packswitch" (with the shaders add-on): the shader pack is switched off and on again in a running game. With a
 * pack the chunk meshes carry the light, without one the terrain shader does; nothing may crash either way.
 */
final class PackSwitchScene {
    static final int LENGTH = 320;
    private static long sections, draws;

    private PackSwitchScene() {
    }

    static void start(Minecraft mc) {
        Director.cmd(mc, "give " + Director.name(mc) + " minecraft:lantern");
    }

    static void tick(Minecraft mc, int t) {
        if (t == 10 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (!Director.present("net.irisshaders.iris.api.v0.IrisApi")) return;
        if (t == 5) sections = DynamicLight.rebuilt;
        Director.hold(mc.options.keyUp, t % 100 >= 50 && t % 100 < 80 && t < 300);
        if (t == 40) pack = Director.shadersOn();
        if (!pack) return;
        if (t == 90) report("pack_on", false);
        if (t == 100) shaders(false);
        if (t == 140) begin();
        if (t == 190) report("pack_off", true);
        if (t == 192) Director.still(mc, "pack_off");
        if (t == 200) shaders(true);
        if (t == 240) begin();
        if (t == 290) report("pack_on_again", false);
        if (t == 292) Director.still(mc, "pack_on_again");
    }

    private static boolean pack;

    private static void begin() {
        sections = DynamicLight.rebuilt;
        draws = DynamicLight.shaderDraws;
    }

    private static void report(String name, boolean shader) {
        boolean on = DynamicLight.shaderMode();
        long rebuilt = DynamicLight.rebuilt - sections, drawn = DynamicLight.shaderDraws - draws;
        Director.check(name, Director.shadersOn() != shader && on == shader && (shader ? rebuilt == 0 && drawn > 0 : rebuilt > 0),
            String.format(Locale.ROOT, "pack %b, terrain shader light %b; %d sections rebuilt, %d draws with a lantern", Director.shadersOn(), on, rebuilt, drawn));
        begin();
    }

    private static void shaders(boolean enabled) {
        try {
            Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
            Object config = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
            Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, enabled);
        } catch (ReflectiveOperationException e) {
            Director.check("switch", false, e.toString());
        }
    }
}
