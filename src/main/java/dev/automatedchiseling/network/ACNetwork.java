package dev.automatedchiseling.network;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import dev.automatedchiseling.AutomatedChiseling;
import dev.automatedchiseling.machine.ChiselingMachineBlockEntity;
import dev.automatedchiseling.variant.Group;
import dev.automatedchiseling.variant.Variants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import dev.automatedchiseling.legacy.net.ByteBufCodecs;
import dev.automatedchiseling.legacy.net.StreamCodec;
import dev.automatedchiseling.legacy.net.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.OnDatapackSyncEvent;
import dev.automatedchiseling.legacy.net.PacketDistributor;
import dev.automatedchiseling.legacy.net.RegisterPayloadHandlersEvent;
import dev.automatedchiseling.legacy.net.IPayloadContext;

/**
 * The two packets: the server's groups to each client (on joining and after each reload: the picker draws from them),
 * and a choice from the screen to the server.
 */
public final class ACNetwork {
    private static final String VERSION = "1";
    /** How close a player has to be to a machine to change its choices. */
    private static final double REACH = 8;

    private ACNetwork() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent event) -> {
            var registrar = event.registrar(VERSION);
            registrar.playToClient(Groups.TYPE, Groups.CODEC, Groups::handle);
            registrar.playToServer(Choose.TYPE, Choose.CODEC, Choose::handle);
        });
        MinecraftForge.EVENT_BUS.addListener((OnDatapackSyncEvent event) -> {
            if (event.getPlayer() == null) {
                Variants.rebuild(event.getPlayerList().getServer());           // a reload: the groups may have changed
            }
            Groups packet = Groups.of(Variants.server());
            (event.getPlayer() != null ? java.util.List.of(event.getPlayer()) : event.getPlayerList().getPlayers())
                    .forEach(p -> PacketDistributor.sendToPlayer(p, packet));
        });
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String name) {
        return new CustomPacketPayload.Type<>(new ResourceLocation(AutomatedChiseling.MODID, name));
    }

    /** One group on the wire. */
    public record GroupData(String key, String source, List<Item> members, boolean oneWay) {
        public static final StreamCodec<FriendlyByteBuf, GroupData> CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, GroupData::key, ByteBufCodecs.STRING_UTF8, GroupData::source,
                ByteBufCodecs.registry(Registries.ITEM).apply(ByteBufCodecs.list()), GroupData::members, ByteBufCodecs.BOOL, GroupData::oneWay,
                GroupData::new);
    }

    /** Every group the server has, for the picker. */
    public record Groups(List<GroupData> groups) implements CustomPacketPayload {
        public static final Type<Groups> TYPE = payloadType("groups");
        public static final StreamCodec<FriendlyByteBuf, Groups> CODEC = GroupData.CODEC.apply(ByteBufCodecs.list())
                .map(Groups::new, Groups::groups);

        static Groups of(Variants.Catalog catalog) {
            List<GroupData> list = new ArrayList<>();
            for (Group g : catalog.groups()) {
                list.add(new GroupData(g.key(), g.source(), g.members(), g.oneWay()));
            }
            return new Groups(list);
        }

        @Override
        public Type<Groups> type() {
            return TYPE;
        }

        static void handle(Groups p, IPayloadContext context) {
            List<Group> groups = new ArrayList<>();
            for (GroupData d : p.groups()) {
                groups.add(new Group(d.key(), d.source(), d.members(), d.oneWay()));
            }
            Variants.setClient(new Variants.Catalog(groups));
        }
    }

    /** A choice from the picker: {@code item} for group {@code group} of the machine at {@code pos}, or none to clear it. */
    public record Choose(BlockPos pos, String group, Optional<Item> item) implements CustomPacketPayload {
        public static final Type<Choose> TYPE = payloadType("choose");
        public static final StreamCodec<FriendlyByteBuf, Choose> CODEC = StreamCodec.composite(
                dev.automatedchiseling.legacy.net.Codecs.BLOCK_POS, Choose::pos, ByteBufCodecs.STRING_UTF8, Choose::group,
                ByteBufCodecs.optional(ByteBufCodecs.registry(Registries.ITEM)), Choose::item, Choose::new);

        @Override
        public Type<Choose> type() {
            return TYPE;
        }

        static void handle(Choose p, IPayloadContext context) {
            if (!(((Object) context.player()) instanceof ServerPlayer player) || player.position().distanceToSqr(net.minecraft.world.phys.Vec3.atCenterOf(p.pos())) > REACH * REACH
                    || !(((Object) player.level().getBlockEntity(p.pos())) instanceof ChiselingMachineBlockEntity machine)) {
                return;
            }
            Group group = Variants.server().group(p.group());
            if (group == null || p.item().isPresent() && !group.members().contains(p.item().get())) {
                return;
            }
            machine.choose(p.group(), p.item().orElse(null));
        }
    }
}
