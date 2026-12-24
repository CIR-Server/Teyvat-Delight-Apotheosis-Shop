package cir.dailyshop;

import com.guoche.teyvatdelight.api.TeyvatItemData;
import com.guoche.teyvatdelight.api.TeyvatTags;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerProfession;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.TagsUpdatedEvent;

@EventBusSubscriber(modid = "teyvat_shop")
public final class VillagerOffers {
    static final int DISH_STOCK = 2;
    private static final ResourceLocation MORA = ResourceLocation.parse("teyvatdelight:mora");
    private static final ResourceLocation PEPPER = ResourceLocation.parse("teyvatdelight:pepper");
    private static final TagKey<Item> DRINKS = TagKey.create(Registries.ITEM, ResourceLocation.parse("c:drinks"));
    private static final TagKey<Item> SPECIAL = TagKey.create(Registries.ITEM,
        ResourceLocation.parse("teyvatdelight:teyvat_special_dishes"));
    private static List<Item> dishes = List.of();
    private static List<Item> fourStar = List.of();

    private VillagerOffers() {}

    static int dishPrice(ItemStack dish) {
        return switch (TeyvatItemData.getDisplayStars(dish)) {
            case 2 -> 4;
            case 3 -> 8;
            case 4 -> 24;
            default -> 0;
        };
    }

    @SubscribeEvent
    public static void refreshDishes(TagsUpdatedEvent event) {
        if (event.getUpdateCause() != TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD) return;
        List<Item> candidates = new ArrayList<>();
        List<Item> bonuses = new ArrayList<>();
        for (var holder : BuiltInRegistries.ITEM.getTagOrEmpty(TeyvatTags.Items.TEYVAT_DISHES)) {
            if (!BuiltInRegistries.ITEM.getKey(holder.value()).getNamespace().equals("teyvatdelight")
                    || holder.is(DRINKS) || holder.is(SPECIAL)) continue;
            ItemStack dish = holder.value().getDefaultInstance();
            int stars = TeyvatItemData.getDisplayStars(dish);
            if (!dish.has(DataComponents.FOOD) || dish.getUseAnimation() != UseAnim.EAT) continue;
            if (stars == 2 || stars == 3) candidates.add(holder.value());
            if (stars == 4) bonuses.add(holder.value());
        }
        dishes = List.copyOf(candidates);
        fourStar = List.copyOf(bonuses);
    }

    static Item alternative(ItemStack previous, RandomSource random) {
        int stars = TeyvatItemData.getDisplayStars(previous);
        List<Item> choices = dishes.stream().filter(item -> !previous.is(item)
            && TeyvatItemData.getDisplayStars(item.getDefaultInstance()) == stars).toList();
        return choices.isEmpty() ? null : choices.get(random.nextInt(choices.size()));
    }

    static Item masterSpecial(RandomSource random) {
        return !fourStar.isEmpty() && random.nextInt(10) == 0
            ? fourStar.get(random.nextInt(fourStar.size())) : null;
    }

    public static void replace(Villager villager, MerchantOffers offers, int first) {
        if (first >= offers.size()) return;
        VillagerData data = villager.getVillagerData();
        RandomSource random = villager.getRandom();
        if (data.getProfession() == VillagerProfession.CLERIC && data.getLevel() == 2) {
            replaceGold(offers, first, random);
        } else if (data.getProfession() == VillagerProfession.FARMER) {
            if (data.getLevel() == 2) replaceWithPepper(offers, first, random);
            if (data.getLevel() == 4) replaceStew(villager, offers, first, random);
        }
    }

    private static void replaceGold(MerchantOffers offers, int first, RandomSource random) {
        for (int slot = first; slot < offers.size(); slot++) {
            MerchantOffer offer = offers.get(slot);
            if (!offer.getBaseCostA().is(Items.GOLD_INGOT) || !offer.getCostB().isEmpty()
                    || !offer.getResult().is(Items.EMERALD)) continue;
            if (random.nextInt(4) == 0) {
                Item mora = BuiltInRegistries.ITEM.get(MORA);
                if (mora != Items.AIR) offers.set(slot, sale(offer, 24 + random.nextInt(13), mora, 2));
            }
            return;
        }
    }

    private static void replaceWithPepper(MerchantOffers offers, int first, RandomSource random) {
        Item pepper = BuiltInRegistries.ITEM.get(PEPPER);
        if (pepper == Items.AIR || !random.nextBoolean()) return;
        // Farmer's Delight may roll only purchases. Prefer a sale, then the vanilla pumpkin offer.
        int chosen = first;
        for (int slot = first; slot < offers.size(); slot++) {
            MerchantOffer offer = offers.get(slot);
            if (offer.getResult().is(pepper)) return;
            if (offer.getBaseCostA().is(Items.EMERALD)
                    || (offer.getBaseCostA().is(Items.PUMPKIN) && !offers.get(chosen).getBaseCostA().is(Items.EMERALD))) {
                chosen = slot;
            }
        }
        offers.set(chosen, sale(offers.get(chosen), 3, pepper, 1));
    }

    private static MerchantOffer sale(MerchantOffer original, int price, Item item, int count) {
        return new MerchantOffer(new ItemCost(Items.EMERALD, price), new ItemStack(item, count),
            original.getMaxUses(), original.getXp(), original.getPriceMultiplier());
    }

    private static void replaceStew(Villager villager, MerchantOffers offers, int first, RandomSource random) {
        if (dishes.isEmpty()) return;
        for (int slot = first; slot < offers.size(); slot++) {
            MerchantOffer offer = offers.get(slot);
            if (!offer.getResult().is(Items.SUSPICIOUS_STEW) || !offer.getBaseCostA().is(Items.EMERALD)
                    || !offer.getCostB().isEmpty()) continue;
            // Two stew variants can roll together. Only one coin flip and at most one replacement.
            if (random.nextBoolean()) {
                Item dish = dishes.get(random.nextInt(dishes.size()));
                ItemStack serving = dish.getDefaultInstance().copyWithCount(1);
                int price = dishPrice(serving);
                if (price == 0) return;
                offers.set(slot, new MerchantOffer(new ItemCost(Items.EMERALD, price), serving,
                    DISH_STOCK, offer.getXp(), offer.getPriceMultiplier()));
                FarmerDishData.register(villager, slot, dish);
            }
            return;
        }
    }
}
