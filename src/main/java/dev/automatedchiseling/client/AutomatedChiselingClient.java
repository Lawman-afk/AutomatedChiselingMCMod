package dev.automatedchiseling.client;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.registry.ACRegistry;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

/** The client's side of the mod: the machine's screen. */
@Mod(value = AutomatedChiseling.MODID, dist = Dist.CLIENT)
public class AutomatedChiselingClient {
    public AutomatedChiselingClient(IEventBus modBus) {
        DevRuns.register();                                     // the dev test runs leave the user's mouse and windows alone
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(ACRegistry.MACHINE_MENU.get(), ChiselingMachineScreen::new));
    }
}
