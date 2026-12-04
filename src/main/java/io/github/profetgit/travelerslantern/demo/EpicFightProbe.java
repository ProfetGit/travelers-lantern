package io.github.profetgit.travelerslantern.demo;

import io.github.profetgit.travelerslantern.client.BeltLayer;
import net.minecraft.client.Minecraft;

import java.util.Locale;

/** Test only: Epic Fight through reflection (the test code never names its classes). */
final class EpicFightProbe {
    static float standY = Float.NaN, crouchY = Float.NaN, standX = Float.NaN, crouchX = Float.NaN;

    private EpicFightProbe() {
    }

    static boolean present() {
        try {
            Class.forName("yesman.epicfight.config.ClientConfig");
            return true;
        } catch (Throwable e) {
            return false;
        }
    }

    /** Epic Fight draws the player with its own body in every mode (players who turned the vanilla model off). */
    static void combatModel() {
        if (!present()) return;
        try {
            Class.forName("yesman.epicfight.config.ClientConfig").getField("enableOriginalModel").setBoolean(null, false);
            System.out.println("[bldemo] epic fight: own player model on");
        } catch (Throwable e) {
            System.out.println("[bldemo] epic fight: could not switch its model: " + e);
        }
    }

    static void sample(Minecraft mc, boolean crouched) {
        if (crouched) {
            crouchY = BeltLayer.hookY;
            crouchX = BeltLayer.hookX;
        } else {
            standY = BeltLayer.hookY;
            standX = BeltLayer.hookX;
        }
        System.out.println(String.format(Locale.ROOT, "[bldemo] hook %s height %.3f forward %.3f", crouched ? "crouched" : "standing", BeltLayer.hookY, BeltLayer.hookX));
    }
}
