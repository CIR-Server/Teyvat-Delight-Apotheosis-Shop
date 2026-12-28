package cir.test;

import cir.dailyshop.DailyShopClock;
import cir.dailyshop.PerfectGemStock;
import cir.dailyshop.ShopLockView;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreRow;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

final class PerfectGemTests {
    private static final String UNTIL = "cir_daily_shop:perfect_until";
    private final ShopDefinitions.Shop shop = ShopDefinitions.get("daily_shop");
    private final ShopDefinitions.Offer gem = shop.offer("cir_apotheosis_gem");
    private final ShopDefinitions.Offer gear = shop.offer("cir_mythic_gear");
    private final ServerLevel world;
    private final FakePlayer buyer;

    private PerfectGemTests(ServerLevel world) {
        this.world = world;
        buyer = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "gem-buyer"));
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static PerfectGemStock clock(ShopBook book) {
        return (PerfectGemStock) (Object) book;
    }

    private CompoundTag stock(CompoundTag ledger) {
        return ledger.getCompound(buyer.getUUID().toString()).getCompound(shop.id());
    }

    private ShopBook load(CompoundTag ledger) {
        var book = new ShopBook(() -> {});
        book.load(ledger, world.registryAccess());
        return book;
    }

    // Move only this player's saved stock behind the current cycle. Never change the world's clocks.
    private ShopBook nextDay(ShopBook book) {
        var ledger = book.save(world.registryAccess());
        stock(ledger).putLong("Cycle", ShopDefinitions.cycle(world.getServer(), shop) - 1);
        return load(ledger);
    }

    private static Purity purity(StoreRow row) {
        check(row.outputs().size() == 1 && row.outputs().getFirst().count() == 1, "Expected one gem");
        var purity = row.outputs().getFirst().icon().get(Apoth.Components.PURITY);
        check(purity == Purity.NORMAL || purity == Purity.FLAWLESS || purity == Purity.PERFECT, "Bad purity " + purity);
        return purity;
    }

    private void buyAll(ShopBook book, Purity quality) {
        var row = book.row(buyer, shop, gem);
        boolean perfect = quality == Purity.PERFECT;
        var currency = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        var stella = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("kubejs:stella_quantum_gem"));
        check(!Boolean.getBoolean("cir.test.stella") || stella.isPresent(), "Stella fixture missing");
        var second = perfect ? stella.orElse(Items.NETHERITE_INGOT)
            : BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora"));
        if (perfect) System.out.println("[CIR test] Perfect gem secondary cost: " + (stella.isPresent() ? "4 Stella Quantum Gems" : "4 Netherite ingots"));
        int price = perfect ? 64 : 32;
        int cost = perfect ? 4 : 10;
        int limit = perfect ? 1 : 2;
        check(purity(row) == quality && row.remaining() == limit && row.prices().size() == 2
                && row.prices().getFirst().icon().is(currency) && row.prices().getFirst().count() == price
                && row.prices().getLast().icon().is(second) && row.prices().getLast().count() == cost,
            "Incorrect preview price or limit for " + quality);
        var inv = buyer.getInventory();
        for (int i = 0; i < 2; i++) {
            inv.clearContent();
            int a = i == 0 ? price - 1 : price;
            int b = i == 1 ? cost - 1 : cost;
            inv.add(new ItemStack(currency, a));
            inv.add(new ItemStack(second, b));
            check(book.buy(buyer, shop, gem).endsWith("missing_payment") && inv.countItem(currency) == a
                    && inv.countItem(second) == b && book.remaining(buyer, shop, gem) == limit,
                "Underpayment charged money or used stock for " + quality);
        }
        for (int left = limit; left > 0; left--) {
            inv.clearContent();
            inv.add(new ItemStack(currency, price));
            inv.add(new ItemStack(second, cost));
            check(book.buy(buyer, shop, gem).isEmpty() && inv.countItem(currency) == 0 && inv.countItem(second) == 0
                    && inv.items.stream().anyMatch(stack -> ItemStack.matches(stack, row.outputs().getFirst().icon()))
                    && book.row(buyer, shop, gem).remaining() == left - 1, "Wrong delivery or cost for " + quality);
        }
        check(book.buy(buyer, shop, gem).endsWith("sold_out"), "Exceeded daily limit for " + quality);
    }

    private void checkPerfect(ShopBook book, ItemStack original, int seconds) {
        var row = book.row(buyer, shop, gem);
        check(row.remaining() == 0 && ItemStack.matches(original, row.outputs().getFirst().icon())
                && clock(book).cir$gemSeconds(buyer) == seconds, "Lost Perfect gem, stock or timer at " + seconds);
    }

    private void checkSlot(ShopBook book, int expected) {
        var other = new SimpleContainerData(2);
        other.set(0, 123);
        var sender = new DailyShopClock.StoreTimer(other, world.getServer(), () -> shop.id(),
            () -> clock(book).cir$gemSeconds(buyer));
        var receiver = new DailyShopClock.StoreTimer(new SimpleContainerData(2), null, () -> "", () -> 0);
        check(sender.getCount() == 3 && receiver.getCount() == 3, "Timer slot count");
        for (int i = 0; i < 3; i++) receiver.set(i, sender.get(i));
        check(receiver.get(0) == 123 && receiver.get(1) == ShopDefinitions.seconds(world.getServer(), shop)
                && receiver.gemSeconds() == expected, "Gem timer displaced quest or daily shop clock");
    }

    private void checkLockExpiry(CompoundTag ledger, ItemStack original) {
        // The remaining ticks deliberately do not make a whole second.
        long remaining = 4_321L;
        stock(ledger).putLong(UNTIL, world.getGameTime() + remaining);
        var book = load(ledger);
        var inventory = buyer.getInventory();
        inventory.clearContent();
        var card = cir.dailyshop.BlackGoldCard.SHOP_LOCK.get();
        inventory.setItem(0, new ItemStack(card));
        var entry = (ShopLockView.Entry) clock(book).cir$dailyEntries(buyer).get(gem.id());
        int index = ShopDefinitions.visibleOffers(buyer, shop).indexOf(gem);
        check(ShopLockView.confirm(buyer, book, index, gem.id(), entry) == ShopLockView.Result.SUCCESS
            && inventory.countItem(card) == 0 && entry.cir$pausedGemTicks() == remaining
            && clock(book).cir$gemSeconds(buyer) == 0, "Paid lock did not pause the exact Perfect timer");
        var saved = book.save(world.registryAccess());
        check(!stock(saved).contains(UNTIL), "Paid reservation left an active Perfect countdown");
        book = load(saved);
        var reloaded = (ShopLockView.Entry) clock(book).cir$dailyEntries(buyer).get(gem.id());
        check(reloaded.cir$isHeld() && reloaded.cir$pausedGemTicks() == remaining
            && reloaded.cir$lockedUntil() == entry.cir$lockedUntil(), "Lost paused Perfect timer on reload");
        reloaded.cir$hold(System.currentTimeMillis() - 1, remaining);
        // The deadline may lapse while offline, before a player's first visit after restart.
        book = load(book.save(world.registryAccess()));
        var resumed = book.row(buyer, shop, gem);
        var active = (ShopLockView.Entry) clock(book).cir$dailyEntries(buyer).get(gem.id());
        check(!active.cir$isHeld() && active.cir$pausedGemTicks() == 0 && resumed.remaining() == 1
            && ItemStack.matches(original, resumed.outputs().getFirst().icon())
            && clock(book).cir$gemSeconds(buyer) == 217
            && stock(book.save(world.registryAccess())).getLong(UNTIL) == world.getGameTime() + remaining,
            "Expired paid lock reset, rounded or discarded the Perfect timer");
    }

    private void exercise() {
        var rolls = new EnumMap<Purity, ShopBook>(Purity.class);
        buyer.getRandom().setSeed(984771L);
        for (int i = 0; i < 1024 && rolls.size() < 3; i++) {
            var book = new ShopBook(() -> {});
            rolls.putIfAbsent(purity(book.row(buyer, shop, gem)), book);
        }
        check(rolls.size() == 3, "Missing natural gem draws: " + rolls.keySet());
        for (var quality : new Purity[]{Purity.NORMAL, Purity.FLAWLESS}) {
            var book = rolls.get(quality);
            buyAll(book, quality);
            clock(book).cir$unlockGem(buyer);
            check(clock(book).cir$gemSeconds(buyer) == 0 && !stock(book.save(world.registryAccess())).contains(UNTIL),
                "Started Perfect timer on " + quality);
            var newDay = nextDay(book);
            var row = newDay.row(buyer, shop, gem);
            check(row.remaining() == (purity(row) == Purity.PERFECT ? 1 : 2), "Ordinary gems did not refresh");
        }

        var book = rolls.get(Purity.PERFECT);
        var original = book.row(buyer, shop, gem).outputs().getFirst().icon().copy();
        checkSlot(book, 601);
        var ledger = book.save(world.registryAccess());
        check(stock(ledger).contains(UNTIL) && stock(ledger).getLong(UNTIL) == -1, "Unsaved Perfect lock");
        checkLockExpiry(ledger.copy(), original);
        var preserved = load(ledger);
        check(clock(preserved).cir$refreshShops(buyer), "Shop Refresh Card failed on an unseen Perfect gem");
        clock(preserved).cir$clearPurchases(buyer);
        preserved.refresh(buyer);
        check(clock(preserved).cir$gemSeconds(buyer) == 601 && ItemStack.matches(original,
            preserved.row(buyer, shop, gem).outputs().getFirst().icon()), "An unseen gem was rerolled by a card");
        clock(preserved).cir$unlockGem(buyer);
        var lockCard = cir.dailyshop.BlackGoldCard.SHOP_LOCK.get();
        buyer.getInventory().setItem(0, new ItemStack(lockCard));
        Object preview = clock(preserved).cir$dailyEntries(buyer).get(gem.id());
        int gemIndex = ShopDefinitions.visibleOffers(buyer, shop).indexOf(gem);
        check(ShopLockView.confirm(buyer, preserved, gemIndex, gem.id(), preview)
            == ShopLockView.Result.SUCCESS, "Failed to lock a timed Perfect gem");
        preserved = nextDay(preserved);
        check(clock(preserved).cir$refreshShops(buyer), "Manual refresh failed with a paid lock");
        clock(preserved).cir$clearPurchases(buyer);
        preserved.refresh(buyer);
        check(clock(preserved).cir$gemSeconds(buyer) == 0 && preserved.remaining(buyer, shop, gem) == 1
            && ItemStack.matches(original, preserved.row(buyer, shop, gem).outputs().getFirst().icon()),
            "Manual lock lost its gem, timer override or single-purchase limit");
        preserved.record(buyer, shop, gem);
        check(preserved.remaining(buyer, shop, gem) == 0 && !ShopLockView.held(
            clock(preserved).cir$dailyEntries(buyer)).contains(gem.id()), "Perfect gem sold twice or stayed locked");
        // Give the other UUID the exact same initial stock. Only this buyer pays and unlocks.
        var other = new FakePlayer(world, new GameProfile(UUID.randomUUID(), "other-buyer"));
        ledger.put(other.getUUID().toString(), ledger.getCompound(buyer.getUUID().toString()).copy());
        book = load(ledger);
        buyAll(book, Purity.PERFECT);
        checkPerfect(book, original, 601);
        book = nextDay(book);
        checkPerfect(book, original, 601);
        clock(book).cir$unlockGem(buyer);
        checkSlot(book, 600);
        long now = world.getGameTime();
        checkPerfect(book, original, 600);
        check(stock(book.save(world.registryAccess())).getLong(UNTIL) == now + 12_000, "Wrong unlock deadline");
        book = nextDay(book);
        checkPerfect(book, original, 600);
        check(book.row(other, shop, gem).remaining() == 1 && clock(book).cir$gemSeconds(other) == 601,
            "Purchase or unlock leaked to another player");

        // Expiry should affect exactly one offer, even in a shop where another item is sold out.
        var gearStack = book.row(buyer, shop, gear).outputs().getFirst().icon().copy();
        book.record(buyer, shop, gear);
        ledger = book.save(world.registryAccess());
        stock(ledger).putLong(UNTIL, now + 1);
        book = load(ledger);
        clock(book).cir$unlockGem(buyer);
        checkPerfect(book, original, 1);
        stock(ledger).putLong(UNTIL, now);
        var seen = EnumSet.noneOf(Purity.class);
        for (int i = 0; i < 1024 && seen.size() < 3; i++) {
            var expired = load(ledger.copy());
            var row = expired.row(buyer, shop, gem);
            var quality = purity(row);
            boolean perfect = quality == Purity.PERFECT;
            check(row.remaining() == (perfect ? 1 : 2) && clock(expired).cir$gemSeconds(buyer) == (perfect ? 601 : 0),
                "Expired gem did not reroll with fresh stock and correct lock");
            if (!seen.add(quality)) continue;
            var reloaded = load(expired.save(world.registryAccess()));
            var saved = reloaded.row(buyer, shop, gem);
            var untouched = reloaded.row(buyer, shop, gear);
            check(saved.remaining() == row.remaining()
                    && ItemStack.matches(saved.outputs().getFirst().icon(), row.outputs().getFirst().icon())
                    && untouched.remaining() == 0 && ItemStack.matches(gearStack, untouched.outputs().getFirst().icon())
                    && clock(reloaded).cir$gemSeconds(other) == 601, "Expiry rerolled other stock or did not persist");
        }
        check(seen.size() == 3, "Expiry failed to draw all gem qualities: " + seen);
        System.out.println("[CIR test] Normal, Flawless, Perfect prices, 2/2/1 limits, UUID, lock, rollover and expiry passed");
    }

    static void run(ServerLevel level) throws Exception {
        new PerfectGemTests(level.getServer().overworld()).exercise();
    }
}
