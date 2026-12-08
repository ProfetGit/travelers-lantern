package io.github.profetgit.travelerslantern;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/**
 * A put-out belt lantern. The server keeps it as a tag on the player (saved) and shows it to clients as a luck modifier
 * of 0: vanilla sends attribute modifiers to the player and to everyone who sees them, so no packet of our own is needed.
 */
public final class Unlit {
    //? if >=26.3 || <1.21.2 {
    public static final boolean SUPPORTED = true;
    //?} else {
    /*public static final boolean SUPPORTED = false;
    *///?}
    public static final String TAG = "travelers_lantern.unlit";
    //? if >=1.21 {
    private static final net.minecraft.resources.Identifier ID = net.minecraft.resources.Identifier.fromNamespaceAndPath("travelers_lantern", "unlit");
    //?} else {
    /*private static final java.util.UUID ID = java.util.UUID.fromString("5b0f7c2e-9a51-4d7b-8d0a-3f6e1c9a2b44");
    *///?}

    private Unlit() {
    }

    public static boolean marked(LivingEntity e) {
        AttributeInstance a = e.getAttribute(Attributes.LUCK);
        return a != null && a.getModifier(ID) != null;
    }

    public static void mark(LivingEntity e, boolean on) {
        AttributeInstance a = e.getAttribute(Attributes.LUCK);
        if (a == null || on == (a.getModifier(ID) != null)) return;
        if (!on) a.removeModifier(ID);
        //? if >=1.21 {
        else a.addTransientModifier(new AttributeModifier(ID, 0, AttributeModifier.Operation.ADD_VALUE));
        //?} else {
        /*else a.addTransientModifier(new AttributeModifier(ID, "travelers_lantern unlit", 0, AttributeModifier.Operation.ADDITION));
        *///?}
    }
}
