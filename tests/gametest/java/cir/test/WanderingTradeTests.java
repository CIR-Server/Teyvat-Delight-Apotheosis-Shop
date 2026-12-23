package cir.test;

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
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

final class WanderingTradeTests {
    private static final int SAMPLES = 2048;

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static int checkSlot(MerchantOffers offers, Item primogem, boolean experimental) {
        int found = -1;
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer sale = offers.get(i);
            if (!sale.getResult().is(primogem)) continue;
            check(found == -1, "Duplicate Primogem");
            check(experimental ? i >= 4 && i < 9 : i == 5, "Wrong Primogem slot " + i);
            check(sale.getBaseCostA().is(Items.EMERALD) && sale.getCostA().getCount() == 32
                && sale.getCostB().isEmpty() && sale.getResult().getCount() == 1
                && sale.getMaxUses() == 5 && sale.getPriceMultiplier() == 0, "Invalid Primogem trade");
            found = i;
        }
        if (found != -1) {
            check(offers.stream().noneMatch(o -> o.getResult().is(Items.PUFFERFISH_BUCKET)),
                "Pufferfish bucket survived a Primogem replacement");
        }
        return found;
    }

    private static void checkStock(ServerLevel level, WanderingTrader trader, Item primogem, int slot) {
        MerchantOffers offers = trader.getOffers();
        MerchantOffer sale = offers.get(slot);
        for (int n = 0; n < 5; n++) {
            var emeralds = new ItemStack(Items.EMERALD, 32);
            check(!sale.isOutOfStock() && sale.take(emeralds, ItemStack.EMPTY) && emeralds.isEmpty(), "Bad price or limit");
            sale.increaseUses();
        }
        check(sale.isOutOfStock() && trader.getOffers() == offers, "Reopened merchant rerolled");
        WanderingTrader loaded = EntityType.WANDERING_TRADER.create(level);
        loaded.load(trader.saveWithoutId(new CompoundTag()));
        check(loaded.getOffers().size() == offers.size() && loaded.getOffers().get(slot).getResult().is(primogem)
            && loaded.getOffers().get(slot).isOutOfStock(), "Primogem stock was reset on load");
    }

    static void run(ServerLevel level) throws Exception {
        Item primogem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        check(primogem != Items.AIR, "Missing Primogem");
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
                int hits = 0, buckets = 0, skippedRare = 0;
                for (int i = 0; i < SAMPLES; i++) {
                    field.set(trader, null);
                    MerchantOffers offers = trader.getOffers();
                    // The normal path may omit the chosen rare item if its listing returns null.
                    int base = experimental ? 9 : 6;
                    if (!experimental && offers.size() == 5) skippedRare++;
                    check(offers.size() >= (experimental ? 9 : 5) && offers.size() <= base + 2,
                        "Unexpected offer count " + offers.size() + " experimental=" + experimental);
                    int slot = checkSlot(offers, primogem, experimental);
                    if (slot >= 0 && hits++ == 0) checkStock(level, trader, primogem, slot);
                    if (offers.stream().anyMatch(o -> o.getResult().is(Items.PUFFERFISH_BUCKET))) buckets++;
                }
                System.out.printf("[CIR test] Primogems %d/%d (rebalance=%s), %d pufferfish retained, %d five-slot lists, five uses and save passed%n",
                    hits, SAMPLES, experimental, buckets, skippedRare);
                check(buckets > 0 && Math.abs(hits - SAMPLES * .1) < 60, "Unexpected Primogem rates");
            }
        } finally {
            world.setDataConfiguration(original);
        }
    }
}
