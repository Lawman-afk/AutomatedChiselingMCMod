package dev.automatedchiseling.client;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.registry.ACRegistry;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import dev.automatedchiseling.legacy.client.RegisterMenuScreensEvent;

/** The client's side of the mod: the machine's screen. */
public class AutomatedChiselingClient {
    public AutomatedChiselingClient(IEventBus modBus) {
        DevRuns.register();                                     // the dev test runs leave the user's mouse and windows alone
        modBus.addListener((RegisterMenuScreensEvent event) -> event.register(ACRegistry.MACHINE_MENU.get(), ChiselingMachineScreen::new));
    }
}
