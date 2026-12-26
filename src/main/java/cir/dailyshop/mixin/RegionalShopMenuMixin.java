package cir.dailyshop.mixin;

import cir.dailyshop.RegionalShop;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KatheryneMenu.class, remap = false)
abstract class RegionalShopMenuMixin implements RegionalShop.Menu {
    @Shadow @Final private ServerPlayer serverPlayer;
    @Shadow @Final private KatheryneEntity katheryne;
    @Shadow private String activeStore;
    @Unique private BlockPos cir$lastRegionPos;
    @Unique private RegionalShop.Region cir$region;
    @Unique private ShopDefinitions.Shop cir$base;
    @Unique private ShopDefinitions.Shop cir$localShop;

    // Use the same list for snapshots, visible-index/key validation and actual checkout.
    @ModifyExpressionValue(method = {"storeView",
        "handleAction(Lnet/minecraft/server/level/ServerPlayer;IIJLjava/lang/String;)V",
        "handleAction(Lnet/minecraft/server/level/ServerPlayer;II)V"},
        at = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions;get(Ljava/lang/String;)Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Shop;"),
        require = 4, allow = 4)
    private ShopDefinitions.Shop cir$regionalOffers(ShopDefinitions.Shop base) {
        if (base == null || !"shop".equals(base.id()) || !"shop".equals(activeStore)
                || serverPlayer == null || katheryne == null || !katheryne.isAlive()
                || katheryne.level() != serverPlayer.level()) return base;
        var region = RegionalShop.at(katheryne);
        cir$lastRegionPos = katheryne.blockPosition();
        if (cir$base != base || region != cir$region) {
            cir$base = base;
            cir$region = region;
            cir$localShop = region.appendTo(base);
        }
        return cir$localShop;
    }

    @Override public boolean cir$allowsRegional(ServerPlayer player, ShopDefinitions.Shop shop, ShopDefinitions.Offer offer) {
        return player == serverPlayer && player.containerMenu == (Object) this && "shop".equals(activeStore)
            && shop == cir$localShop && cir$base == ShopDefinitions.get("shop") && cir$region != null
            && cir$region.sells(offer) && katheryne != null && player.level() == katheryne.level()
            && ((KatheryneMenu) (Object) this).stillValid(player) && RegionalShop.at(katheryne) == cir$region;
    }

    @Inject(method = "broadcastChanges", at = @At("TAIL"))
    private void cir$followKatheryne(CallbackInfo ci) {
        if (serverPlayer == null || katheryne == null || !"shop".equals(activeStore)
                || cir$region == null || katheryne.blockPosition().equals(cir$lastRegionPos)
                || !katheryne.isAlive() || katheryne.level() != serverPlayer.level()) return;
        cir$lastRegionPos = katheryne.blockPosition();
        if (RegionalShop.at(katheryne) != cir$region) ((KatheryneMenu) (Object) this).sendSnapshot();
    }
}
