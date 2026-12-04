package io.github.profetgit.travelerslantern.platform.forge;

import io.github.profetgit.travelerslantern.platform.Platform;
import java.nio.file.Path;
import java.util.List;
import net.minecraftforge.api.distmarker.Dist;
import io.github.profetgit.travelerslantern.ConfigHook;
import net.minecraftforge.client.ConfigScreenHandler;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod("travelers_lantern")
public final class ForgeEntry implements Platform {
    public ForgeEntry() {
        Platform.set(this);
        if (FMLEnvironment.dist == Dist.CLIENT) registerScreen();
        if (FMLEnvironment.dist == Dist.CLIENT && ModList.get().isLoaded("epicfight")) {
            try {
                EpicFightBelt.install(FMLJavaModLoadingContext.get().getModEventBus());
            } catch (Throwable e) {
                // an Epic Fight build without this API: its default (the lantern on its root joint) stays
                io.github.profetgit.travelerslantern.TravelersLantern.LOG.warn("Traveler's Lantern: Epic Fight's layer API not found ({})", e.toString());
            }
        }
        FMLJavaModLoadingContext.get().getModEventBus().addListener((FMLCommonSetupEvent event) -> {
            if (ModList.get().isLoaded("curios")) event.enqueueWork(CuriosBelt::install);
        });
    }

    private static void registerScreen() {
        ModLoadingContext.get().registerExtensionPoint(ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new ConfigScreenHandler.ConfigScreenFactory((mc, parent) -> ConfigHook.create(parent)));
    }

    @Override
    public String loader() {
        return "forge";
    }

    @Override
    public Path configDir() {
        return FMLPaths.CONFIGDIR.get();
    }

    @Override
    public Path gameDir() {
        return FMLPaths.GAMEDIR.get();
    }

    @Override
    public boolean isModLoaded(String modId) {
        return ModList.get().isLoaded(modId);
    }

    @Override
    public List<ModInfo> mods() {
        return ModList.get().getMods().stream().map(m -> new ModInfo(m.getModId(), m.getDisplayName())).toList();
    }

    @Override
    public boolean isClient() {
        return FMLEnvironment.dist == Dist.CLIENT;
    }
}
