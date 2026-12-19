package cir.dailyshop.mixin;

import cir.dailyshop.DailyShop;
import com.guoche.teyvatdelight.entity.katheryne.ShopBook;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = ShopBook.class, remap = false)
public abstract class ShopBookMixin {
    // Modify only the newly drawn list, before the original code saves it to Entry.rolled.
    @ModifyExpressionValue(
        method = "products",
        slice = @Slice(from = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/CommissionConfig;drawChoices(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/List;IZ)Ljava/util/List;")),
        at = @At(value = "INVOKE", target = "Ljava/util/stream/Stream;toList()Ljava/util/List;", ordinal = 0),
        require = 1, allow = 1, remap = false
    )
    private List<ItemStack> cir$generateProducts(List<ItemStack> rolled, ServerPlayer player,
                                                 ShopDefinitions.Shop shop, ShopDefinitions.Offer offer) {
        return "daily_shop".equals(shop.id()) ? DailyShop.finish(rolled, player, offer.id()) : rolled;
    }
}
