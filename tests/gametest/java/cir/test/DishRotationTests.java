package cir.test;

import cir.dailyshop.FarmerDishData;
import com.guoche.teyvatdelight.api.TeyvatItemData;
import com.guoche.teyvatdelight.api.TeyvatTags;
import java.lang.reflect.Method;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

final class DishRotationTests {
    static final TagKey<Item> SPECIAL = TagKey.create(Registries.ITEM,
        ResourceLocation.parse("teyvatdelight:teyvat_special_dishes"));
    private static final String FILE = "cir_daily_shop_farmer_dishes";
    private static final long DAY = 24000L;

    private static void check(boolean condition, String message) {
        if (!condition) throw new IllegalStateException(message);
    }

    private static void dawn(ServerLevel level, int day) {
        level.setDayTime(day * DAY);
        FarmerDishData.calendar(new ServerTickEvent.Post(() -> true, level.getServer()));
    }

    private static int stars(MerchantOffer o) {
        return TeyvatItemData.getDisplayStars(o.getResult());
    }

    private static int expert(Villager v, int grade) {
        for (int i = 0; i < 100; i++) {
            var offers = VillagerTradeTests.roll(v, VillagerProfession.FARMER, 4);
            for (int slot = 0; slot < offers.size(); slot++) {
                var offer = offers.get(slot);
                if (offer.getResult().is(TeyvatTags.Items.TEYVAT_DISHES) && stars(offer) == grade) return slot;
            }
        }
        throw new IllegalStateException("Unable to roll expert grade " + grade);
    }

    private static void forceRoll(Villager v, int value) {
        for (int i = 0; i < 5000; i++) {
            if (RandomSource.create(i).nextInt(100) != value) continue;
            v.getRandom().setSeed(i);
            return;
        }
        throw new IllegalStateException("No seed");
    }

    @SuppressWarnings("unchecked")
    private static SavedData.Factory<FarmerDishData> factory() throws Exception {
        var f = FarmerDishData.class.getDeclaredField("FACTORY");
        f.setAccessible(true);
        return (SavedData.Factory<FarmerDishData>) f.get(null);
    }

    private static CompoundTag entry(ServerLevel level, Villager v) throws Exception {
        var data = level.getDataStorage().get(factory(), FILE);
        var rows = data.save(new CompoundTag(), level.registryAccess()).getList("Farmers", Tag.TAG_COMPOUND);
        for (Tag tag : rows) {
            CompoundTag row = (CompoundTag) tag;
            if (row.getUUID("Villager").equals(v.getUUID())) return row;
        }
        return null;
    }

    // Reopen the actual .dat and load the villager independently via its vanilla entity codec.
    private static Villager reload(ServerLevel level, Villager v) throws Exception {
        var server = level.getServer();
        var saved = v.saveWithoutId(new CompoundTag());
        level.getDataStorage().save();
        net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
        var folder = server.getWorldPath(LevelResource.ROOT).resolve("data");
        var disk = new DimensionDataStorage(folder.toFile(), server.getFixerUpper(), level.registryAccess());
        var reopened = disk.get(factory(), FILE);
        check(reopened != null, "Missing farmer file");
        level.getDataStorage().set(FILE, reopened);
        Villager loaded = EntityType.VILLAGER.create(level);
        loaded.load(saved);
        check(loaded.getUUID().equals(v.getUUID()), "Villager UUID changed");
        return loaded;
    }

    private static void legacyPrices(ServerLevel level) throws Exception {
        dawn(level, 60);
        for (int cost : new int[]{1, 4, 12}) {
            var v = EntityType.VILLAGER.create(level);
            v.getRandom().setSeed(1473L);
            int slot = expert(v, 2);
            var dish = v.getOffers().get(slot);
            var saved = new MerchantOffer(new ItemCost(Items.EMERALD, cost), dish.getItemCostB(),
                dish.getResult().copy(), 1, 1, dish.getXp(), dish.getPriceMultiplier(), 2);
            saved.setSpecialPriceDiff(-1);
            v.getOffers().set(slot, saved);
            v = reload(level, v);
            var before = entry(level, v);
            var other = v.getOffers().get(1 - slot);
            var prior = v.getOffers().get(slot);
            v.moveTo(level.getSharedSpawnPos().getCenter());
            check(level.addFreshEntity(v), "Could not load saved expert");
            var updated = v.getOffers().get(slot);
            if (cost == 1 || cost == 4) {
                check(updated.getBaseCostA().getCount() == 4 && updated.getResult().is(dish.getResult().getItem())
                    && updated.getMaxUses() == 2 && updated.getUses() == 1 && !updated.isOutOfStock()
                    && updated.getDemand() == prior.getDemand()
                    && updated.getSpecialPriceDiff() == prior.getSpecialPriceDiff()
                    && updated.getXp() == prior.getXp() && before.equals(entry(level, v)), "Legacy offer migration");
                updated.increaseUses();
                check(updated.isOutOfStock(), "Legacy offer gained more than one extra serving");
            } else {
                check(updated == prior && updated.getBaseCostA().getCount() == cost && entry(level, v) == null,
                    "Repriced an externally modified trade");
            }
            check(v.getOffers().get(1 - slot) == other, "Migration changed the other offer");
            v.discard();
        }
        System.out.println("[CIR test] Legacy dish repricing, stock, discounts, rotation and custom price passed");
    }

