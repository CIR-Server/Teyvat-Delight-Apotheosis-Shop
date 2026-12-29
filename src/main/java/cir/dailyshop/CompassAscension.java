package cir.dailyshop;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The server owns the preview. The client can only accept or cancel that particular offer. */
public final class CompassAscension {
    private CompassAscension() {}
    private static final String KEY = "gui.teyvatshop.ascension.";

    public record Open(UUID id, int selected, long number) implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(ResourceLocation.parse("teyvatshop:open_ascension"));
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.ofMember(Open::write, Open::new);
        private Open(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readVarInt(), buf.readVarLong());
        }
        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeVarInt(selected);
            buf.writeVarLong(number);
        }
        @Override public Type<Open> type() { return TYPE; }
    }

    public record Choice(UUID id, boolean confirm) implements CustomPacketPayload {
        static final Type<Choice> TYPE = new Type<>(ResourceLocation.parse("teyvatshop:choose_ascension"));
        static final StreamCodec<RegistryFriendlyByteBuf, Choice> CODEC = StreamCodec.ofMember(Choice::write, Choice::new);
        private Choice(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readBoolean());
        }
        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeBoolean(confirm);
        }
        @Override public Type<Choice> type() { return TYPE; }
    }

    private record Preview(Open request, ItemStack card, ItemStack compass, int tick) {}
    private static final Map<ServerPlayer, Preview> PENDING = new WeakHashMap<>();

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(Open.TYPE, Open.CODEC, (msg, ctx) ->
            cir.dailyshop.client.CompassAscensionScreen.open(msg));
        registrar.playToServer(Choice.TYPE, Choice.CODEC, (msg, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                boolean applied = commit(player, msg);
                if (msg.confirm) player.displayClientMessage(Component.translatable(KEY + (applied ? "success" : "stale")), true);
            }
        });
    }

    private static boolean ready(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.containerMenu == player.inventoryMenu
            && player.inventoryMenu.getCarried().isEmpty()
            && player.getMainHandItem().is(BlackGoldCard.CARD.get())
            && player.getOffhandItem().getItem() instanceof TreasureCompass
            && player.getOffhandItem().getCount() == 1;
    }

    static void open(ServerPlayer player) {
        PENDING.remove(player);
        if (!ready(player)) return;
        var compass = player.getOffhandItem();
        if (!CompassInventory.canUse(player, compass)) return;
        var current = TreasureCompass.synchronize(player.server, compass);
        if (current != compass) {
            player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, current);
            compass = current;
        }
        long id = TreasureCompass.number(compass);
        if (TreasureCompass.rank(compass) != CompassRank.II) {
            player.displayClientMessage(Component.translatable(KEY + "requires_ii"), true);
            return;
        }
        var request = new Open(UUID.randomUUID(), player.getInventory().selected, id);
        PENDING.put(player, new Preview(request, player.getMainHandItem().copy(), compass.copy(), player.server.getTickCount()));
        player.inventoryMenu.broadcastChanges();
        PacketDistributor.sendToPlayer(player, request);
    }

    static boolean commit(ServerPlayer player, Choice choice) {
        var preview = PENDING.get(player);
        if (preview == null || !preview.request.id.equals(choice.id)) return false;
        PENDING.remove(player);
        if (!choice.confirm || !ready(player) || player.server.getTickCount() - preview.tick > 20 * 180
                || player.getInventory().selected != preview.request.selected) return false;
        var card = player.getMainHandItem();
        var compass = player.getOffhandItem();
        if (!ItemStack.matches(preview.card, card) || !ItemStack.matches(preview.compass, compass)
                || TreasureCompass.number(compass) != preview.request.number
                || !CompassInventory.canUse(player, compass)) return false;
        var result = TreasureCompass.ascend(player.server, compass);
        if (result.isEmpty()) return false;
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, result);
        card.shrink(1);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }
}
