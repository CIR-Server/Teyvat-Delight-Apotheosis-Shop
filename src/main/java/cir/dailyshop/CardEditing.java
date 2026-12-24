package cir.dailyshop;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The main-hand card and offhand equipment stay in place until the server accepts a single edit. */
public final class CardEditing {
    private CardEditing() {}

    public record Choice(ResourceLocation target, int percent) {
        public Choice {
            if (percent < 40 || percent > 100) throw new IllegalArgumentException("Invalid card roll");
        }
    }

    public record Roll(ResourceLocation source, List<Choice> alternatives) {
        public Roll {
            alternatives = List.copyOf(alternatives);
            if (alternatives.size() > 2) throw new IllegalArgumentException("Too many card alternatives");
        }
    }

    public record Open(UUID id, int selected, List<Roll> rolls) implements CustomPacketPayload {
        static final Type<Open> TYPE = new Type<>(ResourceLocation.parse("teyvatshop:edit_card"));
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.ofMember(Open::write, Open::new);

        public Open {
            rolls = List.copyOf(rolls);
        }

        private Open(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readVarInt(), buf.readList(b -> new Roll(b.readResourceLocation(),
                b.readList(c -> new Choice(c.readResourceLocation(), c.readUnsignedByte())))));
        }

        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeVarInt(selected);
            buf.writeCollection(rolls, (b, roll) -> {
                b.writeResourceLocation(roll.source());
                b.writeCollection(roll.alternatives(), (c, choice) -> {
                    c.writeResourceLocation(choice.target());
                    c.writeByte(choice.percent());
                });
            });
        }

        public List<Choice> alternatives(ResourceLocation source) {
            for (Roll roll : rolls) if (roll.source().equals(source)) return roll.alternatives();
            return List.of();
        }

        @Override public Type<Open> type() { return TYPE; }
    }

    public record Commit(UUID id, ResourceLocation source, ResourceLocation target, int percent) implements CustomPacketPayload {
        static final Type<Commit> TYPE = new Type<>(ResourceLocation.parse("teyvatshop:apply_card"));
        static final StreamCodec<RegistryFriendlyByteBuf, Commit> CODEC = StreamCodec.ofMember(Commit::write, Commit::new);
        private Commit(RegistryFriendlyByteBuf buf) {
            this(buf.readUUID(), buf.readResourceLocation(), buf.readResourceLocation(), buf.readVarInt());
        }
        private void write(RegistryFriendlyByteBuf buf) {
            buf.writeUUID(id);
            buf.writeResourceLocation(source);
            buf.writeResourceLocation(target);
            buf.writeVarInt(percent);
        }
        @Override public Type<Commit> type() { return TYPE; }
    }

    // NeoForge dispatches both handlers on the game thread. A new open invalidates the previous preview.
    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("2");
        registrar.playToClient(Open.TYPE, Open.CODEC, (msg, ctx) -> cir.dailyshop.client.CardScreen.open(msg));
        registrar.playToServer(Commit.TYPE, Commit.CODEC, (msg, ctx) -> {
            if (ctx.player() instanceof ServerPlayer player) {
                boolean applied = commit(player, msg);
                player.displayClientMessage(Component.translatable("item.teyvatshop.dawei_black_gold_card."
                    + (applied ? "success" : "stale")), true);
            }
        });
    }

    private record Preview(Open request, ItemStack gear, ItemStack card, int tick) {}
    private static final Map<ServerPlayer, Preview> PREVIEWS = new WeakHashMap<>();

    private static boolean ready(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.containerMenu == player.inventoryMenu
            && player.inventoryMenu.getCarried().isEmpty() && player.getMainHandItem().is(BlackGoldCard.CARD.get());
    }

    static void open(ServerPlayer player) {
        var request = preview(player);
        if (request != null) PacketDistributor.sendToPlayer(player, request);
    }

    static Open preview(ServerPlayer player) {
        if (!ready(player)) return null;
        var gear = player.getOffhandItem();
        var random = player.getRandom();
        var rolls = new ArrayList<Roll>();
        // Draw without replacement once per editable source. Changing tabs or cycling cannot reroll these.
        for (var source : CardAffixes.editable(gear)) {
            var pool = new ArrayList<>(CardAffixes.choices(gear, source));
            pool.remove(source);
            var alternatives = new ArrayList<Choice>(2);
            while (!pool.isEmpty() && alternatives.size() < 2) {
                var target = pool.remove(random.nextInt(pool.size()));
                alternatives.add(new Choice(target, 40 + random.nextInt(61)));
            }
            rolls.add(new Roll(source, alternatives));
        }
        if (rolls.isEmpty()) return null;
        var request = new Open(UUID.randomUUID(), player.getInventory().selected, rolls);
        PREVIEWS.put(player, new Preview(request, gear.copy(), player.getMainHandItem().copy(), player.getServer().getTickCount()));
        return request;
    }

    static boolean commit(ServerPlayer player, Commit edit) {
        Preview preview = PREVIEWS.get(player);
        if (preview == null || !preview.request.id.equals(edit.id)) return false;
        PREVIEWS.remove(player);
        if (!ready(player) || player.getServer().getTickCount() - preview.tick > 20 * 180
                || player.getInventory().selected != preview.request.selected) return false;
        var gear = player.getOffhandItem();
        var card = player.getMainHandItem();
        if (!ItemStack.matches(preview.gear, gear) || !ItemStack.matches(preview.card, card)) return false;

        int percent = edit.percent;
        if (edit.source.equals(edit.target)) {
            if (percent < 0 || percent > 100) return false;
        } else {
            // A replacement request only identifies a pre-rolled option, never its value.
            if (percent != -1) return false;
            for (var choice : preview.request.alternatives(edit.source)) {
                if (choice.target.equals(edit.target)) {
                    percent = choice.percent;
                    break;
                }
            }
            if (percent == -1) return false;
        }
        // Recheck actual eligibility, incompatibilities and effective value changes on current server data.
        ItemStack result = CardAffixes.apply(gear, edit.source, edit.target, percent);
        if (result.isEmpty()) return false;
        player.getInventory().setItem(Inventory.SLOT_OFFHAND, result);
        card.shrink(1);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        return true;
    }
}
