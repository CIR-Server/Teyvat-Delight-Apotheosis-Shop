package cir.dailyshop;

import it.unimi.dsi.fastutil.ints.IntOpenHashSet;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.util.BitSet;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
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

    public enum Stage { BEGIN, SECTION, CREATURE, FINISH, CANCEL, CHEST, ORE }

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
        event.registrar("5").playToClient(Result.TYPE, Result.CODEC,
            (result, ctx) -> cir.dailyshop.client.CompassHighlights.receive(result));
    }

    private final long number;
    private final CompassRank rank;
    private final CaveSearch cave;
    private final ResourceLocation dimension;
    private final CompassHistory.Coverage visited = new CompassHistory.Coverage();
    private final LongArrayList chunks = new LongArrayList();
    private final IntOpenHashSet creatures = new IntOpenHashSet();
    private int scanned;
    private int found;

    private CompassScan(ServerPlayer player, long number, boolean underground, CompassRank rank) {
        this.number = number;
        this.rank = rank;
        dimension = player.level().dimension().location();
        cave = underground ? new CaveSearch(player.position(), rank == CompassRank.ASCENDED) : null;
        var previous = HISTORY.surveyed(number, dimension);
        var view = player.getChunkTrackingView();
        Consumer<ChunkPos> enqueue = pos -> {
            if ((previous == null || !previous.contains(pos.x, pos.z))
                    && !player.connection.chunkSender.isPending(pos.toLong())) chunks.add(pos.toLong());
        };
        if (underground) {
            var center = player.chunkPosition();
            for (int dx = -CaveSearch.RADIUS; dx <= CaveSearch.RADIUS; dx++) {
                for (int dz = -CaveSearch.RADIUS; dz <= CaveSearch.RADIUS; dz++) {
                    var pos = new ChunkPos(center.x + dx, center.z + dz);
                    if (view.contains(pos)) enqueue.accept(pos);
                }
            }
        } else {
            view.forEach(enqueue);
        }
    }

    static boolean busy(long number) {
        for (var job : QUEUE.values()) if (job.number == number) return true;
        return false;
    }

    static void start(ServerPlayer player, long number, boolean underground, CompassRank rank, ItemStack stack) {
        CompassScan current = QUEUE.get(player.getUUID());
        if (current != null) {
            current.progress(player);
            return;
        }
        // A transfer during a scan must not allow a second survey with the same instrument.
        if (busy(number)) {
            player.displayClientMessage(Component.translatable(MESSAGE + "busy", number), true);
            return;
        }
        long ticks = HISTORY.remaining(player.getUUID(), number, player.server.overworld().getGameTime());
        if (ticks > 0) {
            long seconds = (ticks + 19) / 20;
            player.displayClientMessage(Component.translatable(MESSAGE + "cooldown", number, seconds / 60, seconds % 60), true);
            return;
        }
        if (HISTORY.blocked(number, player.level().dimension().location(), player.chunkPosition())) {
            player.displayClientMessage(Component.translatable(MESSAGE + "surveyed", number), true);
            return;
        }
        CompassScan scan = new CompassScan(player, number, underground, rank);
        if (scan.chunks.isEmpty()) {
            player.displayClientMessage(Component.translatable(MESSAGE + "unavailable"), true);
            return;
        }
        QUEUE.put(player.getUUID(), scan);
        TreasureCompass.lightning(player, stack);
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
        boolean caveUsed = false;
        for (int i = 0; i < budget && !QUEUE.isEmpty(); i++) {
            // At most one cave chunk globally, including concurrent scans by different players.
            // Leave the next job at the front so it gets the first turn on the next tick.
            if (caveUsed && QUEUE.firstEntry().getValue().cave != null) break;
            var next = QUEUE.pollFirstEntry();
            var player = server.getPlayerList().getPlayer(next.getKey());
            var scan = next.getValue();
            if (player == null || !player.isAlive() || player.isSpectator()
                    || !scan.dimension.equals(player.level().dimension().location())) continue;
            if (scan.cave != null) caveUsed = true;
            scan.visit(player, new ChunkPos(scan.chunks.getLong(scan.scanned++)));
            if (scan.scanned == scan.chunks.size()) {
                if (scan.visited.isEmpty()) {
                    scan.send(player, Stage.CANCEL, 0, EMPTY);
                    player.displayClientMessage(Component.translatable(MESSAGE + "unavailable"), true);
                    continue;
                }
                boolean found = scan.cave == null ? scan.found > 0 : scan.cave.target() != null;
                CompassRank earned = scan.rank == CompassRank.ASCENDED ? scan.rank
                    : TreasureCompass.complete(server, scan.number, found);
                HISTORY.complete(next.getKey(), scan.number, scan.dimension, scan.visited,
                    server.overworld().getGameTime(), earned);
                scan.finish(player, earned);
            } else {
                if (scan.scanned % 10 == 0) scan.progress(player);
                QUEUE.putLast(next.getKey(), scan);
            }
        }
    }

    private void finish(ServerPlayer player, CompassRank earned) {
        MutableComponent message;
        if (cave == null) {
            message = found == 0 ? Component.translatable(MESSAGE + "empty")
                : Component.translatable(MESSAGE + "found", found);
        } else if (cave.target() == null) {
            message = Component.translatable(MESSAGE + "cave_empty");
        } else {
            var sections = new Long2ObjectOpenHashMap<BitSet>();
            cave.forEachTarget(pos -> sections.computeIfAbsent(SectionPos.asLong(pos), key -> new BitSet())
                .set(SectionPos.sectionRelativePos(pos)));
            for (var entry : sections.long2ObjectEntrySet()) {
                found += entry.getValue().cardinality();
                send(player, cave.chest() ? Stage.CHEST : Stage.ORE, entry.getLongKey(), entry.getValue().toLongArray());
            }
            if (rank == CompassRank.ASCENDED) {
                message = Component.translatable(MESSAGE + (cave.chest() ? "chests" : "ores"), found);
            } else message = Component.translatable(MESSAGE + (cave.chest() ? "chest" : "ore"));
        }
        boolean extended = rank == CompassRank.ASCENDED && (cave == null || !cave.chest());
        send(player, Stage.FINISH, found, extended ? new long[] { 2400 } : EMPTY);
        message.withStyle(color());
        if (rank != earned) {
            message.append(Component.translatable(MESSAGE + "upgraded", earned.name()).withStyle(ChatFormatting.GOLD));
        }
        player.displayClientMessage(message, true);
    }

    private void visit(ServerPlayer player, ChunkPos pos) {
        // Movement, pending sends and unloads may have changed the original view.
        if (!player.getChunkTrackingView().contains(pos) || player.connection.chunkSender.isPending(pos.toLong())) return;
        var level = player.serverLevel();
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk == null) return;
        visited.add(pos.x, pos.z);
        if (cave != null) {
            cave.visit(chunk);
            return;
        }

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

    private ChatFormatting color() {
        return cave == null ? ChatFormatting.AQUA : ChatFormatting.GOLD;
    }

    private void progress(ServerPlayer player) {
        player.displayClientMessage(Component.translatable(MESSAGE + (cave == null ? "progress" : "cave_progress"), scanned, chunks.size(),
            scanned * 100 / chunks.size()).withStyle(color()), true);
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
