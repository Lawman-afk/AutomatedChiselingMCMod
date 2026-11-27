package dev.automatedchiseling.machine;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.jspecify.annotations.Nullable;

import dev.automatedchiseling.ACConfig;
import dev.automatedchiseling.registry.ACRegistry;
import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.VariantSource;
import dev.automatedchiseling.variant.Variants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import dev.automatedchiseling.port.ValueInput;
import dev.automatedchiseling.port.ValueOutput;
import dev.automatedchiseling.port.transfer.Capabilities;
import dev.automatedchiseling.port.transfer.ResourceHandler;
import dev.automatedchiseling.port.transfer.ResourceHandlerUtil;
import dev.automatedchiseling.port.transfer.energy.EnergyHandler;
import dev.automatedchiseling.port.transfer.item.ItemResource;

/**
 * The Chiseling Machine (DESIGN.md §3 to §7): a row of tool slots, one input, two outputs, an FE buffer. Every
 * {@link #TICKS} ticks it turns the whole input stack (as much as the outputs have room for) into the variant chosen
 * for the input's group. It keeps one choice per group, so one machine handles any mix of blocks. A job handed over by
 * a pattern provider ({@link #offerJob}) is done apart from all that and its result sent back.
 */
public class ChiselingMachineBlockEntity extends BlockEntity implements MenuProvider, Clearable {
    public static final int TOOL_SLOTS = 9, INPUT = 9, OUTPUT_A = 10, OUTPUT_B = 11, SLOTS = 12;
    private static final int[] INPUTS = {INPUT}, OUTPUTS = {OUTPUT_A, OUTPUT_B};
    /** DESIGN.md §7: the server config's defaults (ACConfig holds the values in use). */
    public static final int ENERGY_CAPACITY = 20_000, ENERGY_INPUT = 1_000, ENERGY_PER_ITEM = 10, TICKS = 10;
    private static final int EJECT_INTERVAL = 8, EJECT_BATCH = 64;
    /** Ticks it stays shown as working after it stops: no block-state churn when work stutters. */
    private static final int ACTIVE_LINGER = 10;

    // Menu data slots (shorts on the wire: 32-bit values take two).
    public static final int DATA_ENERGY_LO = 0, DATA_ENERGY_HI = 1, DATA_CAPACITY_LO = 2, DATA_CAPACITY_HI = 3, DATA_REDSTONE = 4,
            DATA_STATUS = 5, DATA_SIDE_ITEMS = 6, DATA_SIDE_FLAGS = 7, DATA_PROGRESS = 8, DATA_ENABLED = 9, DATA_MAX_PROGRESS = 10, DATA_COUNT = 11;

    private final MachineEnergy energy = new MachineEnergy(capacity(), ACConfig.get(ACConfig.ENERGY_INPUT, ENERGY_INPUT), 0, this::setChanged);
    private final MachineInventory inventory = new MachineInventory(SLOTS, this::isItemValid, slot -> setChanged(), this::slotLimit);
    private final SideConfig sides = new SideConfig();
    /** What pipes see through a face, by item mode (NONE: nothing). */
    private final AutomationView[] automation = new AutomationView[SideConfig.ItemMode.values().length];
    private RedstoneMode redstoneMode = RedstoneMode.IGNORE;
    /** The screen's on/off switch: off, it does nothing (to change a choice before more comes in). */
    private boolean enabled = true;
    private MachineStatus status = MachineStatus.IDLE;
    private int progress;
    private int idleTicks = ACTIVE_LINGER;
    /** The chosen variant of each group, by group key (DESIGN.md §4). */
    private final Map<String, Item> choices = new LinkedHashMap<>();

    /** A pattern provider's job: what to make, and where to send it (DESIGN.md §6). */
    private @Nullable Job job;
    /** A finished job's result still to be sent back. */
    private ItemStack jobOutput = ItemStack.EMPTY;
    private @Nullable Direction jobReturn;

