package io.github.profetgit.travelerslantern.mixin.client;

import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;

/** Before 1.21.9 a Controls group must be in vanilla's sort order, or opening Controls crashes without a loader API. */
@Mixin(KeyMapping.class)
public interface KeyMappingAccessor {
    //? if <1.21.9 {
    /*@org.spongepowered.asm.mixin.gen.Accessor("CATEGORY_SORT_ORDER")
    static java.util.Map<String, Integer> travelerslantern$categoryOrder() {
        throw new AssertionError();
    }
    *///?}
}
