package cir.test;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.PerfectGemStock;
import cir.dailyshop.ShopDefaults;
import cir.dailyshop.ShopLockView;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreRow;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreView;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

final class ShopLockTests {
    private static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    private static PerfectGemStock stock(ShopBook book) {
        return (PerfectGemStock) (Object) book;
    }

    private static KatheryneSnapshot packet(long revision, boolean full, int index, List<StoreRow> rows) {
        return new KatheryneSnapshot(1, ItemStack.EMPTY, false, 0, false, List.of(), List.of(), List.of(), "", "",
            revision, !full, index < 0 ? 0 : 5, index, new StoreView(List.of(), ShopLockView.DAILY, rows, 300, full));
    }

    private static void checkDialog(StoreRow offer) {
        var initial = packet(1, true, -1, List.of(offer));
        var updated = packet(2, false, -1, List.of()).merge(initial);
        check(ShopLockView.previewRevision(updated, 1, 0, offer) == 2, "Quest update invalidated lock");
        check(ShopLockView.previewRevision(updated, 2, 0, offer) < 0
            && ShopLockView.previewRevision(updated, 1, 1, offer) < 0, "Wrong menu or slot accepted");
        var replacement = new StoreRow(offer.id(), offer.name(), offer.prices(), offer.outputs(), 0);
        var patched = packet(3, false, 0, List.of(replacement)).merge(updated);
        check(ShopLockView.previewRevision(patched, 1, 0, offer) < 0, "Changed stock accepted");
        var renewed = packet(4, true, -1, List.of(replacement)).merge(updated);
        check(ShopLockView.previewRevision(renewed, 1, 0, offer) < 0, "Same-ID reroll accepted");
    }

    private static void checkMenu(ServerLevel world) throws Exception {
        var player = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "lock-menu"));
        var npc = (KatheryneEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("teyvatdelight:katheryne")).create(world);
        npc.setPos(player.position());
        var cards = new ItemStack(BlackGoldCard.SHOP_LOCK.get(), 2);
        player.getInventory().setItem(1, cards);
        var daily = ShopDefinitions.get(ShopLockView.DAILY);
        var id = ShopDefaults.RARITY_OFFER;
        int index = ShopDefinitions.visibleOffers(player, daily).indexOf(daily.offer(id));
        var menu = new KatheryneMenu(1, player.getInventory(), player, npc);
        var frame = KatheryneMenu.class.getDeclaredField("frame");
        frame.setAccessible(true);
        var previous = player.containerMenu;
        player.containerMenu = menu;
        try {
            menu.sendSnapshot();
            menu.handleAction(player, 6, 0, frame.getLong(menu), ShopLockView.DAILY);
            long shown = frame.getLong(menu);
            menu.sendSnapshot();
            menu.handleAction(player, ShopLockView.ACTION, index, shown, id);
            menu.handleAction(player, ShopLockView.ACTION, index, frame.getLong(menu) + 1, id);
            check(cards.getCount() == 2, "Old shop or future revision spent a card");
            long sent = frame.getLong(menu);
            // The parent suppresses identical snapshots. Change an unrelated inventory slot.
            player.getInventory().setItem(2, new ItemStack(Items.COBBLESTONE));
            menu.sendCommissionUpdate();
            check(frame.getLong(menu) > sent, "Inventory sync test did not advance the frame");
            menu.handleAction(player, ShopLockView.ACTION, index, sent, id);
            var entries = stock(KatheryneData.get(player.server).stores).cir$dailyEntries(player);
            check(cards.getCount() == 1 && ShopLockView.held(entries).contains(id), "In-flight inventory sync broke lock");
            menu.handleAction(player, ShopLockView.ACTION, index, sent, id);
            check(cards.getCount() == 1, "Repeated confirmation spent a second card");
        } finally {
            player.containerMenu = previous;
        }
    }

    static void run(ServerLevel level) throws Exception {
        var world = level.getServer().overworld();
        var p = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "lock-owner"));
        var other = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "lock-other"));
        var book = new ShopBook(() -> {});
        var regular = ShopDefinitions.get("shop");
        var card = BlackGoldCard.SHOP_LOCK.get();
        var listing = regular.offer("teyvatshop:shop_lock_card");
        var sale = book.row(p, regular, listing);
        check(sale.remaining() == 1 && sale.outputs().size() == 1 && sale.outputs().getFirst().icon().is(card)
            && sale.outputs().getFirst().count() == 1 && sale.prices().size() == 1 && sale.prices().getFirst().count() == 10
            && listing.goods().cost().getFirst().item().equals("teyvatdelight:mora"), "Lock card price or limit");
        var daily = ShopDefinitions.get("daily_shop");
        var offer = daily.offer(ShopDefaults.RARITY_OFFER);
        var id = offer.id();
        int index = ShopDefinitions.visibleOffers(p, daily).indexOf(offer);
        var before = book.row(p, daily, offer);
        checkDialog(before);
        checkMenu(world);
        Object first = stock(book).cir$dailyEntries(p).get(id);
        check(ShopLockView.confirm(p, book, index, id, first) == ShopLockView.Result.MISSING, "Free lock");
        var cards = new ItemStack(card, 2);
        p.getInventory().setItem(1, cards);
        book.record(p, daily, offer);
        check(ShopLockView.confirm(p, book, index + 1, id, first) == ShopLockView.Result.STALE, "Wrong row");
        check(ShopLockView.confirm(p, book, index, id, first) == ShopLockView.Result.SUCCESS, "Lock failed");
        check(ShopLockView.confirm(p, book, index, id, first) == ShopLockView.Result.STALE && cards.getCount() == 1,
            "Duplicate lock consumed another card");
        book.row(other, daily, offer);
        check(ShopLockView.held(stock(book).cir$dailyEntries(other)).isEmpty(), "Shared lock");
        var nbt = book.save(world.registryAccess());
        nbt.getCompound(p.getUUID().toString()).getCompound(daily.id())
            .putLong("Cycle", ShopDefinitions.cycle(p.server, daily) - 1L);
        book = new ShopBook(() -> {});
        book.load(nbt, world.registryAccess());
        for (int step = 0; step < 3; step++) {
            if (step == 1) check(stock(book).cir$refreshShops(p), "Manual refresh failed");
            if (step == 2) {
                stock(book).cir$clearPurchases(p);
                book.refresh(p, daily);
            }
            var after = book.row(p, daily, offer);
            check(after.remaining() == 1 && ItemStack.matches(before.outputs().getFirst().icon(), after.outputs().getFirst().icon())
                && ShopLockView.held(stock(book).cir$dailyEntries(p)).contains(id), "Lost lock after refresh " + step);
        }
        book.record(p, daily, offer);
        Object sold = stock(book).cir$dailyEntries(p).get(id);
        check(book.remaining(p, daily, offer) == 0 && ShopLockView.held(stock(book).cir$dailyEntries(p)).isEmpty(),
            "Sold out lock still active");
        check(ShopLockView.confirm(p, book, index, id, sold) == ShopLockView.Result.STALE, "Reserved sold-out entry");
        book.refresh(p, daily);
        check(book.remaining(p, daily, offer) == 2
            && ShopLockView.confirm(p, book, index, id, sold) == ShopLockView.Result.STALE && cards.getCount() == 1,
            "Stale lock after refresh or stock failed to return");
    }
}
