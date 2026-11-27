package dev.automatedchiseling.machine;

import dev.automatedchiseling.registry.ACRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * The machine's menu: the tool row, the input, the two outputs, the player's inventory, and the synced values (energy,
 * redstone mode, status, side config, progress). Buttons arrive as menu button ids (Ground Burst's scheme).
 */
public class ChiselingMachineMenu extends AbstractContainerMenu {
    public static final int BUTTON_REDSTONE = 0, BUTTON_AUTO_EJECT = 1, BUTTON_POWER = 2;
    /** + redstone mode ordinal: that mode. */
    public static final int BUTTON_REDSTONE_SET = 3;
    /** + face ordinal: next item mode, previous item mode, toggle energy. */
    public static final int BUTTON_ITEMS_NEXT = 10, BUTTON_ITEMS_PREV = 20, BUTTON_ENERGY = 30;
    // Slot positions (mirrored in tools/gui.py).
    public static final int TOOLS_X = 7, TOOLS_Y = 113, INPUT_X = 26, INPUT_Y = 18, OUTPUT_X = 72, OUTPUT_Y = 18, INVENTORY_X = 8, INVENTORY_Y = 140;

    private final ChiselingMachineBlockEntity machine;
    private final ContainerData data;

    public ChiselingMachineMenu(int containerId, Inventory playerInventory, ChiselingMachineBlockEntity machine, ContainerData data) {
        super(ACRegistry.MACHINE_MENU.get(), containerId);
        this.machine = machine;
        this.data = data;
        Container c = machine.inventory();
        for (int i = 0; i < ChiselingMachineBlockEntity.TOOL_SLOTS; i++) {
            addSlot(new MachineSlot(c, i, TOOLS_X + 1 + i * 18, TOOLS_Y + 1));
        }
        addSlot(new MachineSlot(c, ChiselingMachineBlockEntity.INPUT, INPUT_X + 1, INPUT_Y + 1));
        addSlot(new MachineSlot(c, ChiselingMachineBlockEntity.OUTPUT_A, OUTPUT_X + 1, OUTPUT_Y + 1));
        addSlot(new MachineSlot(c, ChiselingMachineBlockEntity.OUTPUT_B, OUTPUT_X + 19, OUTPUT_Y + 1));
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                addSlot(new Slot(playerInventory, col + row * 9 + 9, INVENTORY_X + col * 18, INVENTORY_Y + row * 18));
            }
        }
        for (int col = 0; col < 9; col++) {
            addSlot(new Slot(playerInventory, col, INVENTORY_X + col * 18, INVENTORY_Y + 58));
        }
        addDataSlots(data);
    }

    /** The client's menu: the machine found at the position the server sent. */
    public static ChiselingMachineMenu client(int containerId, Inventory playerInventory, FriendlyByteBuf buf) {
        BlockPos pos = buf.readBlockPos();
        if (!(((Object) playerInventory.player.level().getBlockEntity(pos)) instanceof ChiselingMachineBlockEntity machine)) {
            throw new IllegalStateException("No Chiseling Machine at " + pos);
        }
        return new ChiselingMachineMenu(containerId, playerInventory, machine, new SimpleContainerData(ChiselingMachineBlockEntity.DATA_COUNT));
    }

    public ChiselingMachineBlockEntity machine() {
        return this.machine;
    }

    public int energy() {
        return (this.data.get(ChiselingMachineBlockEntity.DATA_ENERGY_LO) & 0xFFFF) | (this.data.get(ChiselingMachineBlockEntity.DATA_ENERGY_HI) << 16);
    }

    public int capacity() {
        return (this.data.get(ChiselingMachineBlockEntity.DATA_CAPACITY_LO) & 0xFFFF) | (this.data.get(ChiselingMachineBlockEntity.DATA_CAPACITY_HI) << 16);
    }

    public RedstoneMode redstoneMode() {
        return RedstoneMode.byId(this.data.get(ChiselingMachineBlockEntity.DATA_REDSTONE));
    }

    public MachineStatus status() {
        return MachineStatus.byId(this.data.get(ChiselingMachineBlockEntity.DATA_STATUS));
    }

    public boolean enabled() {
        return this.data.get(ChiselingMachineBlockEntity.DATA_ENABLED) != 0;
    }

    /** Ticks an operation takes (the server's config, synced). */
    public int maxProgress() {
        return Math.max(1, this.data.get(ChiselingMachineBlockEntity.DATA_MAX_PROGRESS));
    }

    public int progress() {
        return this.data.get(ChiselingMachineBlockEntity.DATA_PROGRESS);
    }

    public SideConfig sides() {
        SideConfig config = new SideConfig();
        config.unpack(this.data.get(ChiselingMachineBlockEntity.DATA_SIDE_ITEMS), this.data.get(ChiselingMachineBlockEntity.DATA_SIDE_FLAGS));
        return config;
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (id == BUTTON_REDSTONE) {
            this.machine.cycleRedstoneMode();
            return true;
        }
        if (id == BUTTON_POWER) {
            this.machine.setEnabled(!this.machine.enabled());
            return true;
        }
        if (id >= BUTTON_REDSTONE_SET && id < BUTTON_REDSTONE_SET + RedstoneMode.values().length) {
            this.machine.setRedstoneMode(RedstoneMode.values()[id - BUTTON_REDSTONE_SET]);
            return true;
        }
        if (id == BUTTON_AUTO_EJECT) {
            this.machine.changeSides(SideConfig::toggleAutoEject);
            return true;
        }
        int faces = SideConfig.Face.values().length;
        for (int base : new int[] {BUTTON_ITEMS_NEXT, BUTTON_ITEMS_PREV, BUTTON_ENERGY}) {
            if (id >= base && id < base + faces) {
                SideConfig.Face face = SideConfig.Face.values()[id - base];
                this.machine.changeSides(c -> {
                    if (base == BUTTON_ENERGY) {
                        c.toggleEnergy(face);
                    } else {
                        c.cycleItems(face, base == BUTTON_ITEMS_NEXT, this.machine.allowedItemModes());
                    }
                });
                return true;
            }
        }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        Slot slot = this.slots.get(index);
        if (!slot.hasItem()) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = slot.getItem();
        ItemStack original = stack.copy();
        int machineSlots = ChiselingMachineBlockEntity.SLOTS;
        if (index < machineSlots) {
            if (!moveItemStackTo(stack, machineSlots, machineSlots + 36, true)) {
                return ItemStack.EMPTY;
            }
        } else if (this.machine.inventory().canPlaceItem(0, stack)) {
            // A tool goes to the first free tool slot (one each).
            if (!moveItemStackTo(stack, 0, ChiselingMachineBlockEntity.TOOL_SLOTS, false)) {
                return ItemStack.EMPTY;
            }
        } else if (!moveItemStackTo(stack, ChiselingMachineBlockEntity.INPUT, ChiselingMachineBlockEntity.INPUT + 1, false)) {
            return ItemStack.EMPTY;
        }
        if (stack.isEmpty()) {
            slot.setByPlayer(ItemStack.EMPTY);
        } else {
            slot.setChanged();
        }
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return Container.stillValidBlockEntity(this.machine, player);
    }

    /** A slot that keeps the machine's rules (tools only in the tool row, one each; nothing into the outputs). */
    private static class MachineSlot extends Slot {
        MachineSlot(Container container, int index, int x, int y) {
            super(container, index, x, y);
        }

        @Override
        public boolean mayPlace(ItemStack stack) {
            return this.container.canPlaceItem(getContainerSlot(), stack);
        }

        @Override
        public int getMaxStackSize() {
            return ((Object) this.container) instanceof MachineInventory inv ? Math.min(super.getMaxStackSize(), inv.slotLimit(getContainerSlot()))
                    : super.getMaxStackSize();
        }
    }
}
