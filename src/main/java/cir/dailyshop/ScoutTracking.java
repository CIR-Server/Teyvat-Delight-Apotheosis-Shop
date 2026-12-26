package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Server-owned scouting sessions. Only the current viewer receives position updates. */
@EventBusSubscriber(modid = "teyvat_shop")
public final class ScoutTracking {
    public static final int COST = 5;
    public static final int LIFETIME = 6000;
    public static final int INTERVAL = 100;

    public interface Menu {
        boolean cir$scouted(ServerPlayer player, UUID id, boolean existingMark);
        boolean cir$payTracking(ServerPlayer player);
    }

    public record Request(UUID id, int action) implements CustomPacketPayload {
        static final Type<Request> TYPE = new Type<>(ResourceLocation.parse("teyvatshop:scout_request"));
        static final StreamCodec<RegistryFriendlyByteBuf, Request> CODEC = StreamCodec.ofMember(Request::write, Request::new);
        private Request(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readByte());
        }
        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeByte(action);
        }
        @Override public Type<Request> type() { return TYPE; }
    }

    public record Update(UUID id, int state, BlockPos pos, ResourceLocation dimension, String notice, int color)
            implements CustomPacketPayload {
        static final Type<Update> TYPE = new Type<>(ResourceLocation.parse("teyvatshop:scout_update"));
        static final StreamCodec<RegistryFriendlyByteBuf, Update> CODEC = StreamCodec.ofMember(Update::write, Update::new);
        public Update(UUID id, int state, BlockPos pos, ResourceLocation dimension, String notice) {
            this(id, state, pos, dimension, notice, 0);
        }
        private Update(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readByte(), buf.readBlockPos(), buf.readResourceLocation(), buf.readUtf(32), buf.readInt());
        }
        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeByte(state);
            buf.writeBlockPos(pos);
            buf.writeResourceLocation(dimension);
            buf.writeUtf(notice, 32);
            buf.writeInt(color);
        }
        @Override public Type<Update> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("3");
        registrar.playToClient(Update.TYPE, Update.CODEC, (msg, ctx) -> cir.dailyshop.client.GuildMarker.receive(msg));
        registrar.playToServer(Request.TYPE, Request.CODEC, (msg, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                PacketDistributor.sendToPlayer(player, request(player, msg, time(player)));
            }
        });
    }

    // Accessed only on the server game thread. Values do not retain entities, menus, levels or servers.
    private static final Map<ServerPlayer, Marker> ACTIVE = new WeakHashMap<>();

    private static final class Marker {
        final UUID id;
        final int entityId, color;
        final ResourceLocation dimension;
        final long end;
        long next;
        boolean paid;
        boolean natural;

        Marker(LivingEntity target, long now) {
            id = target.getUUID();
            entityId = target.getId();
            color = GuildScout.beamColor(target);
            dimension = target.level().dimension().location();
            end = now + LIFETIME;
        }
    }

    private ScoutTracking() {}

    private static long time(ServerPlayer player) {
        return player.server.overworld().getGameTime();
    }

    private static Update reject(ServerPlayer player, Request msg, String reason) {
        return new Update(msg.id(), -1, BlockPos.ZERO, player.level().dimension().location(), reason);
    }

    /** The request carries only the target UUID and action. Time and charge always come from the server. */
    public static Update request(ServerPlayer player, Request msg, long now) {
        Marker current = ACTIVE.get(player);
        if (current != null) {
            var ended = check(player, current, now);
            if (ended != null) return ended;
        }
        boolean same = current != null && current.id.equals(msg.id());
        if (msg.action() == 0 && same) return clear(player, current, "track_cancelled");
        if (!(player.containerMenu instanceof KatheryneMenu menu) || !(menu instanceof Menu access)
                || !access.cir$scouted(player, msg.id(), same) || player.isSpectator() || !player.isAlive()
                || !(player.serverLevel().getEntity(msg.id()) instanceof LivingEntity target)
                || !target.isAlive() || target.isDeadOrDying()) {
            return reject(player, msg, "track_stale");
        }
        if (msg.action() == 1 && !same) {
            Marker marker = new Marker(target, now);
            ACTIVE.put(player, marker);
            return new Update(marker.id, 1, target.blockPosition(), marker.dimension, "track_marked", marker.color);
        }
        if (msg.action() == 2 && same && !current.paid) {
            if (!access.cir$payTracking(player)) return reject(player, msg, "track_funds");
            current.paid = true;
            current.next = now + INTERVAL;
            return new Update(current.id, 2, target.blockPosition(), current.dimension, "track_tracking", current.color);
        }
        return reject(player, msg, "track_stale");
    }

    private static Update clear(ServerPlayer player, Marker marker, String notice) {
        ACTIVE.remove(player);
        return new Update(marker.id, 0, BlockPos.ZERO, marker.dimension, notice);
    }

    /** Called only after the engine has discarded a mob on a natural despawn path. */
    public static void despawned(Mob mob) {
        if (mob.level().isClientSide() || mob.getRemovalReason() != Entity.RemovalReason.DISCARDED
                || mob.isDeadOrDying() || ACTIVE.isEmpty()) return;
        long now = mob.level().getGameTime();
        for (var marker : ACTIVE.values()) {
            if (marker.entityId == mob.getId() && marker.id.equals(mob.getUUID()) && now < marker.end
                    && marker.dimension.equals(mob.level().dimension().location())) marker.natural = true;
        }
    }

    private static Update check(ServerPlayer player, Marker marker, long now) {
        if (!player.isAlive() || !marker.dimension.equals(player.level().dimension().location())) {
            return clear(player, marker, "track_gone");
        }
        if (marker.natural && marker.paid) {
            // Retire first. Replays and additional discard callbacks cannot pay out twice.
            Update refund = clear(player, marker, "track_refund");
            player.getInventory().placeItemBackInInventory(new ItemStack(GuildView.item("mora"), COST));
            return refund;
        }
        if (now >= marker.end) return clear(player, marker, "track_expired");
        // UUID lookup only touches the level's loaded entity index. Do not query blocks or add tickets.
        Entity entity = player.serverLevel().getEntity(marker.id);
        if (!(entity instanceof LivingEntity target) || target.getId() != marker.entityId || target.isRemoved()) {
            return clear(player, marker, "track_gone");
        }
        if (!target.isAlive() || target.isDeadOrDying()) return clear(player, marker, "track_dead");
        return null;
    }

    public static Update poll(ServerPlayer player, long now) {
        Marker marker = ACTIVE.get(player);
        if (marker == null) return null;
        Update ended = check(player, marker, now);
        if (ended != null || !marker.paid || now < marker.next) return ended;
        marker.next = now + INTERVAL;
        return new Update(marker.id, 2, player.serverLevel().getEntity(marker.id).blockPosition(), marker.dimension, "", marker.color);
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || ACTIVE.isEmpty()) return;
        var update = poll(player, time(player));
        if (update != null) PacketDistributor.sendToPlayer(player, update);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ACTIVE.remove(player);
    }

    @SubscribeEvent
    public static void changedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            Marker marker = ACTIVE.get(player);
            if (marker != null) PacketDistributor.sendToPlayer(player, clear(player, marker, "track_gone"));
        }
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        ACTIVE.clear();
    }
}
