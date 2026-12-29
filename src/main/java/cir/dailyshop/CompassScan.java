package cir.dailyshop;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** One server-thread queue. Jobs hold no player, world, chunk or entity references. */
@EventBusSubscriber(modid = "teyvat_shop")
public final class CompassScan {
    private static final ResourceLocation TARGETS = ResourceLocation.parse("teyvatshop:compass_targets");
    public static final TagKey<Block> BLOCKS = TagKey.create(Registries.BLOCK, TARGETS);
    public static final TagKey<EntityType<?>> CREATURES = TagKey.create(Registries.ENTITY_TYPE, TARGETS);
    private static final LinkedHashMap<UUID, CompassScan> QUEUE = new LinkedHashMap<>();
    private static final CompassHistory HISTORY = new CompassHistory();
    private static final String MESSAGE = "item.teyvatshop.treasure_compass.";
    private static final long[] EMPTY = new long[0];

    public enum Stage { BEGIN, SECTION, CREATURE, FINISH, CANCEL }

    // One bit per block, bounded to 512 bytes per occupied section, even on a dense farm.
    // CREATURE carries the entity ID and a fallback location outside entity tracking range.
    public record Result(ResourceLocation dimension, Stage stage, long key, long[] data) implements CustomPacketPayload {
        static final Type<Result> TYPE = new Type<>(ResourceLocation.parse("teyvatshop:compass_result"));
        static final StreamCodec<RegistryFriendlyByteBuf, Result> CODEC = StreamCodec.ofMember(Result::write, Result::new);

        private Result(RegistryFriendlyByteBuf buf) {
            this(buf.readResourceLocation(), buf.readEnum(Stage.class), buf.readLong(), buf.readLongArray(null, 64));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeResourceLocation(dimension);
            buf.writeEnum(stage);
            buf.writeLong(key);
            buf.writeLongArray(data);
        }

        @Override public Type<Result> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("3").playToClient(Result.TYPE, Result.CODEC,
            (result, ctx) -> cir.dailyshop.client.CompassHighlights.receive(result));
    }

    private final long number;
    private final ResourceLocation dimension;
    private final CompassHistory.Coverage visited = new CompassHistory.Coverage();
    private final LongArrayList chunks = new LongArrayList();
    private final IntOpenHashSet creatures = new IntOpenHashSet();
    private int scanned;
    private int found;

    private CompassScan(ServerPlayer player, long number) {
        this.number = number;
        dimension = player.level().dimension().location();
        var previous = HISTORY.surveyed(number, dimension);
        player.getChunkTrackingView().forEach(pos -> {
            if ((previous == null || !previous.contains(pos.x, pos.z))
                    && !player.connection.chunkSender.isPending(pos.toLong())) chunks.add(pos.toLong());
        });
    }

    static void start(ServerPlayer player, long number) {
        CompassScan current = QUEUE.get(player.getUUID());
        if (current != null) {
            current.progress(player);
            return;
        }
        // A transfer during a scan must not allow a second survey with the same instrument.
        for (var job : QUEUE.values()) {
            if (job.number == number) {
                player.displayClientMessage(Component.translatable(MESSAGE + "busy", number), true);
                return;
            }
        }
        long ticks = HISTORY.remaining(number, player.server.overworld().getGameTime());
        if (ticks > 0) {
            long seconds = (ticks + 19) / 20;
            player.displayClientMessage(Component.translatable(MESSAGE + "cooldown", number, seconds / 60, seconds % 60), true);
            return;
        }
        if (HISTORY.blocked(number, player.level().dimension().location(), player.chunkPosition())) {
            player.displayClientMessage(Component.translatable(MESSAGE + "surveyed", number), true);
            return;
        }
        CompassScan scan = new CompassScan(player, number);
        if (scan.chunks.isEmpty()) {
            player.displayClientMessage(Component.translatable(MESSAGE + "unavailable"), true);
            return;
        }
        QUEUE.put(player.getUUID(), scan);
        scan.send(player, Stage.BEGIN, 0, EMPTY);
        scan.progress(player);
    }