    public record Job(ItemStack input, Item target, int made) {}

    /** An adapter another mod's support keeps on the machine (AE2's crafting machine), typed Object so this class never names it. */
    private @Nullable Object compatAdapter;

    public @Nullable Object compatAdapter() {
        return this.compatAdapter;
    }

    public void setCompatAdapter(@Nullable Object adapter) {
        this.compatAdapter = adapter;
    }

    private final ContainerData data = new ContainerData() {
        @Override
        public int get(int index) {
            return switch (index) {
                case DATA_ENERGY_LO -> energy.stored() & 0xFFFF;
                case DATA_ENERGY_HI -> energy.stored() >>> 16;
                case DATA_CAPACITY_LO -> energy.capacity() & 0xFFFF;
                case DATA_CAPACITY_HI -> energy.capacity() >>> 16;
                case DATA_REDSTONE -> redstoneMode.ordinal();
                case DATA_STATUS -> status.ordinal();
                case DATA_SIDE_ITEMS -> sides.packItems();
                case DATA_SIDE_FLAGS -> sides.packFlags();
                case DATA_PROGRESS -> progress;
                case DATA_ENABLED -> enabled ? 1 : 0;
                case DATA_MAX_PROGRESS -> ticks();
                default -> 0;
            };
        }

        @Override
        public void set(int index, int value) {
            // The server's values are the truth; the client's copy is the menu's own.
        }

        @Override
        public int getCount() {
            return DATA_COUNT;
        }
    };

    public ChiselingMachineBlockEntity(BlockPos pos, BlockState state) {
        super(ACRegistry.MACHINE_ENTITY.get(), pos, state);
        for (SideConfig.ItemMode mode : SideConfig.ItemMode.values()) {
            if (mode != SideConfig.ItemMode.NONE) {
                this.automation[mode.ordinal()] = new AutomationView(this.inventory, INPUTS, OUTPUTS, mode.canInsert(), mode.canExtract(),
                        slot -> true, this::automationAdmits);
            }
        }
    }

    // --- slots ------------------------------------------------------------------------------------------------------
    private boolean isItemValid(int slot, ItemStack stack) {
        if (slot < TOOL_SLOTS) {
            return Variants.isTool(stack);
        }
        return slot == INPUT;
    }

    private int slotLimit(int slot) {
        return slot < TOOL_SLOTS ? 1 : 64;
    }

    /** Pipes and hoppers only put in what the machine has a choice for: never anything it would sit on. */
    private boolean automationAdmits(int slot, ItemResource resource) {
        if (slot != INPUT || !dev.automatedchiseling.legacy.component.DataComponentPatch.of(resource).isEmpty()) {
            return false;
        }
        Item item = resource.getItem();
        for (Group g : Variants.server().groupsFor(item, activeSources())) {
            Item target = this.choices.get(g.key());
            if (target != null && g.converts(item, target)) {
                return true;
            }
        }
        return false;
    }

    /** The tools in the row. */
    public List<ItemStack> tools() {
        List<ItemStack> tools = new ArrayList<>(TOOL_SLOTS);
        for (int i = 0; i < TOOL_SLOTS; i++) {
            tools.add(this.inventory.getItem(i));
        }
        return tools;
    }

    /** The sources the tools in the row open. */
    public List<String> activeSources() {
        return Variants.activeSources(tools());
    }

    // --- choices ----------------------------------------------------------------------------------------------------
    /** The chosen variant of each group (live; read only). */
    public Map<String, Item> choices() {
        return Collections.unmodifiableMap(this.choices);
    }

    /** Chooses {@code item} for group {@code key}, or clears the choice ({@code item} null). From the screen's payload. */
    public void choose(String key, @Nullable Item item) {
        if (item == null) {
            this.choices.remove(key);
        } else {
            this.choices.put(key, item);
        }
        this.progress = 0;
        setChanged();
        syncToClients();
    }

