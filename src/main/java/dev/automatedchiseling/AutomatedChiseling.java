package dev.automatedchiseling;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;

/**
 * Automated Chiseling: one powered machine that chisels whole stacks for the chisel mods that can't be automated
 * themselves (DESIGN.md).
 */
@Mod(AutomatedChiseling.MODID)
public class AutomatedChiseling {
    public static final String MODID = "automatedchiseling";
    public static final Logger LOGGER = LogUtils.getLogger();

    public AutomatedChiseling(IEventBus modBus, ModContainer container) {
    }
}
