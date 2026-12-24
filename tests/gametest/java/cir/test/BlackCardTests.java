package cir.test;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.CardAffixes;
import cir.dailyshop.CardEditing;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.affix.ItemAffixes;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import io.netty.buffer.Unpooled;
import java.util.Map;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("cir_daily_test")
@PrefixGameTestTemplate(false)
public final class BlackCardTests {
    private static void check(boolean ok, String msg) {
        if (!ok) throw new IllegalStateException(msg);
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void cards(GameTestHelper helper) throws Exception {
        ServerLevel level = helper.getLevel();
        CardAffixTests.run(level);
        edits(level);
        CardGemTests.run(level);
        BuriedCardTests.run(level);
        ResetCardTests.run(level);
        System.out.println("[CIR test] Cards passed: stat edits, replay, crafting, treasure, reset");
        helper.succeed();
    }

    @SuppressWarnings("unchecked")
    private static <T> T roundTrip(ServerLevel level, T packet) throws Exception {
        var field = packet.getClass().getDeclaredField("CODEC");
        field.setAccessible(true);
        var codec = (StreamCodec<RegistryFriendlyByteBuf, T>) field.get(null);
        var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), level.registryAccess());
        try {
            codec.encode(buffer, packet);
            var decoded = codec.decode(buffer);
            check(decoded.equals(packet) && !buffer.isReadable(), "Card payload round-trip");
            return decoded;
        } finally {
            buffer.release();
        }
    }

    private static Object pending(ServerPlayer player) throws Exception {
        var field = CardEditing.class.getDeclaredField("PREVIEWS");
        field.setAccessible(true);
        return ((Map<?, ?>) field.get(null)).get(player);
    }

    private static CardEditing.Open open(ServerPlayer player) throws Exception {
        player.getMainHandItem().use(player.serverLevel(), player, InteractionHand.MAIN_HAND);
        var pending = pending(player);
        check(pending != null, "Right click did not open the editor");
        var request = pending.getClass().getDeclaredMethod("request");
        request.setAccessible(true);
        var result = roundTrip(player.serverLevel(), (CardEditing.Open) request.invoke(pending));
        check(result.selected() == player.getInventory().selected, "Preview did not bind the selected hotbar slot");
        return result;
    }

    private static boolean apply(ServerPlayer player, CardEditing.Commit edit) throws Exception {
        var commit = CardEditing.class.getDeclaredMethod("commit", ServerPlayer.class, CardEditing.Commit.class);
        commit.setAccessible(true);
        return (boolean) commit.invoke(null, player, roundTrip(player.serverLevel(), edit));
    }

    private static void reject(ServerPlayer player, CardEditing.Commit edit, String reason) throws Exception {
        var card = player.getMainHandItem().copy();
        var gear = player.getOffhandItem().copy();
        check(!apply(player, edit) && ItemStack.matches(card, player.getMainHandItem())
            && ItemStack.matches(gear, player.getOffhandItem()), reason);
    }

    private static void edits(ServerLevel level) throws Exception {
        var preview = CardEditing.class.getDeclaredMethod("preview", ServerPlayer.class);
        preview.setAccessible(true);
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "card-owner"));
        var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "card-neighbor"));
        var gear = new ItemStack(Items.DIAMOND_SWORD);
        var stat = ResourceLocation.parse("apotheosis:melee/attribute/intricate");
        AffixHelper.setRarity(gear, RarityRegistry.INSTANCE.getValue(ResourceLocation.parse("apotheosis:mythic")));
        AffixHelper.setAffixes(gear, ItemAffixes.EMPTY.toBuilder().put(AffixRegistry.INSTANCE.holder(stat), .34444F).build());
        var cards = new ItemStack(BlackGoldCard.CARD.get(), 3);
        check(cards.hasFoil(), "Black Gold Card should glint");
        var inv = p.getInventory();
        inv.selected = 2;
        inv.setItem(Inventory.SLOT_OFFHAND, gear.copy());
        p.inventoryMenu.setCarried(cards.copy());
        check(preview.invoke(null, p) == null, "Cursor card accepted by server");
        p.inventoryMenu.clicked(45, 1, ClickType.PICKUP, p);
        check(pending(p) == null, "Inventory right click still opened the editor");
        p.inventoryMenu.setCarried(ItemStack.EMPTY);
        inv.setItem(inv.selected, gear);
        inv.setItem(Inventory.SLOT_OFFHAND, cards);
        cards.use(level, p, InteractionHand.OFF_HAND);
        check(pending(p) == null && preview.invoke(null, p) == null, "Reversed hands accepted");

        inv.setItem(inv.selected, cards);
        inv.setItem(Inventory.SLOT_OFFHAND, gear);
        var change = new CardEditing.Commit(open(p).id(), stat, stat, 100);
        reject(other, change, "Another player used the owner's preview");
        gear.setDamageValue(20);
        reject(p, change, "Changed gear accepted");
        var moved = new CardEditing.Commit(open(p).id(), stat, stat, 100);
        inv.setItem(3, cards.copy());
        inv.selected = 3;
        reject(p, moved, "Switching to a matching stack in another slot was allowed");
        inv.selected = 2;
        inv.setItem(3, ItemStack.EMPTY);

        for (int invalid : new int[] {-2, -1, 101}) {
            reject(p, new CardEditing.Commit(open(p).id(), stat, stat, invalid), "Invalid adjustment " + invalid);
        }
        var legal = CardAffixes.choices(gear, stat);
        var first = open(p);
        var offered = first.alternatives(stat);
        check(offered.size() == 2 && !offered.getFirst().target().equals(offered.getLast().target()),
            "Expected two distinct alternatives");
        for (var option : offered) {
            check(!stat.equals(option.target()) && legal.contains(option.target())
                && option.percent() >= 40 && option.percent() <= 100, "Bad preview " + option);
        }
        var missing = legal.stream().filter(id -> !id.equals(stat) && offered.stream().noneMatch(c -> c.target().equals(id)))
            .findFirst().orElseThrow();
        reject(p, new CardEditing.Commit(first.id(), stat, missing, -1), "Unrolled legal target accepted");
        var forged = open(p);
        var picked = forged.alternatives(stat).getFirst();
        reject(p, new CardEditing.Commit(forged.id(), stat, picked.target(), picked.percent() == 100 ? 40 : 100),
            "Replacement allowed the client to override its rolled value");
        check(cards.getCount() == 3, "Invalid edits consumed cards");

        var stale = open(p);
        var newer = open(p);
        reject(p, new CardEditing.Commit(stale.id(), stat, stat, 100), "Superseded preview accepted");
        var adjust = new CardEditing.Commit(newer.id(), stat, stat, 100);
        check(apply(p, adjust) && cards.getCount() == 2 && CardAffixes.percent(p.getOffhandItem(), stat) == 100,
            "Main-hand stat adjustment failed");
        reject(p, adjust, "Repeated adjustment accepted");

        // Exercise both candidate positions. A replacement must use the exact roll sent at opening.
        for (int index = 0; index < 2; index++) {
            inv.setItem(Inventory.SLOT_OFFHAND, gear.copy());
            var hand = open(p);
            var candidate = hand.alternatives(stat).get(index);
            var expected = CardAffixes.apply(p.getOffhandItem(), stat, candidate.target(), candidate.percent());
            var edit = new CardEditing.Commit(hand.id(), stat, candidate.target(), -1);
            check(!expected.isEmpty() && apply(p, edit) && ItemStack.matches(expected, p.getOffhandItem())
                && CardAffixes.percent(p.getOffhandItem(), candidate.target()) == candidate.percent()
                && p.getMainHandItem().getCount() == 1 - index, "Candidate " + index + " or its rolled value changed");
            reject(p, edit, "Repeated replacement accepted");
        }
        check(inv.getItem(inv.selected).isEmpty(), "Last card was not consumed");
        System.out.println("[CIR test] Offhand gear only, two pre-rolled 40-100% choices, mode checks and single-use commits passed");
    }
}
