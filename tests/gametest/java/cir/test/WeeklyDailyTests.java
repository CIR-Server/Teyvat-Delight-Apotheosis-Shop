package cir.test;

import cir.dailyshop.CompassScan;
import cir.dailyshop.TreasureCompass;
import cir.dailyshop.WeeklyTasks;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.common.util.FakePlayer;

final class WeeklyDailyTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static void progress(ServerPlayer player, int claims) {
        var view = WeeklyTasks.view(player);
        check(view.bonusClaims() == claims && view.points() == (claims == 5 ? 3 : 0),
            "Wrong weekly milestone progress for " + player.getGameProfile().getName()
                + ": " + view.bonusClaims() + " claims, " + view.points() + " points");
    }

    // Keep the actual assignments, settlement, milestone rewards and player storage. Only simplify the goals.
    private static void settleRound(KatheryneData data, ServerPlayer player, int round) {
        var book = data.commissions;
        var state = data.commissionState(player);
        int pending = state.pending.size();
        int claimed = WeeklyTasks.view(player).bonusClaims();
        if (round > 0) book.refresh(player, state);
        var daily = state.quests.stream().filter(q -> !q.done && !q.important && !q.urgent).toList();
        check(daily.size() == 4 && state.milestoneEvery == 4, "Expected four ordinary commissions");
        String event = "cir_daily_shop:test_weekly_" + round;
        for (var q : daily) {
            q.objectives = List.of(new CommissionBook.Objective("event", event, 1, 0));
            q.rewards = List.of();
            q.completionAdvancements = List.of();
        }
        book.advance(player, "event", event, 1);
        check(daily.stream().allMatch(CommissionBook.Instance::ready), "Daily goals not ready");
        progress(player, claimed);
        for (var q : daily) {
            check(book.claimCommission(player, state, q.id).isEmpty(), "Individual settlement failed");
            progress(player, claimed);
        }
        check(state.pending.size() == pending + 1 && state.remainder == 0, "Wrong milestone queue");
        check(!book.claimCommission(player, state, daily.getFirst().id).isEmpty(), "Duplicate settlement");
    }

    private static void checkShop(KatheryneData data, ServerPlayer first, ServerPlayer second) {
        var stores = data.stores;
        var shop = ShopDefinitions.get("daily_shop");
        check(shop != null, "Daily shop missing");
        var offer = shop.offer("cir_apotheosis_gem");
        check(offer != null && offer.limit() == 2, "Daily gem offer missing");
        var primogem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        var mora = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora"));
        var gem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("apotheosis:gem"));
        // This test exercises the 32 + 10 purchase. PerfectGemTests covers the rare price.
        first.getRandom().setSeed(8L);
        second.getRandom().setSeed(9L);
        var firstRoll = stores.products(first, shop, offer).getFirst().icon();
        var secondRoll = stores.products(second, shop, offer).getFirst().icon();
        check(firstRoll.is(gem) && secondRoll.is(gem), "Daily shop did not generate gems");
        first.getInventory().add(new ItemStack(mora, 10));
        check(stores.buy(first, shop, offer).isEmpty(), "Daily gem purchase failed");
        check(first.getInventory().countItem(primogem) == 48 && first.getInventory().countItem(mora) == 0
            && first.getInventory().countItem(gem) == 1, "Daily purchase charged wrong amount");
        check(stores.remaining(first, shop, offer) == 1 && stores.remaining(second, shop, offer) == 2
            && stores.tradeCount(first, shop.id()) == 1 && stores.tradeCount(second, shop.id()) == 0,
            "Daily purchase leaked across player UUIDs");
        check(ItemStack.matches(firstRoll, stores.products(first, shop, offer).getFirst().icon())
            && ItemStack.matches(secondRoll, stores.products(second, shop, offer).getFirst().icon()),
            "Daily offers rerolled after purchase");
        check(!stores.buy(second, shop, offer).isEmpty() && stores.remaining(second, shop, offer) == 2
            && second.getInventory().countItem(primogem) == 10 && second.getInventory().countItem(gem) == 0,
            "Failed purchase changed another player's inventory or stock");
    }

    private static void regularShop(ServerLevel level) {
        var buyer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "regular-shop"));
        var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "other-shop"));
        var stores = KatheryneData.get(level.getServer()).stores;
        var shop = ShopDefinitions.get("shop");
        var daily = ShopDefinitions.get("daily_shop");
        var mora = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora"));
        var compass = shop.offer("teyvatshop:treasure_compass");
        check(compass != null && daily.offer(compass.id()) == null, "Compass must be a regular offer only");
        var instrument = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(compass.id())).orElseThrow();
        var bag = BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("teyvatdelight:portable_nutrition_bag")).orElseThrow();
        check(new ItemStack(instrument).getRarity() == Rarity.EPIC && new ItemStack(bag).getRarity() == Rarity.EPIC,
            "Compass and nutrition bag must both be Epic");
        var gems = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        var inventory = buyer.getInventory();
        inventory.add(new ItemStack(mora, 64));
        inventory.add(new ItemStack(gems, 63));
        check(!stores.buy(buyer, shop, compass).isEmpty() && inventory.countItem(mora) == 64
            && inventory.countItem(gems) == 63 && inventory.countItem(instrument) == 0, "Partial compass payment");
        inventory.add(new ItemStack(gems));
        check(stores.buy(buyer, shop, compass).isEmpty() && inventory.countItem(instrument) == 1
            && inventory.countItem(mora) == 0 && inventory.countItem(gems) == 0
            && stores.remaining(buyer, shop, compass) == 0 && stores.remaining(other, shop, compass) == 1,
            "Compass payment, output or per-player quota");
        var firstCompass = inventory.items.stream().filter(s -> s.is(instrument)).findFirst().orElseThrow();
        check(firstCompass.getMaxStackSize() == 1 && !firstCompass.isStackable()
            && TreasureCompass.rank(firstCompass) == cir.dailyshop.CompassRank.I
            && TreasureCompass.searches(firstCompass) == 0, "New compass must be unstackable, rank I and unused");
        long firstId = TreasureCompass.number(firstCompass);
        check(firstId > 0 && TreasureCompass.number(firstCompass.copy()) == firstId, "Missing compass ID on delivery");
        check(TreasureCompass.number(stores.row(other, shop, compass).outputs().getFirst().icon()) == 0,
            "Shop template inherited buyer's ID");
        var secondInventory = other.getInventory();
        secondInventory.add(new ItemStack(mora, 64));
        secondInventory.add(new ItemStack(gems, 64));
        other.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(instrument));
        check(cir.dailyshop.CompassInventory.LIMIT.equals(stores.buy(other, shop, compass))
            && secondInventory.countItem(mora) == 64 && secondInventory.countItem(gems) == 64
            && stores.remaining(other, shop, compass) == 1, "Duplicate compass charged the player or spent their quota");
        other.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
        check(stores.buy(other, shop, compass).isEmpty(), "Second player could not buy the compass");
        var secondCompass = secondInventory.items.stream().filter(s -> s.is(instrument)).findFirst().orElseThrow();
        long secondId = TreasureCompass.number(secondCompass);
        check(secondId > firstId, "Reused a compass number");
        instrument.inventoryTick(firstCompass, level, other, 0, true);
        check(TreasureCompass.number(firstCompass) == firstId, "A transfer renumbered the compass");
        var legacy = new ItemStack(instrument);
        instrument.inventoryTick(legacy, level, buyer, 0, true);
        check(TreasureCompass.number(legacy) > secondId, "Unnumbered compass did not receive a new ID");
        secondInventory.clearContent();
        inventory.clearContent();
        check(CompassScan.budget(39.99F) == 2 && CompassScan.budget(40F) == 1 && CompassScan.budget(85F) == 1,
            "Global compass scan budget");
        for (String id : List.of("starconch", "empty_feather_moth")) {
            check(BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse("teyvatdelight:" + id))
                .orElseThrow().is(CompassScan.CREATURES), "Missing compass entity " + id);
        }
        for (String id : List.of("small_lamp_grass_crop", "natural_shipo", "natural_coral_pearl",
                "growing_coral_shell", "pearl_bearing_coral_shell")) {
            check(BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("teyvatdelight:" + id))
                .orElseThrow().defaultBlockState().is(CompassScan.BLOCKS), "Missing compass block " + id);
        }
        int found = 0;
        for (var entry : Map.of("ae2:certus_quartz_crystal", 8, "ae2:fluix_crystal", 4,
                "extendedae:entro_crystal", 4, "extendedae_plus:lattra_crystal", 2,
                "create:rose_quartz", 4, "create:andesite_alloy", 8).entrySet()) {
            var id = ResourceLocation.parse(entry.getKey());
            var offer = shop.offer(entry.getKey());
            check(daily.offer(entry.getKey()) == null, "Material in daily shop " + id);
            boolean installed = net.neoforged.fml.ModList.get().isLoaded(id.getNamespace());
            check(installed == (offer != null), "Optional offer mismatch " + id);
            if (!installed) continue;
            found++;
            var product = BuiltInRegistries.ITEM.get(id);
            check(shop.offers().stream().filter(o -> o.id().equals(entry.getKey())).count() == 1, "Duplicate " + id);
            check(!stores.buy(buyer, shop, offer).isEmpty(), "Free purchase " + id);
            int price = entry.getKey().startsWith("extendedae") ? 4 : 2;
            buyer.getInventory().add(new ItemStack(mora, price - 1));
            check(!stores.buy(buyer, shop, offer).isEmpty() && buyer.getInventory().countItem(mora) == price - 1
                && stores.remaining(buyer, shop, offer) == 10, "Accepted short payment " + id);
            buyer.getInventory().clearContent();
            // Leave enough Mora for an eleventh purchase so the limit itself must reject it.
            buyer.getInventory().add(new ItemStack(mora, price * 11));
            for (int i = 0; i < 10; i++) check(stores.buy(buyer, shop, offer).isEmpty(), "Buy failed " + id);
            check(!stores.buy(buyer, shop, offer).isEmpty() && buyer.getInventory().countItem(mora) == price
                && buyer.getInventory().countItem(product) == entry.getValue() * 10
                && stores.remaining(other, shop, offer) == 10, "Mora, quantity or quota " + id);
            buyer.getInventory().clearContent();
        }
        System.out.println("[CIR test] Regular shop, 2/4 Mora batches, per-player limits, optional offers=" + found);
    }

    static void run(ServerLevel level) throws Exception {
        regularShop(level);
        RegionalShopTests.run(level);
        var first = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-first"));
        var second = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-second"));
        var field = PlayerList.class.getDeclaredField("playersByUUID");
        field.setAccessible(true);
        @SuppressWarnings("unchecked")
        var online = (Map<UUID, ServerPlayer>) field.get(level.getServer().getPlayerList());
        online.put(first.getUUID(), first);
        online.put(second.getUUID(), second);
        try {
            var data = KatheryneData.get(level.getServer());
            var a = data.commissionState(first);
            var b = data.commissionState(second);
            var book = data.commissions;
            var primogem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
            check(a != b && !book.claim(first, a).isEmpty(), "Shared state or empty reward claimed");
            progress(first, 0);
            for (int i = 0; i < 5; i++) settleRound(data, first, i);
            check(a.totalCompleted == 20 && b.totalCompleted == 0 && b.pending.isEmpty(), "Commissions shared");
            check(first.getInventory().countItem(primogem) == 0, "Milestone paid before top-bar claim");
            settleRound(data, second, 0);
            check(book.claim(second, b).isEmpty() && !book.claim(second, b).isEmpty(), "Duplicate top-bar claim");
            progress(second, 1);
            progress(first, 0);
            // The same player can collect multiple pending bonuses in the same game tick.
            for (int n = 1; n <= 5; n++) {
                check(book.claim(first, a).isEmpty(), "Milestone claim " + n + " failed");
                int expected = n * 10;
                check(a.pending.size() == 5 - n && first.getInventory().countItem(primogem) == expected,
                    "Wrong milestone payment or queue length");
                progress(first, n);
            }
            check(!book.claim(first, a).isEmpty(), "Empty milestone queue paid twice");
            WeeklyRewardTests.claim(first, 0);
            checkShop(data, first, second);
            // The sixth claim still grants its normal 10 Primogems, but never another three-point payout.
            settleRound(data, first, 5);
            check(book.claim(first, a).isEmpty() && first.getInventory().countItem(primogem) == 58,
                "Subsequent top-bar claim repeated or lost a reward");
            progress(first, 5);
            progress(second, 1);
            System.out.println("[CIR test] Five same-day claims paid 50 plus a manual weekly claim of 30, sixth paid 10, isolated commissions and gem stock passed");
        } finally {
            online.remove(first.getUUID());
            online.remove(second.getUUID());
        }
    }
}
