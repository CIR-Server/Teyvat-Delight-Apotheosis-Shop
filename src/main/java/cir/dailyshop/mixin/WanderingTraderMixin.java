package cir.dailyshop.mixin;

import cir.dailyshop.TraderOffers;
import net.minecraft.world.entity.npc.WanderingTrader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WanderingTrader.class)
public abstract class WanderingTraderMixin {
    // Run once when the server builds the merchant's offers, including experimental trades.
    @Inject(method = "updateTrades", at = @At("RETURN"))
    private void cir$addShopOffers(CallbackInfo ci) {
        TraderOffers.append((WanderingTrader) (Object) this);
    }
}
