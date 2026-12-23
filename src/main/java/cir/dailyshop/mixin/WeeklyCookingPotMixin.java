package cir.dailyshop.mixin;

import cir.dailyshop.WeeklyStats;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.OptionalInt;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.CookingPotBlock", remap = false)
abstract class WeeklyCookingPotMixin {
    // These branches are mutually exclusive. A successful take skips the menu entirely.
    @ModifyExpressionValue(method = "useItemOn", at = @At(value = "INVOKE",
        target = "Lvectorwing/farmersdelight/common/block/entity/CookingPotBlockEntity;useHeldItemOnMeal(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack cir$takeMeal(ItemStack meal, @Local(argsOnly = true) Player player) {
        if (!meal.isEmpty()) WeeklyStats.cookingPot(player);
        return meal;
    }

    @ModifyExpressionValue(method = "useItemOn", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Player;openMenu(Lnet/minecraft/world/MenuProvider;Lnet/minecraft/core/BlockPos;)Ljava/util/OptionalInt;"))
    private OptionalInt cir$openPot(OptionalInt menu, @Local(argsOnly = true) Player player) {
        if (menu.isPresent()) WeeklyStats.cookingPot(player);
        return menu;
    }
}
