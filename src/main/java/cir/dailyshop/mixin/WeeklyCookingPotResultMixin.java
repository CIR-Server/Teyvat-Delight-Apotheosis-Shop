package cir.dailyshop.mixin;

import cir.dailyshop.WeeklyStats;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.container.CookingPotResultSlot", remap = false)
abstract class WeeklyCookingPotResultMixin {
    // Quick-move calls onTake only after transferring items. The remainder may be empty.
    // Count one successful removal, regardless of stack size. Hoppers never call the player slot.
    @Inject(method = "onTake", at = @At("RETURN"))
    private void cir$collectMeal(Player player, ItemStack stack, CallbackInfo ci) {
        WeeklyStats.cookingPot(player);
    }
}