    // --- work -------------------------------------------------------------------------------------------------------
    /** What the machine would do with an input now: the group, the target and the amounts, or null and why not. */
    private record Plan(Group group, Item target, VariantSource.Conversion conversion) {}

    private @Nullable Plan plan(ItemStack input) {
        if (!dev.automatedchiseling.legacy.component.DataComponentPatch.of(input).isEmpty()) {
            this.status = MachineStatus.SPECIAL;
            return null;
        }
        Item item = input.getItem();
        List<Group> groups = Variants.server().groupsFor(item, activeSources());
        if (groups.isEmpty()) {
            this.status = MachineStatus.NO_TOOL;
            return null;
        }
        for (Group g : groups) {
            Item target = this.choices.get(g.key());
            if (target == null || !g.converts(item, target)) {
                continue;
            }
            VariantSource source = Variants.source(g.source());
            if (source == null) {
                continue;
            }
            VariantSource.Conversion c = fit(source, g, item, target, input.getCount());
            if (c.made() <= 0) {
                this.status = MachineStatus.OUTPUT_FULL;
                return null;
            }
            return new Plan(g, target, c);
        }
        this.status = MachineStatus.NO_CHOICE;
        return null;
    }

    /** The conversion of as much of {@code count} as the outputs have room for. */
    private VariantSource.Conversion fit(VariantSource source, Group g, Item from, Item to, int count) {
        int room = roomFor(to);
        VariantSource.Conversion c = source.convert(g, from, to, count);
        if (c.made() <= room) {
            return c;
        }
        // Fewer in: start from the share that fits and step down until it does (a few steps at most).
        int n = (int) Math.min(count, (long) c.used() * room / Math.max(1, c.made()));
        for (; n > 0; n--) {
            VariantSource.Conversion less = source.convert(g, from, to, n);
            if (less.made() <= room && less.used() > 0) {
                return less;
            }
        }
        return VariantSource.Conversion.NONE;
    }

    /** How many of {@code item} the two outputs can still take. */
    private int roomFor(Item item) {
        ItemStack probe = new ItemStack(item);
        int room = 0;
        for (int slot : OUTPUTS) {
            ItemStack in = this.inventory.getItem(slot);
            if (in.isEmpty()) {
                room += probe.getMaxStackSize();
            } else if (ItemStack.isSameItemSameTags(in, probe)) {
                room += Math.max(0, in.getMaxStackSize() - in.getCount());
            }
        }
        return room;
    }

    private void addToOutputs(Item item, int count) {
        ItemStack rest = new ItemStack(item, count);
        for (int slot : OUTPUTS) {
            rest = this.inventory.insertDirect(slot, rest, false);
            if (rest.isEmpty()) {
                return;
            }
        }
    }

    // --- the server config's numbers (ACConfig) ------------------------------------------------------------------------
    private static int capacity() {
        return ACConfig.get(ACConfig.ENERGY_CAPACITY, ENERGY_CAPACITY);
    }

    private static int perItem() {
        return ACConfig.get(ACConfig.ENERGY_PER_ITEM, ENERGY_PER_ITEM);
    }

    /** Ticks an operation takes, as the config sets it. */
    public static int ticks() {
        return Math.max(1, ACConfig.get(ACConfig.TICKS_PER_OPERATION, TICKS));
    }

    public void serverTick(ServerLevel level) {
        if (this.energy.capacity() != capacity()) {
            this.energy.setCapacity(capacity());          // (the config changed: the buffer follows)
        }
        boolean active;
        if (!this.enabled) {
            this.status = MachineStatus.OFF;
            this.progress = 0;
            active = false;
        } else if (redstoneHalted()) {
            this.status = MachineStatus.REDSTONE;
            active = false;
        } else if (this.job != null || !this.jobOutput.isEmpty()) {
            active = tickJob(level);
        } else {
            active = tickWork();
        }
        if (this.sides.autoEject() && (level.getGameTime() + this.worldPosition.hashCode()) % EJECT_INTERVAL == 0) {
            autoEject(level);
        }
        this.idleTicks = active ? 0 : this.idleTicks + 1;
        boolean shown = active || this.idleTicks < ACTIVE_LINGER;
        BlockState state = getBlockState();
        if (state.hasProperty(ChiselingMachineBlock.ACTIVE) && state.getValue(ChiselingMachineBlock.ACTIVE) != shown) {
            level.setBlock(this.worldPosition, state.setValue(ChiselingMachineBlock.ACTIVE, shown), Block.UPDATE_CLIENTS);
        }
    }

