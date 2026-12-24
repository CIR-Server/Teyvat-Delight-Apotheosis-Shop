package cir.test;

import cir.dailyshop.TraderOffers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

final class WanderingTradeTests {
    private static final int SAMPLES = 2048;

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static int checkSlot(MerchantOffers offers, Item primogem, boolean experimental, boolean hasMora) {
        int found = -1;
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer sale = offers.get(i);
            if (!sale.getResult().is(primogem)) continue;
            check(found == -1, "Duplicate Primogem");
            // Rebalance sells two rare items before common plants. In vanilla the plants come first.
            check(experimental ? (i == 2 || i == 3) : (i == 5 || (hasMora && i == 4)),
                "Wrong Primogem slot " + i);
            check(sale.getBaseCostA().is(Items.EMERALD) && sale.getCostA().getCount() == 32
                && sale.getCostB().isEmpty() && sale.getResult().getCount() == 1
                && sale.getMaxUses() == 5 && sale.getPriceMultiplier() == 0, "Invalid Primogem trade");
            found = i;
        }
        if (!experimental && found != -1) {
            check(offers.stream().noneMatch(o -> o.getResult().is(Items.PUFFERFISH_BUCKET)),
                "Pufferfish bucket survived a Primogem replacement");
        }
        return found;
    }

    private static void checkStock(ServerLevel level, WanderingTrader trader, Item product, int slot, int price) {
        MerchantOffers offers = trader.getOffers();
        MerchantOffer sale = offers.get(slot);
        for (int n = 0; n < 5; n++) {
            var emeralds = new ItemStack(Items.EMERALD, price);
            check(!sale.isOutOfStock() && sale.take(emeralds, ItemStack.EMPTY) && emeralds.isEmpty(), "Bad price or limit");
            sale.increaseUses();
        }
        check(sale.isOutOfStock() && trader.getOffers() == offers, "Reopened merchant rerolled");
        WanderingTrader loaded = EntityType.WANDERING_TRADER.create(level);
        loaded.load(trader.saveWithoutId(new CompoundTag()));
        check(loaded.getOffers().size() == offers.size() && loaded.getOffers().get(slot).getResult().is(product)
            && loaded.getOffers().get(slot).isOutOfStock(), "Trader stock was reset on load");
    }

    private static MerchantOffer sell(Item item) {
        return new MerchantOffer(new ItemCost(Items.EMERALD, 3), new ItemStack(item), 4, 0, .05F);
    }

    private static int moraSlot(MerchantOffers offers, Item mora) {
        int slot = -1;
        for (int i = 0; i < offers.size(); i++) {
            var o = offers.get(i);
            if (!o.getResult().is(mora)) continue;
            check(slot == -1 && o.getBaseCostA().is(Items.EMERALD) && o.getCostA().getCount() == 16
                && o.getCostB().isEmpty() && o.getResult().getCount() == 2
                && o.getPriceMultiplier() == 0 && o.getMaxUses() == 5, "Duplicate or incorrect Mora sale");
            slot = i;
        }
        return slot;
    }

    private static void plantSelection(ServerLevel level, Item mora, Item primogem) {
        var trader = EntityType.WANDERING_TRADER.create(level);
        var offers = trader.getOffers();
        trader.getRandom().setSeed(927444L);
        var flower = sell(Items.DANDELION);
        var tree = sell(Items.CHERRY_SAPLING);
        var seed = sell(Items.MELON_SEEDS);
        var fish = sell(Items.PUFFERFISH_BUCKET);
        var dye = sell(Items.GREEN_DYE);
        var coral = sell(Items.BRAIN_CORAL_BLOCK);
        var prime = sell(primogem);
        var buy = new MerchantOffer(new ItemCost(Items.OAK_SAPLING, 2), new ItemStack(Items.EMERALD), 5, 0, 0F);
        var protectedSales = java.util.List.of(buy, fish, prime, dye, coral);
        int[] removed = new int[3];
        int noPlants = 0;
        var plants = java.util.List.of(flower, tree, seed);
        for (int n = 0; n < 4096; n++) {
            offers.clear();
            offers.addAll(protectedSales);
            if (n < 3072) offers.addAll(plants);
            TraderOffers.append(trader);
            check(offers.containsAll(protectedSales), "Mora replaced a protected trade");
            int slot = moraSlot(offers, mora);
            int missing = 0;
            if (n < 3072) {
                for (int i = 0; i < plants.size(); i++) {
                    if (!offers.contains(plants.get(i))) { removed[i]++; missing++; }
                }
                check(missing == (slot >= 0 ? 1 : 0), "Wrong number of removed plant sales");
                if (slot >= 0) check(slot == 7, "Mora should occupy its own appended slot");
            } else if (slot >= 0) {
                check(slot == 5, "Plant-free stock lost a sale");
                noPlants++;
            }
        }
        for (int n : removed) check(Math.abs(n - 512) < 95, "Biased plant removal " + n);
        check(Math.abs(noPlants - 512) < 75, "Plant-free sale rate " + noPlants);
        System.out.println("[CIR test] Mora plant removal " + java.util.Arrays.toString(removed) + ", plant-free " + noPlants + "/1024");
    }

    private static void legacy(ServerLevel level, Item mora) {
        var trader = EntityType.WANDERING_TRADER.create(level);
        var offers = trader.getOffers();
        offers.clear();
        offers.add(sell(Items.CHERRY_SAPLING));
        var old = new MerchantOffer(new ItemCost(Items.EMERALD, 32), new ItemStack(mora), 5, 0, 0F);
        old.increaseUses();
        old.increaseUses();
        offers.add(old);
        offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 32), new ItemStack(mora), 8, 0, 0F));
        for (int n = 0; n < 2; n++) {
            var next = EntityType.WANDERING_TRADER.create(level);
            next.load(trader.saveWithoutId(new CompoundTag()));
            trader = next;
            offers = trader.getOffers();
            check(offers.size() == 3 && offers.get(0).getResult().is(Items.CHERRY_SAPLING), "Rerolled old trader");
            var sale = offers.get(1);
            check(sale.getResult().is(mora) && sale.getResult().getCount() == 2 && sale.getBaseCostA().getCount() == 16
                && sale.getUses() == 2 && sale.getMaxUses() == 5, "Legacy Mora conversion lost existing usage");
            check(offers.get(2).getMaxUses() == 8 && offers.get(2).getBaseCostA().getCount() == 32
                && offers.get(2).getResult().getCount() == 1, "Custom price changed");
        }
    }

    static void run(ServerLevel level) throws Exception {
        Item primogem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        Item mora = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora"));
        check(primogem != Items.AIR && mora != Items.AIR, "Missing currency");
        plantSelection(level, mora, primogem);
        legacy(level, mora);
        WanderingTrader trader = EntityType.WANDERING_TRADER.create(level);
        trader.getRandom().setSeed(1234123L);
        var field = AbstractVillager.class.getDeclaredField("offers");
        field.setAccessible(true);
        // GameTest starts with all feature flags enabled. Exercise both actual updateTrades paths.
        var world = level.getServer().getWorldData();
        var original = world.getDataConfiguration();
        var flag = FeatureFlagSet.of(FeatureFlags.TRADE_REBALANCE);
        try {
            for (boolean experimental : new boolean[]{false, true}) {
                var features = experimental ? original.enabledFeatures().join(flag) : original.enabledFeatures().subtract(flag);
                world.setDataConfiguration(new WorldDataConfiguration(original.dataPacks(), features));
                check(level.enabledFeatures().contains(FeatureFlags.TRADE_REBALANCE) == experimental, "Trade flag mismatch");
                int hits = 0, buckets = 0, skippedRare = 0, moraHits = 0, both = 0;
                int firstRare = 0, withFish = 0;
                for (int i = 0; i < SAMPLES; i++) {
                    field.set(trader, null);
                    MerchantOffers offers = trader.getOffers();
                    // The normal path may omit the chosen rare item if its listing returns null.
                    int base = experimental ? 9 : 6;
                    if (!experimental && offers.size() == 5) skippedRare++;
                    check(offers.size() >= (experimental ? 9 : 5) && offers.size() <= base + 2,
                        "Unexpected offer count " + offers.size() + " experimental=" + experimental);
                    int sale = moraSlot(offers, mora);
                    int slot = checkSlot(offers, primogem, experimental, sale >= 0);
                    if (slot >= 0 && hits++ == 0) checkStock(level, trader, primogem, slot, 32);
                    if (sale >= 0 && moraHits++ == 0) checkStock(level, trader, mora, sale, 16);
                    if (sale >= 0 && slot >= 0) both++;
                    if (slot == 2) firstRare++;
                    if (slot >= 0 && offers.stream().anyMatch(o -> o.getResult().is(Items.PUFFERFISH_BUCKET)
                        || o.getResult().is(Items.TROPICAL_FISH_BUCKET))) withFish++;
                    if (offers.stream().anyMatch(o -> o.getResult().is(Items.PUFFERFISH_BUCKET))) buckets++;
                }
                System.out.printf("[CIR test] Primogems %d/%d (rebalance=%s), %d pufferfish retained, %d five-slot lists, five uses and save passed%n",
                    hits, SAMPLES, experimental, buckets, skippedRare);
                check(buckets > 0 && Math.abs(hits - SAMPLES * .25) < 95, "Unexpected Primogem rates");
                if (experimental) {
                    check(withFish > 0 && Math.abs(firstRare - hits * .5) < 65, "Biased or misplaced rare replacements");
                    System.out.printf("[CIR test] Rare slots %d/%d, fish retained alongside Primogems %d%n",
                        firstRare, hits - firstRare, withFish);
                }
                System.out.printf("[CIR test] Mora %d/%d (rebalance=%s), both %d, legacy and stock passed%n",
                    moraHits, SAMPLES, experimental, both);
                check(Math.abs(moraHits - SAMPLES * .5) < 100 && Math.abs(both - SAMPLES * .125) < 75,
                    "Unexpected Mora or joint rate");
            }
        } finally {
            world.setDataConfiguration(original);
        }
    }
}
