package io.github.profetgit.travelerslantern.platform.neoforge;

//? neoforge {
/*import io.github.profetgit.travelerslantern.BeltAccessory;
import io.github.profetgit.travelerslantern.Lanterns;
import io.github.profetgit.travelerslantern.TravelersLantern;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.inventory.ICurioStacksHandler;
import top.theillusivec4.curios.api.type.inventory.IDynamicStackHandler;

// The Curios belt slot. Loaded only when Curios is installed (NeoForgeEntry): nothing else may name this class.
// data/travelers_lantern/curios gives players the slot, data/curios/tags lets the vanilla lanterns in, and the validator
// registered here lets every other lantern block in.
final class CuriosBelt implements BeltAccessory {
    private static final String SLOT = "belt";

    static void install() {
        //? if >=1.21.11 {
        top.theillusivec4.curios.api.CuriosSlotTypes.registerPredicate(net.minecraft.resources.Identifier.fromNamespaceAndPath(
            TravelersLantern.MOD_ID, "lantern"), (context, stack) -> Lanterns.is(stack));
        //?} else {
        /^CuriosApi.registerCurioPredicate(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
            TravelersLantern.MOD_ID, "lantern"), result -> Lanterns.is(result.stack()));
        ^///?}
        BeltAccessory.set(new CuriosBelt());
        TravelersLantern.LOG.info("Traveler's Lantern: using the Curios belt slot");
    }

    private static ICurioStacksHandler belt(LivingEntity e) {
        return CuriosApi.getCuriosInventory(e).flatMap(inventory -> inventory.getStacksHandler(SLOT)).orElse(null);
    }

    @Override
    public boolean has(LivingEntity e) {
        ICurioStacksHandler h = belt(e);
        return h != null && h.getStacks().getSlots() > 0;
    }

    @Override
    public ItemStack worn(LivingEntity e) {
        ICurioStacksHandler h = belt(e);
        if (h == null) return ItemStack.EMPTY;
        IDynamicStackHandler stacks = h.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            ItemStack s = stacks.getStackInSlot(i);
            if (Lanterns.is(s)) return s;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public ItemStack look(LivingEntity e) {
        ICurioStacksHandler h = belt(e);
        if (h == null) return null;
        IDynamicStackHandler cosmetic = h.getCosmeticStacks();
        for (int i = 0; i < cosmetic.getSlots(); i++) {
            ItemStack s = cosmetic.getStackInSlot(i);
            if (Lanterns.is(s)) return s;
        }
        IDynamicStackHandler stacks = h.getStacks();
        boolean hidden = false;
        for (int i = 0; i < stacks.getSlots(); i++) {
            ItemStack s = stacks.getStackInSlot(i);
            if (!Lanterns.is(s)) continue;
            if (i >= h.getRenders().size() || h.getRenders().get(i)) return s;
            hidden = true;
        }
        return hidden ? ItemStack.EMPTY : null;
    }

    @Override
    public boolean insert(LivingEntity e, ItemStack stack) {
        ICurioStacksHandler h = belt(e);
        if (h == null) return false;
        IDynamicStackHandler stacks = h.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            //? if >=26.3 {
            boolean takes = stacks.isValid(i, net.neoforged.neoforge.transfer.item.ItemResource.of(stack));
            //?} else {
            /^boolean takes = stacks.isItemValid(i, stack);
            ^///?}
            if (stacks.getStackInSlot(i).isEmpty() && takes) {
                stacks.setStackInSlot(i, stack);
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack take(LivingEntity e) {
        ICurioStacksHandler h = belt(e);
        if (h == null) return ItemStack.EMPTY;
        IDynamicStackHandler stacks = h.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            ItemStack s = stacks.getStackInSlot(i);
            if (!Lanterns.is(s)) continue;
            ItemStack out = s.copy();
            stacks.setStackInSlot(i, ItemStack.EMPTY);
            return out;
        }
        return ItemStack.EMPTY;
    }

    @Override
    public void testHide(LivingEntity e, boolean hidden) {
        ICurioStacksHandler h = belt(e);
        if (h != null) for (int i = 0; i < h.getRenders().size(); i++) h.getRenders().set(i, !hidden);
    }

    @Override
    public ItemStack trim(LivingEntity e) {
        ICurioStacksHandler h = belt(e);
        if (h == null) return ItemStack.EMPTY;
        IDynamicStackHandler stacks = h.getStacks();
        for (int i = 0; i < stacks.getSlots(); i++) {
            ItemStack s = stacks.getStackInSlot(i);
            if (!Lanterns.is(s) || s.getCount() < 2) continue;
            ItemStack rest = s.copy();
            stacks.setStackInSlot(i, rest.split(1));
            return rest;
        }
        return ItemStack.EMPTY;
    }
}
*///?}