    private static void daily(ServerLevel level) throws Exception {
        dawn(level, 1);
        var v = EntityType.VILLAGER.create(level);
        v.getRandom().setSeed(7728L);
        int slot = expert(v, 3);
        var original = v.getOffers().get(slot).getResult().getItem();
        for (int day = 1; day < 7; day++) {
            dawn(level, day);
            forceRoll(v, 0);
            v.restock();
            check(v.getOffers().get(slot).getResult().is(original), "Early change on day " + day);
        }
        for (int day = 7; day <= 10; day++) {
            dawn(level, day);
            int chance = Math.min(30, (day - 6) * 10);
            check(entry(level, v).getInt("ChancePercent") == chance, "Wrong daily chance on " + day);
            forceRoll(v, chance);
            v.restock();
            if (day == 7) v = reload(level, v);
            forceRoll(v, 0);
            v.restock();
            check(v.getOffers().get(slot).getResult().is(original), "Second roll or inclusive threshold on " + day);
        }
        dawn(level, 11);
        var other = v.getOffers().get(1 - slot);
        var old = v.getOffers().get(slot);
        old.increaseUses();
        old.setSpecialPriceDiff(-2);
        forceRoll(v, 29);
        v.restock();
        var swapped = v.getOffers().get(slot);
        check(!swapped.getResult().is(original) && stars(swapped) == 3 && swapped.getBaseCostA().getCount() == 8
            && !swapped.getResult().is(SPECIAL),
            "Wrong expert replacement");
        check(other == v.getOffers().get(1 - slot) && swapped.getUses() == 0 && swapped.getMaxUses() == 2
            && swapped.getSpecialPriceDiff() == -2 && old.getDemand() == swapped.getDemand()
            && old.getXp() == swapped.getXp(), "Trade metadata or other slot changed");
        for (int day = 12; day <= 18; day++) {
            dawn(level, day);
            forceRoll(v, 0);
            v.restock();
            check(v.getOffers().get(slot) == swapped, "Seven full days of protection violated");
        }
        dawn(level, 19);
        check(entry(level, v).getInt("ChancePercent") == 10, "Chance did not reset to 10%");
        level.setDayTime(19 * DAY + 14000);
        forceRoll(v, 0);
        v.restock();
        check(v.getOffers().get(slot) == swapped && entry(level, v).getInt("ChancePercent") == 10, "Night roll");
        dawn(level, 20);
        forceRoll(v, 19);
        v.restock();
        check(v.getOffers().get(slot) != swapped, "Missed daytime roll");
        v.setVillagerData(v.getVillagerData().setProfession(VillagerProfession.CLERIC));
        check(entry(level, v) == null, "Former farmer still tracked");

        // A fresh farmer has unused restocks for vanilla's cross-day catch-up.
        v = EntityType.VILLAGER.create(level);
        v.getRandom().setSeed(410L);
        slot = expert(v, 2);
        v.getOffers().get(slot).increaseUses();
        v.shouldRestock();
        dawn(level, 26);
        forceRoll(v, 9);
        old = v.getOffers().get(slot);
        v.shouldRestock();
        check(v.getOffers().get(slot) != old && stars(v.getOffers().get(slot)) == 2,
            "Vanilla day-boundary catch-up skipped the dish");
        FarmerDishData.forget(v);
        System.out.println("[CIR test] Dish day 7/8/9+, catch-up, cooldown, midnight, other slot and .dat reload passed");
    }

