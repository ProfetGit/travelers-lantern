package io.github.profetgit.travelerslantern;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * A belt slot another mod provides (Curios, on the targets that have it). When an entity has one, its lantern lives there
 * instead of in the mod's own {@link BeltSlot}. The other mod owns that slot: saving, syncing to other players and death
 * drops are its job, so nothing here may copy or drop what's in it.
 */
public interface BeltAccessory {
    /** This entity has at least one belt slot. */
    boolean has(LivingEntity e);

    /** The lantern in a belt slot (not a cosmetic one), or empty. Never change the returned stack. */
    ItemStack worn(LivingEntity e);

    /**
     * The lantern to draw: the cosmetic one if there is one, else the worn one unless its slot is set to hidden (empty:
     * draw nothing). Null when no belt slot holds a lantern at all.
     */
    ItemStack look(LivingEntity e);

    /** Puts this stack in a free belt slot that takes it. */
    boolean insert(LivingEntity e, ItemStack stack);

    /** Takes the worn lantern out of its slot, or empty. */
    ItemStack take(LivingEntity e);

    /** Cuts a stack of lanterns in a belt slot down to one; the rest (or empty) is returned to be given back. */
    ItemStack trim(LivingEntity e);

    /** Test hook: sets every belt slot's "show on the body" toggle on this side. */
    void testHide(LivingEntity e, boolean hidden);

    /** The installed one, or null. */
    static BeltAccessory get() {
        return Holder.current;
    }

    static void set(BeltAccessory accessory) {
        Holder.current = accessory;
    }

    /** The entity wears its lantern in the accessory slot, not in the mod's own. */
    static boolean active(LivingEntity e) {
        BeltAccessory a = get();
        return a != null && a.has(e);
    }

    final class Holder {
        private static volatile BeltAccessory current;

        private Holder() {
        }
    }
}
