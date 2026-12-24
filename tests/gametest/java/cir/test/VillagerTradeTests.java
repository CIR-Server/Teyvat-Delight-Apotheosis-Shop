package cir.test;

import cir.dailyshop.VillagerOffers;
import com.guoche.teyvatdelight.api.TeyvatItemData;
import com.guoche.teyvatdelight.api.TeyvatTags;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;

final class VillagerTradeTests {
    private static final int ROLLS = 2048;

    private static void check(boolean condition, String detail) {
        if (!condition) throw new IllegalStateException(detail);
    }

    static MerchantOffers roll(Villager villager, VillagerProfession job, int level) {
        villager.setVillagerData(new VillagerData(VillagerType.PLAINS, VillagerProfession.NONE, 1));
        villager.setVillagerData(new VillagerData(VillagerType.PLAINS, job, level));
        MerchantOffers offers = villager.getOffers();
        check(offers.size() == 2 && offers == villager.getOffers(), "Trade count or reopen changed");
        return offers;
    }

    private static void checkSale(MerchantOffer offer, int count) {
        check(offer.getBaseCostA().is(Items.EMERALD) && offer.getCostB().isEmpty()
            && offer.getResult().getCount() == count, "Bad sale " + offer.getResult());
    }

    private static void checkRestock(ServerLevel level, Villager v, MerchantOffer offer) {
        Item item = offer.getResult().getItem();
        offer.increaseUses();
        check(!offer.isOutOfStock() && offer.getUses() == 1, "Missing second serving");
        offer.increaseUses();
        check(offer.isOutOfStock(), "Dish sold more than twice");
        CompoundTag data = new CompoundTag();
        v.saveWithoutId(data);
        Villager loaded = EntityType.VILLAGER.create(level);
        loaded.load(data);
        var saved = loaded.getOffers().stream().filter(o -> o.getResult().is(item)).findFirst().orElseThrow();
        check(saved.isOutOfStock(), "Reload reset dish stock");
        loaded.restock();
        check(saved.getUses() == 0 && saved.getMaxUses() == 2 && loaded.getOffers().contains(saved) && saved.getResult().is(item),
            "Restock changed the dish");
    }

    static void run(ServerLevel level) throws Exception {
        Item mora = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora"));
        Item pepper = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:pepper"));
        check(mora != Items.AIR && pepper != Items.AIR, "Missing Teyvat trade items");
        Villager v = EntityType.VILLAGER.create(level);
        v.getRandom().setSeed(541287L);
        int cleric = 0, farmer = 0, eligible = 0, dish = 0, doubles = 0, doubleHits = 0;
        Set<Integer> prices = new HashSet<>(), stars = new HashSet<>();
        Set<Item> menu = new HashSet<>();
        Set<Item> twoStar = new HashSet<>();
        for (int i = 0; i < ROLLS; i++) {
            boolean gold = false, soldMora = false, lapis = false;
            for (var o : roll(v, VillagerProfession.CLERIC, 2)) {
                gold |= o.getBaseCostA().is(Items.GOLD_INGOT) && o.getResult().is(Items.EMERALD);
                lapis |= o.getResult().is(Items.LAPIS_LAZULI);
                if (!o.getResult().is(mora)) continue;
                checkSale(o, 2);
                int price = o.getBaseCostA().getCount();
                check(price >= 24 && price <= 36, "Mora price");
                prices.add(price);
                soldMora = true;
                cleric++;
            }
            check(lapis && gold != soldMora, "Wrong cleric slot");
            int pepperCount = 0;
            for (var o : roll(v, VillagerProfession.FARMER, 2)) {
                if (!o.getResult().is(pepper)) continue;
                checkSale(o, 1);
                check(o.getBaseCostA().getCount() == 3, "Pepper must cost three emeralds");
                pepperCount++;
            }
            check(pepperCount <= 1, "Duplicate pepper");
            farmer += pepperCount;

            int slots = 0, replaced = 0;
            for (var o : roll(v, VillagerProfession.FARMER, 4)) {
                var result = o.getResult();
                if (result.is(Items.SUSPICIOUS_STEW)) slots++;
                if (!BuiltInRegistries.ITEM.getKey(result.getItem()).getNamespace().equals("teyvatdelight")) continue;
                checkSale(o, 1);
                int rank = TeyvatItemData.getDisplayStars(result);
                int price = rank == 2 ? 4 : 8;
                check(o.getBaseCostA().getCount() == price && o.getCostA().getCount() == price
                    && o.getMaxUses() == 2, "Dish price or stock: " + result);
                check((rank == 2 || rank == 3) && result.is(TeyvatTags.Items.TEYVAT_DISHES)
                    && result.has(DataComponents.FOOD) && result.getUseAnimation() == UseAnim.EAT, "Unexpected dish " + result);
                check(!result.is(DishRotationTests.SPECIAL), "Specialty in farmer pool " + result);
                if (rank == 2) twoStar.add(result.getItem());
                if (dish == 0) checkRestock(level, v, o);
                menu.add(result.getItem());
                stars.add(rank);
                slots++;
                replaced++;
            }
            check(replaced <= 1, "Two stew trades replaced");
            if (slots > 0) eligible++;
            if (slots == 2) {
                doubles++;
                doubleHits += replaced;
            }
            dish += replaced;
        }
        System.out.printf("[CIR test] Mora %d/%d (prices %d), pepper %d/%d, dishes %d/%d (double stew %d/%d), menu %d, stars %s%n",
            cleric, ROLLS, prices.size(), farmer, ROLLS, dish, eligible, doubleHits, doubles, menu.size(), stars);
        check(prices.size() == 13 && Math.abs(cleric - ROLLS / 4) < 100, "Cleric probability");
        check(Math.abs(farmer - ROLLS / 2) < 100, "Pepper probability");
        check(eligible > 500 && Math.abs(dish - eligible / 2) < 100 && menu.size() > 1 && stars.size() == 2,
            "Dish pool or probability");
        check(twoStar.size() == 9 && menu.size() == 27, "Unexpected standard menu in Teyvat Delight 1.2.1");
        check(doubles > 100 && Math.abs(doubleHits - doubles / 2) < doubles / 10, "Stew rolled per slot");

        // Simulate new offers appended after locked earlier offers, with no new entries to replace.
        var prior = roll(v, VillagerProfession.FARMER, 4);
        var saved = new MerchantOffers();
        saved.addAll(prior);
        for (int i = 0; i < 32; i++) {
            VillagerOffers.replace(v, prior, prior.size());
        }
        check(prior.equals(saved), "Replaced existing trades");
        for (var job : new VillagerProfession[]{VillagerProfession.BUTCHER, VillagerProfession.TOOLSMITH,
                VillagerProfession.WEAPONSMITH, VillagerProfession.ARMORER}) {
            for (var o : roll(v, job, 2)) {
                check(!o.getResult().is(mora) && !o.getResult().is(pepper)
                    && !o.getResult().is(TeyvatTags.Items.TEYVAT_DISHES), "Wrong profession");
            }
        }
        DishRotationTests.run(level.getServer().overworld());
    }
}
