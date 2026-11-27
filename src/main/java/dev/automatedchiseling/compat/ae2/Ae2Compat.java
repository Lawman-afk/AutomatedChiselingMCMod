package dev.automatedchiseling.compat.ae2;

import java.util.List;

import org.jspecify.annotations.Nullable;

import appeng.api.crafting.IPatternDetails;
import appeng.api.implementations.blockentities.ICraftingMachine;
import appeng.api.implementations.blockentities.PatternContainerGroup;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import dev.automatedchiseling.registry.ACRegistry;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import net.minecraft.core.Direction;
import net.minecraftforge.eventbus.api.IEventBus;
import dev.automatedchiseling.legacy.RegisterCapabilitiesEvent;

/**
 * AE2's pattern providers (DESIGN.md §6, docs/research/ae2_and_autocrafting.md): the machine as a crafting machine, so a
 * provider hands each job over with its pattern and the machine makes that pattern's output, whatever its own choices.
 * Loaded only with AE2 (AutomatedChiseling checks); the block entity never names an AE2 class.
 */
public final class Ae2Compat {
    /** The most one job may be (a pattern asking for more is turned down, and AE2 tries elsewhere). */
    private static final long MOST = 2_000;

    private Ae2Compat() {}

    public static void register(IEventBus modBus) {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addGenericListener(net.minecraft.world.level.block.entity.BlockEntity.class,
                (net.minecraftforge.event.AttachCapabilitiesEvent<net.minecraft.world.level.block.entity.BlockEntity> event) -> {
                    if (event.getObject() instanceof ChiselingMachineBlockEntity be) {
                        event.addCapability(new net.minecraft.resources.ResourceLocation(dev.automatedchiseling.AutomatedChiseling.MODID, "ae2_crafting_machine"),
                                new net.minecraftforge.common.capabilities.ICapabilityProvider() {
                                    @Override
                                    public <T> net.minecraftforge.common.util.LazyOptional<T> getCapability(net.minecraftforge.common.capabilities.Capability<T> cap,
                                            @Nullable Direction side) {
                                        return appeng.capabilities.Capabilities.CRAFTING_MACHINE.orEmpty(cap,
                                                net.minecraftforge.common.util.LazyOptional.of(() -> machine(be)));
                                    }
                                });
                    }
                });
    }

    /** The machine's adapter, made once and kept on it (providers ask for it on every push and terminal refresh). */
    private static ICraftingMachine machine(ChiselingMachineBlockEntity be) {
        if (((Object) be.compatAdapter()) instanceof Machine m) {
            return m;
        }
        Machine m = new Machine(be);
        be.setCompatAdapter(m);
        return m;
    }

    private record Machine(ChiselingMachineBlockEntity be) implements ICraftingMachine {
        @Override
        public PatternContainerGroup getCraftingMachineInfo() {
            // The same for every machine, so the pattern access terminal lists them all under one heading.
            return new PatternContainerGroup(AEItemKey.of(ACRegistry.MACHINE.get()), ACRegistry.MACHINE.get().getName(), List.of());
        }

        /**
         * Always true: were it false, the provider would push the raw blocks in with no pattern, and the machine could not
         * know what to make. A job it cannot do now is turned down by {@link #pushPattern} instead.
         */
        @Override
        public boolean acceptsPlans() {
            return true;
        }

        @Override
        public boolean pushPattern(IPatternDetails pattern, KeyCounter[] inputs, Direction ejectionDirection) {
            List<GenericStack> outputs = java.util.Arrays.asList(pattern.getOutputs());
            if (outputs.size() != 1 || !(((Object) dev.automatedchiseling.legacy.J21.first(outputs).what()) instanceof AEItemKey outKey) || outKey.hasTag()) {
                return false;
            }
            @Nullable AEItemKey inKey = null;
            long inCount = 0;
            for (KeyCounter counter : inputs) {
                for (Object2LongMap.Entry<AEKey> e : counter) {
                    if (!(((Object) e.getKey()) instanceof AEItemKey k) || k.hasTag() || inKey != null && !inKey.equals(k)) {
                        return false;                         // one kind of block in, nothing else
                    }
                    inKey = k;
                    inCount += e.getLongValue();
                }
            }
            long made = dev.automatedchiseling.legacy.J21.first(outputs).amount();
            if (inKey == null || inCount <= 0 || inCount > MOST || made > MOST * 2) {
                return false;
            }
            return this.be.offerJob(inKey.toStack((int) inCount), outKey.getItem(), (int) made, ejectionDirection);
        }
    }
}