    private static void masters(ServerLevel level) throws Exception {
        dawn(level, 30);
        Method promote = Villager.class.getDeclaredMethod("increaseMerchantCareer");
        promote.setAccessible(true);
        var v = EntityType.VILLAGER.create(level);
        v.getRandom().setSeed(20261223L);
        int bonuses = 0;
        for (int i = 0; i < 1280; i++) {
            int grade = i < 256 ? 2 : 3;
            int slot = expert(v, grade);
            var old = v.getOffers().get(slot);
            var other = v.getOffers().get(1 - slot);
            old.increaseUses();
            promote.invoke(v);
            var changed = v.getOffers().get(slot);
            check(changed.getBaseCostA().getCount() == (stars(changed) == 4 ? 24 : grade == 3 ? 8 : 4)
                && changed.getMaxUses() == 2 && changed.getUses() == 1, "Master price or stock");
            check(v.getVillagerData().getLevel() == 5 && v.getOffers().size() > 2 && v.getOffers().get(1 - slot) == other,
                "Vanilla master offers damaged");
            check(!changed.getResult().is(old.getResult().getItem()) && !changed.getResult().is(SPECIAL), "Promotion failed");
            if (stars(changed) == 4) {
                check(grade == 3 && BuiltInRegistries.ITEM.getKey(changed.getResult().getItem()).getPath().equals("moon_pie"),
                    "Invalid four-star sale");
                bonuses++;
            } else check(stars(changed) == grade, "Base grade changed");
        }
        check(bonuses >= 70 && bonuses < 140, "Master conditional rate " + bonuses);

        int slot = -1;
        Item original = null;
        for (int i = 0; i < 200; i++) {
            slot = expert(v, 3);
            original = v.getOffers().get(slot).getResult().getItem();
            promote.invoke(v);
            if (stars(v.getOffers().get(slot)) == 4) break;
        }
        check(stars(v.getOffers().get(slot)) == 4, "Missing four-star fixture");
        v = reload(level, v);
        var bonus = v.getOffers().get(slot);
        check(stars(bonus) == 4 && bonus.getBaseCostA().getCount() == 24, "Reload changed the special or its price");
        v.restock();
        check(v.getOffers().get(slot) == bonus, "Repeated same-day change");
        bonus.increaseUses();
        check(!bonus.isOutOfStock(), "Missing second four-star serving");
        bonus.increaseUses();
        check(bonus.isOutOfStock(), "Excess four-star servings");
        v.moveTo(level.getSharedSpawnPos().getCenter());
        check(level.addFreshEntity(v), "Could not load master");
        var other = v.getOffers().get(1 - slot);
        dawn(level, 31);
        var returned = v.getOffers().get(slot);
        check(stars(returned) == 3 && returned.getBaseCostA().getCount() == 8
            && !returned.getResult().is(original) && !returned.getResult().is(SPECIAL)
            && returned.getMaxUses() == 2 && returned.isOutOfStock()
            && v.getOffers().get(1 - slot) == other, "Four-star expiry altered stock or grade");
        for (int day = 31; day <= 38; day++) {
            dawn(level, day);
            forceRoll(v, 0);
            v.restock();
            check(v.getOffers().get(slot) == returned, "Master changed during protection");
        }
        dawn(level, 39);
        // Force a successful regular change AND the independent four-star roll.
        for (int seed = 0; seed < 10000; seed++) {
            var rng = RandomSource.create(seed);
            if (rng.nextInt(100) >= 10) continue;
            rng.nextInt(17);
            if (rng.nextInt(10) != 0) continue;
            v.getRandom().setSeed(seed);
            break;
        }
        v.restock();
        check(stars(v.getOffers().get(slot)) == 4 && v.getOffers().get(slot).getBaseCostA().getCount() == 24,
            "Regular change did not offer a four-star dish for 24 emeralds");
        // As in Zombie.killedEntity, copy only the vanilla offers and job after conversion.
        var zombie = v.convertTo(EntityType.ZOMBIE_VILLAGER, false);
        zombie.setVillagerData(v.getVillagerData());
        zombie.setTradeOffers(v.getOffers().copy());
        net.neoforged.neoforge.event.EventHooks.onLivingConvert(v, zombie);
        check(entry(level, v) == null, "Removed master still tracked");
        dawn(level, 40);
        Method cure = ZombieVillager.class.getDeclaredMethod("finishConversion", ServerLevel.class);
        cure.setAccessible(true);
        cure.invoke(zombie, level);
        Villager healed = level.getEntitiesOfClass(Villager.class, v.getBoundingBox().inflate(1))
            .stream().filter(candidate -> candidate.getVillagerData().getLevel() == 5).findFirst().orElseThrow();
        check(entry(level, healed) != null && stars(healed.getOffers().get(slot)) == 3
            && healed.getOffers().get(slot).getBaseCostA().getCount() == 8, "Cure left a four-star dish or price");
        healed.discard();
        check(entry(level, healed) == null, "Discarded villager stayed registered");
        System.out.println("[CIR test] Ordinary master upgrade, conversion and cure passed");
        System.out.println("[CIR test] 256 two-star promotions, 4-star specials " + bonuses
            + "/1024 three-star promotions, next dawn expiry and master cooldown passed");
    }

    private static void unloaded(ServerLevel level) throws Exception {
        dawn(level, 50);
        Method promote = Villager.class.getDeclaredMethod("increaseMerchantCareer");
        promote.setAccessible(true);
        Villager v = EntityType.VILLAGER.create(level);
        v.getRandom().setSeed(1234);
        int slot = -1;
        for (int i = 0; i < 200; i++) {
            slot = expert(v, 3);
            promote.invoke(v);
            if (stars(v.getOffers().get(slot)) == 4) break;
        }
        check(stars(v.getOffers().get(slot)) == 4, "No unloaded fixture");
        v = reload(level, v);
        dawn(level, 53);
        check(stars(v.getOffers().get(slot)) == 4, "Unloaded entity was mutated");
        v.moveTo(level.getSharedSpawnPos().getCenter());
        check(level.addFreshEntity(v), "Could not rejoin master");
        check(stars(v.getOffers().get(slot)) == 3 && entry(level, v).getLong("FirstRollDay") == 59,
            "Unloaded rotation changed the week");
        v.discard();
        System.out.println("[CIR test] Unloaded four-star expiry passed");
    }

    static void run(ServerLevel level) throws Exception {
        long old = level.getDayTime();
        try {
            daily(level);
            masters(level);
            unloaded(level);
            legacyPrices(level);
        } finally {
            level.setDayTime(old);
        }
    }
}
