package cir.dailyshop.mixin;

import cir.dailyshop.api.CommissionItems;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.List;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "com.guoche.teyvatdelight.entity.katheryne.CommissionItemPlan", remap = false)
abstract class CommissionBookItemMixin {
    // The base planner includes equipped armor and the offhand. Limit only our gear
    // deliveries to storage and hotbar slots, identically for preview and settlement.
    @ModifyExpressionValue(method = "create", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/player/Inventory;getContainerSize()I"))
    private static int cir$gearSlots(int slots, Inventory inventory, List<CommissionBook.Objective> goals) {
        if (goals.size() != 1) return slots;
        String name = goals.getFirst().name;
        return name != null && name.startsWith("commission.cir_daily_shop.gear.")
            ? Math.min(slots, inventory.items.size()) : slots;
    }

    // Named item goals survive save/reload. Preview and payment share this slot predicate.
    @ModifyReturnValue(method = "matches", at = @At("RETURN"))
    private static boolean cir$checkComponents(boolean matched, ItemStack stack, CommissionBook.Objective goal) {
        return matched && CommissionItems.matches(goal.name, stack);
    }
}
