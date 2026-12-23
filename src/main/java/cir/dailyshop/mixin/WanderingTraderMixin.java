package cir.dailyshop.mixin;

import cir.dailyshop.TraderOffers;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WanderingTrader.class)
public abstract class WanderingTraderMixin {
    // Vanilla rolls five common trades in a helper and one rare sale directly (e.g. a pufferfish bucket).
    @ModifyExpressionValue(method = "updateTrades", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/npc/VillagerTrades$ItemListing;getOffer(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/item/trading/MerchantOffer;"))
    private MerchantOffer cir$rareSale(MerchantOffer sale) {
        WanderingTrader trader = (WanderingTrader) (Object) this;
        return trader.level().isClientSide() ? sale : TraderOffers.rollPrimogem(sale, trader.getRandom());
    }

    // Trade rebalance moves both fish buckets into the final five-sale pool.
    @WrapOperation(method = "experimentalUpdateTrades", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/npc/WanderingTrader;addOffersFromItemListings(Lnet/minecraft/world/item/trading/MerchantOffers;[Lnet/minecraft/world/entity/npc/VillagerTrades$ItemListing;I)V"))
    private void cir$experimentalSales(WanderingTrader trader, MerchantOffers offers, VillagerTrades.ItemListing[] pool,
                                        int count, Operation<Void> original) {
        int first = offers.size();
        original.call(trader, offers, pool, count);
        if (trader.level().isClientSide() || pool != VillagerTrades.EXPERIMENTAL_WANDERING_TRADER_TRADES.getLast().getLeft()) return;
        int slot = -1;
        for (int i = first; i < offers.size(); i++) {
            MerchantOffer sale = offers.get(i);
            if (!sale.getBaseCostA().is(Items.EMERALD) || !sale.getCostB().isEmpty()) continue;
            if (sale.getResult().is(Items.PUFFERFISH_BUCKET)) {
                slot = i;
                break;
            }
            if (slot == -1 || sale.getResult().is(Items.TROPICAL_FISH_BUCKET)) slot = i;
        }
        if (slot >= 0) offers.set(slot, TraderOffers.rollPrimogem(offers.get(slot), trader.getRandom()));
    }

    // Run once when the server builds the merchant's offers, including experimental trades.
    @Inject(method = "updateTrades", at = @At("RETURN"))
    private void cir$addShopOffers(CallbackInfo ci) {
        TraderOffers.append((WanderingTrader) (Object) this);
    }
}
