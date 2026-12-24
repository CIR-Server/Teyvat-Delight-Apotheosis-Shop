package cir.dailyshop;

import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

public final class TraderOffers {
    private static final ResourceLocation MORA = ResourceLocation.parse("teyvatdelight:mora");
    private static final ResourceLocation PRIMOGEM = ResourceLocation.parse("teyvatdelight:primogem");

    private static final TagKey<Item> PLANTS = TagKey.create(Registries.ITEM,
        ResourceLocation.parse("teyvatshop:wandering_trader_plants"));

    private TraderOffers() {}

    public static MerchantOffer rollPrimogem(MerchantOffer original, RandomSource random) {
        // A modded rare listing can return null. Roll once for the slot even in that case.
        if (random.nextInt(4) != 0) return original;
        return BuiltInRegistries.ITEM.getOptional(PRIMOGEM).map(item ->
            new MerchantOffer(new ItemCost(Items.EMERALD, 32), new ItemStack(item), 5, 0, 0F)
        ).orElse(original);
    }

    public static void append(WanderingTrader trader) {
        if (trader.level().isClientSide()) return;
        RandomSource random = trader.getRandom();
        boolean sellMora = random.nextBoolean();
        boolean sellGem = random.nextInt(10) == 0;
        if (!sellMora && !sellGem) return;
        MerchantOffers offers = trader.getOffers();
        if (sellMora) {
            BuiltInRegistries.ITEM.getOptional(MORA).ifPresent(mora -> addMora(offers, random, mora));
        }
        if (sellGem) {
            Purity purity = random.nextBoolean() ? Purity.FLAWED : Purity.NORMAL;
            Gem gem = chooseGem(random, purity);
            if (gem != null) {
                int price = purity == Purity.FLAWED ? 32 : 64;
                offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, price), gem.toStack(purity), 1, 0, 0F));
            }
        }
    }

    private static MerchantOffer moraSale(Item mora) {
        return new MerchantOffer(new ItemCost(Items.EMERALD, 16), new ItemStack(mora, 2), 5, 0, 0F);
    }

    private static void addMora(MerchantOffers offers, RandomSource random, Item mora) {
        // Uniformly select one plant sale without affecting barter, buy orders or the fish-bucket pool.
        int slot = -1, candidates = 0;
        for (int i = 0; i < offers.size(); i++) {
            MerchantOffer sale = offers.get(i);
            if (sale.getResult().is(mora)) return;
            if (sale.getBaseCostA().is(Items.EMERALD) && sale.getCostB().isEmpty()
                    && sale.getResult().is(PLANTS) && random.nextInt(++candidates) == 0) slot = i;
        }
        if (slot >= 0) offers.remove(slot);
        // A trader with no plants still gets the same 50% roll.
        offers.add(moraSale(mora));
    }

    /** Convert only this add-on's former sale, without refreshing an existing trader's stock. */
    public static void upgradeLegacyMora(MerchantOffers offers) {
        Item mora = BuiltInRegistries.ITEM.getOptional(MORA).orElse(null);
        if (mora == null) return;
        for (int i = 0; i < offers.size(); i++) {
            var old = offers.get(i);
            if (!old.getResult().is(mora) || old.getResult().getCount() != 1
                    || !old.getBaseCostA().is(Items.EMERALD) || old.getBaseCostA().getCount() != 32
                    || !old.getCostB().isEmpty() || old.getMaxUses() != 5 || old.getXp() != 0
                    || old.getPriceMultiplier() != 0F
                    || !ItemStack.isSameItemSameComponents(old.getResult(), new ItemStack(mora))) continue;
            MerchantOffer sale = moraSale(mora);
            for (int n = 0; n < Math.min(old.getUses(), sale.getMaxUses()); n++) sale.increaseUses();
            offers.set(i, sale);
        }
    }

    private static Gem chooseGem(RandomSource random, Purity purity) {
        List<Gem> home = new ArrayList<>();
        List<Gem> away = new ArrayList<>();
        for (Gem gem : GemRegistry.INSTANCE.getValues()) {
            if (!purity.isAtLeast(gem.getMinPurity())) continue;
            var dimensions = gem.constraints().dimensions();
            if (dimensions.isEmpty() || dimensions.contains(Level.OVERWORLD)) home.add(gem);
            else away.add(gem);
        }
        // Roll the group first. Its probability does not depend on the number of eligible types.
        List<Gem> pool = random.nextBoolean() ? away : home;
        if (pool.isEmpty()) pool = pool == home ? away : home;
        return pool.isEmpty() ? null : pool.get(random.nextInt(pool.size()));
    }
}