    private boolean tickWork() {
        ItemStack input = this.inventory.getItem(INPUT);
        if (input.isEmpty()) {
            this.status = MachineStatus.IDLE;
            this.progress = 0;
            return false;
        }
        Plan plan = plan(input);
        if (plan == null) {
            this.progress = 0;
            return false;
        }
        int cost = perItem() * plan.conversion().used();
        if (this.energy.stored() < cost) {
            this.status = MachineStatus.NO_POWER;
            return false;
        }
        this.status = MachineStatus.RUNNING;
        if (++this.progress < ticks()) {
            return true;
        }
        this.progress = 0;
        this.energy.consume(cost);
        this.inventory.setItem(INPUT, input.copyWithCount(input.getCount() - plan.conversion().used()));
        addToOutputs(plan.target(), plan.conversion().made());
        return true;
    }

    // --- jobs from a pattern provider (DESIGN.md §6) ---------------------------------------------------------------
    /**
     * A pattern provider offers a job: {@code input} to be made into exactly {@code made} of {@code target}, sent back
     * towards {@code returnTo}. Taken only if the machine is free, has the power, and one of its tools' groups makes
     * exactly that; otherwise false and nothing changes.
     */
    public boolean offerJob(ItemStack input, Item target, int made, Direction returnTo) {
        if (this.job != null || !this.jobOutput.isEmpty() || !this.enabled || redstoneHalted() || input.isEmpty() || !dev.automatedchiseling.legacy.component.DataComponentPatch.of(input).isEmpty()) {
            return false;
        }
        if (!canMakeExactly(input, target, made)) {
            return false;
        }
        if (this.energy.stored() < perItem() * input.getCount()) {
            return false;
        }
        this.job = new Job(input.copy(), target, made);
        this.jobReturn = returnTo;
        setChanged();
        return true;
    }

