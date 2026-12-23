package cir.dailyshop.mixin;

import cir.dailyshop.api.CommissionItems;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.guoche.teyvatdelight.entity.katheryne.CommissionItemPlan", remap = false)
abstract class CommissionBookItemMixin {
    // Named item goals survive save/reload. Preview and payment share this slot predicate.
    @ModifyReturnValue(method = "matches", at = @At("RETURN"))
    private static boolean cir$checkComponents(boolean matched, ItemStack stack, CommissionBook.Objective goal) {
        return matched && CommissionItems.matches(goal.name, stack);
    }
}