    public static int budget(float mspt) {
        return mspt >= 40F ? 1 : 2;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (QUEUE.isEmpty()) return;
        var server = event.getServer();
        int budget = budget(server.getCurrentSmoothedTickTime());
        for (int i = 0; i < budget && !QUEUE.isEmpty(); i++) {
            var next = QUEUE.pollFirstEntry();
            var player = server.getPlayerList().getPlayer(next.getKey());
            var scan = next.getValue();
            if (player == null || !player.isAlive() || player.isSpectator()
                    || !scan.dimension.equals(player.level().dimension().location())) continue;
            scan.visit(player, new ChunkPos(scan.chunks.getLong(scan.scanned++)));
            if (scan.scanned == scan.chunks.size()) {
                if (scan.visited.isEmpty()) {
                    scan.send(player, Stage.CANCEL, 0, EMPTY);
                    player.displayClientMessage(Component.translatable(MESSAGE + "unavailable"), true);
                    continue;
                }
                HISTORY.complete(scan.number, scan.dimension, scan.visited, server.overworld().getGameTime());
                scan.send(player, Stage.FINISH, scan.found, EMPTY);
                player.displayClientMessage(scan.found == 0 ? Component.translatable(MESSAGE + "empty")
                    : Component.translatable(MESSAGE + "found", scan.found), true);
            } else {
                if (scan.scanned % 10 == 0) scan.progress(player);
                QUEUE.putLast(next.getKey(), scan);
            }
        }
    }

    private void visit(ServerPlayer player, ChunkPos pos) {
        // Movement, pending sends and unloads may have changed the original view.
        if (!player.getChunkTrackingView().contains(pos) || player.connection.chunkSender.isPending(pos.toLong())) return;
        var level = player.serverLevel();
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) return;
        visited.add(pos.x, pos.z);

        var sections = new Long2ObjectOpenHashMap<BitSet>();
        // findBlocks rejects sections by palette before walking individual blocks.
        chunk.findBlocks(state -> state.is(BLOCKS), (block, state) -> {
            long section = SectionPos.asLong(block);
            BitSet bits = sections.get(section);
            if (bits == null) {
                bits = new BitSet();
                sections.put(section, bits);
            }
            bits.set(SectionPos.sectionRelativePos(block));
        });
        for (var entry : sections.long2ObjectEntrySet()) {
            found += entry.getValue().cardinality();
            send(player, Stage.SECTION, entry.getLongKey(), entry.getValue().toLongArray());
        }

        int x = pos.getMinBlockX(), z = pos.getMinBlockZ();
        AABB bounds = new AABB(x, level.getMinBuildHeight(), z, x + 16, level.getMaxBuildHeight(), z + 16);
        for (var entity : level.getEntities((Entity) null, bounds,
                e -> e.getType().is(CREATURES) && e.isAlive() && e.chunkPosition().equals(pos))) {
            // A flying moth can enter a second chunk before this pass reaches it.
            if (!creatures.add(entity.getId())) continue;
            found++;
            send(player, Stage.CREATURE, entity.getId(), new long[] { entity.blockPosition().asLong() });
        }
    }

    private void send(ServerPlayer player, Stage stage, long key, long[] data) {
        PacketDistributor.sendToPlayer(player, new Result(dimension, stage, key, data));
    }

    private void progress(ServerPlayer player) {
        player.displayClientMessage(Component.translatable(MESSAGE + "progress", scanned, chunks.size(),
            scanned * 100 / chunks.size()), true);
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        QUEUE.remove(event.getEntity().getUUID());
    }
    @SubscribeEvent public static void changeWorld(PlayerEvent.PlayerChangedDimensionEvent event) {
        QUEUE.remove(event.getEntity().getUUID());
    }
    @SubscribeEvent public static void stopped(ServerStoppedEvent event) {
        QUEUE.clear();
        HISTORY.clear();
    }
}
