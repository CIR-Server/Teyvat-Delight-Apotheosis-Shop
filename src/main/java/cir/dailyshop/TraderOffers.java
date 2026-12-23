package cir.dailyshop;

import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

public final class TraderOffers {
    private static final ResourceLocation MORA = ResourceLocation.parse("teyvatdelight:mora");
    private static final ResourceLocation PRIMOGEM = ResourceLocation.parse("teyvatdelight:primogem");

    private TraderOffers() {}

    public static MerchantOffer rollPrimogem(MerchantOffer original, RandomSource random) {
        // A modded rare listing can return null. Roll once for the slot even in that case.
        if (random.nextInt(10) != 0) return original;
        return BuiltInRegistries.ITEM.getOptional(PRIMOGEM).map(item ->
            new MerchantOffer(new ItemCost(Items.EMERALD, 32), new ItemStack(item), 5, 0, 0F)
        ).orElse(original);
    }

    public static void append(WanderingTrader trader) {
        if (trader.level().isClientSide()) return;
        RandomSource random = trader.getRandom();
        boolean sellMora = random.nextInt(10) == 0;
        boolean sellGem = random.nextInt(10) == 0;
        if (!sellMora && !sellGem) return;
        MerchantOffers offers = trader.getOffers();
        if (sellMora) {
            BuiltInRegistries.ITEM.getOptional(MORA).ifPresent(mora ->
                offers.add(new MerchantOffer(new ItemCost(Items.EMERALD, 32), new ItemStack(mora), 5, 0, 0F)));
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
