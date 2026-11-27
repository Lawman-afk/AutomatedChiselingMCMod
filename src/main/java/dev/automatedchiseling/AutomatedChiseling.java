package dev.automatedchiseling;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import dev.automatedchiseling.network.ACNetwork;
import dev.automatedchiseling.registry.ACRegistry;
import dev.automatedchiseling.variant.RecipeTypeSource;
import dev.automatedchiseling.variant.Variants;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/**
 * Automated Chiseling: one powered machine that chisels whole stacks for the chisel mods that can't be automated
 * themselves (DESIGN.md).
 */
@Mod(AutomatedChiseling.MODID)
public class AutomatedChiseling {
    public static final String MODID = "automatedchiseling";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AutomatedChiseling(IEventBus modBus, ModContainer container) {
        ACRegistry.register(modBus);
        dev.automatedchiseling.port.transfer.Capabilities.register(modBus);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.SERVER, ACConfig.SPEC);   // (26.x: SYNCED is the per-world server config, sent to clients)
        ACNetwork.register(modBus);
        Variants.register(RecipeTypeSource.stonecutter());
        RecipeTypeSource.woodcutters().forEach(Variants::register);
        dev.automatedchiseling.compat.Compat.register();
        if (net.neoforged.fml.ModList.get().isLoaded("ae2")) {
            dev.automatedchiseling.compat.ae2.Ae2Compat.register(modBus);    // pattern providers (DESIGN.md §6)
        }
        // The groups are built once the server's data is loaded (and again on each reload: ACNetwork).
        NeoForge.EVENT_BUS.addListener((ServerStartedEvent event) -> Variants.rebuild(event.getServer()));
    }
}
