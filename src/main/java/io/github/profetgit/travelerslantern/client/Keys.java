package io.github.profetgit.travelerslantern.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;

/** B hangs a lantern on the belt or takes it off. Added to the options by OptionsMixin (no loader API needed). */
public final class Keys {
    //? if >=1.21.9 {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
        net.minecraft.resources.Identifier.fromNamespaceAndPath("travelers_lantern", "keys"));
    //?} else {
    /*public static final String CATEGORY = "key.categories.travelers_lantern";
    *///?}
    public static final KeyMapping TOGGLE = new KeyMapping("key.travelers_lantern.toggle", InputConstants.KEY_B, CATEGORY);
    public static final KeyMapping FLAME = new KeyMapping("key.travelers_lantern.flame", InputConstants.UNKNOWN.getValue(), CATEGORY);

    private Keys() {
    }
}
