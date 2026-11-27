package dev.automatedchiseling;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.automatedchiseling.network.ACNetwork;
import dev.automatedchiseling.registry.ACRegistry;
import dev.automatedchiseling.variant.RecipeTypeSource;
import dev.automatedchiseling.variant.Variants;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.server.ServerStartedEvent;

/**
 * Automated Chiseling: one powered machine that chisels whole stacks for the chisel mods that can't be automated
 * themselves (DESIGN.md).
 */
@Mod(AutomatedChiseling.MODID)
public class AutomatedChiseling {
    public static final String MODID = "automatedchiseling";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AutomatedChiseling() {
        IEventBus modBus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        ModContainer container = net.minecraftforge.fml.ModLoadingContext.get().getActiveContainer();
        dev.automatedchiseling.legacy.Lifecycle.install(modBus, container);
        ACRegistry.register(modBus);
        dev.automatedchiseling.port.transfer.Capabilities.register(modBus);
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.SERVER, ACConfig.SPEC);
        net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT,
                () -> () -> new dev.automatedchiseling.client.AutomatedChiselingClient(modBus));
        ACNetwork.register(modBus);
        Variants.register(RecipeTypeSource.stonecutter());
        RecipeTypeSource.woodcutters().forEach(Variants::register);
        dev.automatedchiseling.compat.Compat.register();
        if (net.minecraftforge.fml.ModList.get().isLoaded("ae2")) {
            dev.automatedchiseling.compat.ae2.Ae2Compat.register(modBus);    // pattern providers (DESIGN.md §6)
        }
        // The groups are built once the server's data is loaded (and again on each reload: ACNetwork).
        MinecraftForge.EVENT_BUS.addListener((ServerStartedEvent event) -> Variants.rebuild(event.getServer()));
    }
}
