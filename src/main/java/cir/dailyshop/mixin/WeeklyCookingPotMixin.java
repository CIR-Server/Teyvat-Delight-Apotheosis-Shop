package cir.dailyshop.mixin;

import cir.dailyshop.WeeklyStats;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.CookingPotBlock", remap = false)
abstract class WeeklyCookingPotMixin {
    // Direct serving with a held container skips the menu entirely.
    @ModifyExpressionValue(method = "useItemOn", at = @At(value = "INVOKE",
        target = "Lvectorwing/farmersdelight/common/block/entity/CookingPotBlockEntity;useHeldItemOnMeal(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack cir$takeMeal(ItemStack meal, @Local(argsOnly = true) Player player) {
        if (!meal.isEmpty()) WeeklyStats.cookingPot(player);
        return meal;
    }
}
