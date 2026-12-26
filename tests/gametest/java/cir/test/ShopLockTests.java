package cir.test;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.PerfectGemStock;
import cir.dailyshop.ShopDefaults;
import cir.dailyshop.ShopLockView;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

final class ShopLockTests {
    private static void check(boolean ok, String why) {
        if (!ok) throw new IllegalStateException(why);
    }

    private static PerfectGemStock stock(ShopBook book) {
        return (PerfectGemStock) (Object) book;
    }

    static void run(ServerLevel level) {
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