    /** Whether some group the tools open turns all of {@code input} into exactly {@code made} of {@code target}. */
    public boolean canMakeExactly(ItemStack input, Item target, int made) {
        for (Group g : Variants.server().groupsFor(input.getItem(), activeSources())) {
            VariantSource source = Variants.source(g.source());
            if (source != null && g.converts(input.getItem(), target)) {
                VariantSource.Conversion c = source.convert(g, input.getItem(), target, input.getCount());
                if (c.used() == input.getCount() && c.made() == made) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Works the job at once, then sends its result back, retrying each tick until it all fits. */
    private boolean tickJob(ServerLevel level) {
        this.status = MachineStatus.JOB;
        if (this.job != null) {
            this.energy.consume(Math.min(this.energy.stored(), perItem() * this.job.input().getCount()));
            this.jobOutput = new ItemStack(this.job.target(), this.job.made());
            this.job = null;
            setChanged();
        }
        if (!this.jobOutput.isEmpty() && this.jobReturn != null) {
            ResourceHandler<ItemResource> to = dev.automatedchiseling.legacy.Caps.get(level, Capabilities.Item.BLOCK, this.worldPosition.relative(this.jobReturn),
                    this.jobReturn.getOpposite());
            if (to != null) {
                int moved = ResourceHandlerUtil.insertStacking(to, ItemResource.of(this.jobOutput), this.jobOutput.getCount(), null);
                if (moved > 0) {
                    this.jobOutput = this.jobOutput.copyWithCount(this.jobOutput.getCount() - moved);
                    setChanged();
                }
            }
        }
        return true;
    }

    /** Whether a job is in hand (being worked or its result waiting to go back). */
    public boolean busyWithJob() {
        return this.job != null || !this.jobOutput.isEmpty();
    }

    // --- redstone, sides, capabilities ---------------------------------------------------------------------------------
    private boolean redstoneHalted() {
        return this.level != null && this.redstoneMode != RedstoneMode.IGNORE && !this.redstoneMode.allows(this.level.hasNeighborSignal(this.worldPosition));
    }

    public void cycleRedstoneMode() {
        setRedstoneMode(this.redstoneMode.next());
    }

    public void setRedstoneMode(RedstoneMode mode) {
        this.redstoneMode = mode;
        setChanged();
    }

    public boolean enabled() {
        return this.enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
        setChanged();
    }

    public SideConfig sides() {
        return this.sides;
    }

    public SideConfig.Face face(Direction side) {
        BlockState state = getBlockState();
        Direction facing = state.hasProperty(ChiselingMachineBlock.FACING) ? state.getValue(ChiselingMachineBlock.FACING) : Direction.NORTH;
        return SideConfig.Face.of(side, facing);
    }

    public Set<SideConfig.ItemMode> allowedItemModes() {
        return EnumSet.allOf(SideConfig.ItemMode.class);
    }

    public void changeSides(java.util.function.Consumer<SideConfig> change) {
        change.accept(this.sides);
        setChanged();
        if (this.level != null) {
            dev.automatedchiseling.legacy.Caps.invalidate(this.level, this.worldPosition);
            this.level.updateNeighborsAt(this.worldPosition, getBlockState().getBlock());
        }
    }

    /** What pipes and hoppers reach through a face (null side: everything, for the machine's own use). */
    public @Nullable ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        return side == null ? this.inventory : this.automation[this.sides.items(face(side)).ordinal()];
    }

    public @Nullable EnergyHandler energyFor(@Nullable Direction side) {
        return side == null || this.sides.energy(face(side)) ? this.energy : null;
    }

    private void autoEject(ServerLevel level) {
        Direction facing = getBlockState().hasProperty(ChiselingMachineBlock.FACING) ? getBlockState().getValue(ChiselingMachineBlock.FACING) : Direction.NORTH;
        AutomationView out = new AutomationView(this.inventory, new int[0], OUTPUTS, false, true);
        for (SideConfig.Face face : SideConfig.Face.values()) {
            if (!this.sides.items(face).canExtract()) {
                continue;
            }
            Direction dir = face.toDirection(facing);
            ResourceHandler<ItemResource> handler = dev.automatedchiseling.legacy.Caps.get(level, Capabilities.Item.BLOCK, this.worldPosition.relative(dir), dir.getOpposite());
            if (handler != null) {
                ResourceHandlerUtil.moveStacking(out, handler, r -> true, EJECT_BATCH, null);
            }
        }
    }

    // --- accessors ----------------------------------------------------------------------------------------------------
    public MachineInventory inventory() {
        return this.inventory;
    }

    public MachineEnergy energy() {
        return this.energy;
    }

    public MachineStatus status() {
        return this.status;
    }

    public RedstoneMode redstoneMode() {
        return this.redstoneMode;
    }

    @Override
    public Component getDisplayName() {
        return getBlockState().getBlock().getName();
    }

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory playerInventory, Player player) {
        return new ChiselingMachineMenu(containerId, playerInventory, this, this.data);
    }

    // --- client sync (the choices, for the screen) -----------------------------------------------------------------------
    private void syncToClients() {
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public CompoundTag getUpdateTag() { net.minecraft.core.HolderLookup.Provider registries = dev.automatedchiseling.legacy.Regs.access();
        return saveWithoutMetadata();
    }

    @Override
    public @Nullable Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    // --- saving -------------------------------------------------------------------------------------------------------
    @Override
    protected void saveAdditional(net.minecraft.nbt.CompoundTag tag_) { net.minecraft.core.HolderLookup.Provider registries_ = dev.automatedchiseling.legacy.Regs.access(); ValueOutput output = new ValueOutput(tag_, registries_);
        super.saveAdditional(output.tag());
        this.energy.serialize(output.child("energy"));
        this.inventory.serialize(output.child("items"));
        output.putInt("redstone", this.redstoneMode.ordinal());
        output.putBoolean("enabled", this.enabled);
        this.sides.save(output.child("sides"));
        ValueOutput.ValueOutputList list = output.childrenList("choices");
        for (Map.Entry<String, Item> e : this.choices.entrySet()) {
            ValueOutput c = list.addChild();
            c.putString("group", e.getKey());
            c.putString("item", BuiltInRegistries.ITEM.getKey(e.getValue()).toString());
        }
        if (this.job != null) {
            ValueOutput j = output.child("job");
            j.store("input", ItemStack.CODEC, this.job.input());
            j.putString("target", BuiltInRegistries.ITEM.getKey(this.job.target()).toString());
            j.putInt("made", this.job.made());
        }
        if (!this.jobOutput.isEmpty()) {
            output.store("job_output", ItemStack.CODEC, this.jobOutput);
        }
        if (this.jobReturn != null) {
            output.putInt("job_return", this.jobReturn.get3DDataValue());
        }
    }

    @Override
    public void load(net.minecraft.nbt.CompoundTag tag_) { net.minecraft.core.HolderLookup.Provider registries_ = dev.automatedchiseling.legacy.Regs.access(); ValueInput input = new ValueInput(tag_, registries_);
        super.load(input.tag());
        this.energy.deserialize(input.childOrEmpty("energy"));
        this.inventory.deserialize(input.childOrEmpty("items"));
        this.redstoneMode = RedstoneMode.byId(input.getIntOr("redstone", 0));
        this.enabled = input.getBooleanOr("enabled", true);
        this.sides.load(input.childOrEmpty("sides"));
        this.choices.clear();
        for (ValueInput c : input.childrenListOrEmpty("choices")) {
            String group = c.getStringOr("group", "");
            ResourceLocation id = ResourceLocation.tryParse(c.getStringOr("item", ""));
            if (!group.isEmpty() && id != null) {
                BuiltInRegistries.ITEM.getOptional(id).ifPresent(item -> this.choices.put(group, item));
            }
        }
        this.job = input.child("job").flatMap(j -> {
            ItemStack in = j.read("input", ItemStack.CODEC).orElse(ItemStack.EMPTY);
            ResourceLocation id = ResourceLocation.tryParse(j.getStringOr("target", ""));
            Item target = id == null ? null : BuiltInRegistries.ITEM.getOptional(id).orElse(null);
            return in.isEmpty() || target == null ? java.util.Optional.empty() : java.util.Optional.of(new Job(in, target, j.getIntOr("made", 0)));
        }).orElse(null);
        this.jobOutput = input.read("job_output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        this.jobReturn = input.getInt("job_return").map(Direction::from3DDataValue).orElse(null);
    }

        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (this.level != null) {
            Containers.dropContents(this.level, pos, this.inventory);
            if (this.job != null) {
                Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), this.job.input());
            }
            if (!this.jobOutput.isEmpty()) {
                Containers.dropItemStack(this.level, pos.getX(), pos.getY(), pos.getZ(), this.jobOutput);
            }
        }
    }

    @Override
    public void clearContent() {
        this.inventory.clearContent();
        this.job = null;
        this.jobOutput = ItemStack.EMPTY;
    }

    private boolean unloading_;

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        this.unloading_ = true;
    }

    @Override
    public void setRemoved() {
        if (!this.unloading_ && this.level != null && !this.level.isClientSide()
                && !this.level.getBlockState(this.worldPosition).is(this.getBlockState().getBlock())) {
            preRemoveSideEffects(this.worldPosition, this.getBlockState());
        }
        super.setRemoved();
    }
}
