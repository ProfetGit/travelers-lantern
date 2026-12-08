package io.github.profetgit.travelerslantern.demo;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.profetgit.travelerslantern.Unlit;
import io.github.profetgit.travelerslantern.client.BeltClient;
import io.github.profetgit.travelerslantern.client.DynamicLight;
import io.github.profetgit.travelerslantern.client.Keys;
import java.util.Locale;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;

/**
 * Scene "unlit": at night the lantern is put out with the key and lit again, checking its light on the wearer and the
 * ground, the server's light cell and which model is drawn. Then by day, stills lit and put out, lantern and soul lantern.
 * Add --var cam=close for the pictures. Addon "recolor": the same through a resource pack's lantern texture.
 */
final class UnlitScene {
    static final int LENGTH = 285;
    private static long drawsBefore;

    private UnlitScene() {
    }

    static void start(Minecraft mc) {
        String p = Director.name(mc);
        Director.cmd(mc, "clear " + p, "item replace entity " + p + " armor.body with air", "give " + p + " minecraft:lantern");
    }

    static void tick(Minecraft mc, int t) {
        if (!Unlit.SUPPORTED) {
            if (t == 0) Director.check("unlit", true, "not in this version: skipped");
            return;
        }
        if (t == 0) {
            Keys.FLAME.setKey(InputConstants.getKey("key.keyboard.apostrophe"));
            KeyMapping.resetMapping();
        }
        if (t == 10 && BeltClient.beltOf(mc.player).isEmpty()) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 40) {
            light(mc, "lit_before", true);
            drawsBefore = draws();
            Director.check("lit_model", drawsBefore == 0, drawsBefore + " unlit draws while lit");
            press();
        }
        if (t == 70) {
            light(mc, "out", false);
            Director.check("unlit_model", draws() > drawsBefore, (draws() - drawsBefore) + " unlit draws, textures " + textures());
            Director.check("server_dark", Director.serverCell(mc) == null, "server light cell " + Director.serverCell(mc));
            press();
        }
        if (t == 100) {
            light(mc, "lit_again", true);
            drawsBefore = draws();
        }
        if (t == 105) {
            Director.check("lit_model_again", draws() == drawsBefore, (draws() - drawsBefore) + " unlit draws after lighting it");
            Director.cmd(mc, "time set 6000");
        }
        if (t == 130) Director.still(mc, "lantern_lit");
        if (t == 132) press();
        if (t == 155) Director.still(mc, "lantern_out");
        if (t == 157) hold(mc, "soul_lantern");
        if (t == 160 || t == 166) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 195) Director.still(mc, "soul_out");
        if (t == 197) press();
        if (t == 220) Director.still(mc, "soul_lit");
        if (t == 222) hold(mc, "copper_lantern");
        if (t == 225 || t == 231) KeyMapping.click(Keys.TOGGLE.getDefaultKey());
        if (t == 255) Director.still(mc, "copper_lit");
        if (t == 257) press();
        if (t == 280) {
            Director.still(mc, "copper_out");
            Director.check("belt_swapped", BeltClient.beltOf(mc.player).getItem().toString().contains("lantern"), "belt " + BeltClient.beltOf(mc.player));
        }
    }

    private static void hold(Minecraft mc, String item) {
        Director.cmd(mc, "item replace entity " + Director.name(mc) + " weapon.mainhand with minecraft:" + item);
    }

    private static void press() {
        KeyMapping.click(InputConstants.getKey("key.keyboard.apostrophe"));
    }

    private static long draws() {
        //? if >=26.3 || <1.21.2 {
        return io.github.profetgit.travelerslantern.client.UnlitModels.draws;
        //?} else {
        /*return 0;
        *///?}
    }

    private static String textures() {
        //? if >=26.3 || <1.21.2 {
        return io.github.profetgit.travelerslantern.client.UnlitModels.last + ", " + io.github.profetgit.travelerslantern.client.UnlitModels.darkened + " glow pixels darkened";
        //?} else {
        /*return "";
        *///?}
    }

    private static void light(Minecraft mc, String name, boolean on) {
        float partial = io.github.profetgit.travelerslantern.Compat.partialTick(mc);
        float self = (mc.getEntityRenderDispatcher().getPackedLightCoords(mc.player, partial) & 0xFFFF) / 16F;
        float ground = DynamicLight.at(mc.player.getX(), mc.player.getY(), mc.player.getZ() - 2);
        boolean source = DynamicLight.sourceOf(mc.player.getId()) != null;
        boolean ok = on ? source && self > 10 && ground > 9 : !source && self == 0 && ground == 0;
        Director.check(name, ok, String.format(Locale.ROOT, "wearer lit %.2f, ground 2 blocks off %.2f, light source %b", self, ground, source));
    }

    static void end(Minecraft mc) {
        if (!Unlit.SUPPORTED) return;
        if (BeltClient.unlit(mc.player)) press();
        Keys.FLAME.setKey(InputConstants.UNKNOWN);
        KeyMapping.resetMapping();
    }
}
