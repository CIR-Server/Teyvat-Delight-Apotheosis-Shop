package cir.dailyshop.mixin;

import cir.dailyshop.ShopRefreshCard;
import cir.dailyshop.TraderOffers;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WanderingTrader.class)
public abstract class WanderingTraderMixin extends AbstractVillager implements ShopRefreshCard.TraderStock {
    protected WanderingTraderMixin(EntityType<? extends AbstractVillager> type, Level level) {
        super(type, level);
    }

    @Override public int cir$restockSoldOut() {
        // Never generate offers for a trader whose inventory has not been opened.
        return offers == null ? 0 : ShopRefreshCard.restock(offers);
    }

    @Inject(method = "readAdditionalSaveData", at = @At("RETURN"))
    private void cir$upgradeMora(CompoundTag tag, CallbackInfo ci) {
        // getOffers() would roll a new inventory for an unopened trader.
        if (!level().isClientSide() && offers != null && tag.contains("Offers")) {
            TraderOffers.upgradeLegacyMora(offers);
        }
    }

    // Vanilla rolls five common trades in a helper and one rare sale directly (e.g. a pufferfish bucket).
    @ModifyExpressionValue(method = "updateTrades", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/npc/VillagerTrades$ItemListing;getOffer(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/util/RandomSource;)Lnet/minecraft/world/item/trading/MerchantOffer;"))
    private MerchantOffer cir$rareSale(MerchantOffer sale) {
        WanderingTrader trader = (WanderingTrader) (Object) this;
        return trader.level().isClientSide() ? sale : TraderOffers.rollPrimogem(sale, trader.getRandom());
    }

    // The experimental pools are buy orders, rare sales, then common sales.
    // Only roll once for the rare group, regardless of how many entries it generated.
    @WrapOperation(method = "experimentalUpdateTrades", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/npc/WanderingTrader;addOffersFromItemListings(Lnet/minecraft/world/item/trading/MerchantOffers;[Lnet/minecraft/world/entity/npc/VillagerTrades$ItemListing;I)V"))
    private void cir$experimentalSales(WanderingTrader trader, MerchantOffers offers, VillagerTrades.ItemListing[] pool,
                                        int count, Operation<Void> original) {
        int first = offers.size();
        original.call(trader, offers, pool, count);
        if (trader.level().isClientSide() || offers.size() <= first
                || pool != VillagerTrades.EXPERIMENTAL_WANDERING_TRADER_TRADES.get(1).getLeft()) return;
        int slot = first + trader.getRandom().nextInt(offers.size() - first);
        offers.set(slot, TraderOffers.rollPrimogem(offers.get(slot), trader.getRandom()));
    }

    // Run once when the server builds the merchant's offers, including experimental trades.
    @Inject(method = "updateTrades", at = @At("RETURN"))
    private void cir$addShopOffers(CallbackInfo ci) {
        TraderOffers.append((WanderingTrader) (Object) this);
    }
}
