package io.github.profetgit.travelerslantern.platform.neoforge;

//? neoforge {
/*import io.github.profetgit.travelerslantern.TravelersLantern;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

@Mod(TravelersLantern.MOD_ID)
public final class NeoForgeEntry {
    public NeoForgeEntry(IEventBus bus) {
        TravelersLantern.init("neoforge");
        bus.addListener((FMLCommonSetupEvent event) -> {
            if (ModList.get().isLoaded("curios")) event.enqueueWork(CuriosBelt::install);
        });
    }
}
*///?}
