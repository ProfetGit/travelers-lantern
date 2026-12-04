package io.github.profetgit.travelerslantern.platform.neoforge;

//? neoforge {
/*import io.github.profetgit.travelerslantern.ConfigHook;
import io.github.profetgit.travelerslantern.TravelersLantern;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// The settings button in NeoForge's mod list; a second @Mod class for the client, so a dedicated server never loads it.
@Mod(value = TravelersLantern.MOD_ID, dist = Dist.CLIENT)
public final class NeoForgeClientEntry {
    public NeoForgeClientEntry(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, (mod, parent) -> ConfigHook.create(parent));
        //? if >=1.21 <1.21.2 {
        /^if (net.neoforged.fml.ModList.get().isLoaded("epicfight")) {
            try {
                EpicFightBelt.install();
            } catch (Throwable e) {
                // an Epic Fight build without this API: its default (the lantern on its root joint) stays
                TravelersLantern.LOG.warn("Traveler's Lantern: Epic Fight's layer API not found ({})", e.toString());
            }
        }
        ^///?}
    }
}
*///?}
