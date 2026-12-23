package cir.dailyshop.mixin;

import cir.dailyshop.FarmerDishData;
import cir.dailyshop.VillagerOffers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerTrades;
import net.minecraft.world.item.trading.MerchantOffers;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class VillagerOffersMixin {
    // Roll once after Minecraft has selected this level's offers. Earlier levels stay intact.
    @WrapOperation(method = "updateTrades", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/npc/Villager;addOffersFromItemListings(Lnet/minecraft/world/item/trading/MerchantOffers;[Lnet/minecraft/world/entity/npc/VillagerTrades$ItemListing;I)V"))
    private void cir$rollOffers(Villager villager, MerchantOffers offers, VillagerTrades.ItemListing[] listings,
                                 int count, Operation<Void> original) {
        int first = offers.size();
        original.call(villager, offers, listings, count);
        if (!villager.level().isClientSide && first < offers.size()) {
            VillagerOffers.replace(villager, offers, first);
        }
    }

    @Shadow private int numberOfRestocksToday;

    // Both paths restore stock before sending the offers to the trading player.
    @Inject(method = "restock", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/npc/Villager;resendOffersToTradingPlayer()V"))
    private void cir$restock(CallbackInfo ci) {
        FarmerDishData.restock((Villager) (Object) this);
    }

    @Inject(method = "catchUpDemand", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/npc/Villager;resendOffersToTradingPlayer()V"))
    private void cir$catchUp(CallbackInfo ci) {
        // With two prior restocks, vanilla only resends the menu and doesn't refill anything.
        if (numberOfRestocksToday < 2) FarmerDishData.restock((Villager) (Object) this);
    }

    // Only the actual vanilla promotion, never loading an already-master farmer from NBT.
    @Inject(method = "increaseMerchantCareer", at = @At("RETURN"))
    private void cir$promotion(CallbackInfo ci) {
        FarmerDishData.promoted((Villager) (Object) this);
    }

    @Inject(method = "setVillagerData", at = @At("HEAD"))
    private void cir$changeJob(VillagerData next, CallbackInfo ci) {
        Villager villager = (Villager) (Object) this;
        if (FarmerDishData.eligible(villager.getVillagerData()) && !FarmerDishData.eligible(next)) {
            FarmerDishData.forget(villager);
        }
    }
}
