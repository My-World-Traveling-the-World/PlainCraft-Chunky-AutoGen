package local.plaincraftchunkyautogen;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** 仅打开菜单时查询。启动仍走玩家的 Brigadier 命令；取消须与确认时看到的任务一致。 */
final class ChunkyMenuProtocol {
    private ChunkyMenuProtocol() {}

    static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("plaincraft-chunky-autogen", path);
    }

    record Query(int serial, MenuTarget target, boolean inspect, long cancelId) implements CustomPacketPayload {
        static final Type<Query> TYPE = new Type<>(id("menu_query_v2"));
        static final StreamCodec<FriendlyByteBuf, Query> CODEC = CustomPacketPayload.codec(Query::write, Query::new);

        private Query(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readEnum(MenuTarget.class), buf.readBoolean(), buf.readLong());
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(serial);
            buf.writeEnum(target);
            buf.writeBoolean(inspect);
            buf.writeLong(cancelId);
        }

        @Override public Type<Query> type() { return TYPE; }
    }

    record Reply(int serial, boolean permitted, int size, MenuTask task) implements CustomPacketPayload {
        static final Type<Reply> TYPE = new Type<>(id("menu_reply_v2"));
        static final StreamCodec<FriendlyByteBuf, Reply> CODEC = CustomPacketPayload.codec(Reply::write, Reply::new);

        private Reply(FriendlyByteBuf buf) {
            this(buf.readVarInt(), buf.readBoolean(), buf.readVarInt(), readTask(buf));
        }

        private static MenuTask readTask(FriendlyByteBuf buf) {
            long id = buf.readLong();
            String phase = buf.readUtf(64);
            var state = buf.readEnum(MenuTask.State.class);
            return new MenuTask(id, phase, state, buf.readVarLong(), buf.readVarLong(),
                    state.timed() ? buf.readVarInt() : 0);
        }

        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(serial);
            buf.writeBoolean(permitted);
            buf.writeVarInt(size);
            buf.writeLong(task.id());
            buf.writeUtf(task.phase(), 64);
            buf.writeEnum(task.state());
            buf.writeVarLong(task.done());
            buf.writeVarLong(task.total());
            if (task.state().timed()) buf.writeVarInt(task.elapsedSeconds());
        }

        @Override public Type<Reply> type() { return TYPE; }
    }

    static void register() {
        PayloadTypeRegistry.playC2S().register(Query.TYPE, Query.CODEC);
        PayloadTypeRegistry.playS2C().register(Reply.TYPE, Reply.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(Query.TYPE, (query, context) -> {
            var player = context.player();
            if (!ServerPlayNetworking.canSend(player, Reply.TYPE)) return;
            if (!player.createCommandSourceStack().hasPermission(2)) {
                ServerPlayNetworking.send(player, new Reply(query.serial(), false, -1, MenuTask.IDLE));
                return;
            }
            if (query.cancelId() != 0) ChunkyRoadAwareCoordinator.cancelFromMenu(context.server(), query.cancelId());
            MenuTask task = ChunkyRoadAwareCoordinator.menuTask(context.server());
            int size = !task.active() && query.inspect() ? measure(player, query.target()) : -1;
            ServerPlayNetworking.send(player, new Reply(query.serial(), true, size, task));
        });
    }

    // 群系按当前发布的清单计数，直线返回玩家到目标中心的水平格数。预览不会发起区块加载。
    private static int measure(ServerPlayer player, MenuTarget target) {
        if (target == MenuTarget.NEARBY || player.level().dimension() != Level.OVERWORLD) return -1;
        try {
            if (target == MenuTarget.WALL) {
                if (!FabricLoader.getInstance().isModLoaded("plaincraft_great_wall")) return -1;
                return WallChunkyTask.publishedChunks().length;
            }
            int[] bounds = LandmarkLineCommand.bounds(target.list, player.serverLevel());
            if (bounds == null) return -1;
            var start = player.chunkPosition();
            if (start.x == (bounds[0] >> 4) && start.z == (bounds[1] >> 4)) return 0;
            return Math.max(1, (int) Math.round(Math.hypot(player.getX() - bounds[0], player.getZ() - bounds[1])));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError unavailable) {
            return -1;
        }
    }
}
