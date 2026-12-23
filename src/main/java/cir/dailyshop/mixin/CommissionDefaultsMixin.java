package cir.dailyshop.mixin;

import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneShopConfig.RawStack;
import java.util.List;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = CommissionConfig.class, remap = false)
abstract class CommissionDefaultsMixin {
    // Adjust only stock values at install/reload. Never write to the parent mod's config or rewards.
    @ModifyVariable(method = "install", at = @At("HEAD"), argsOnly = true)
    private static CommissionConfig.Settings cir$dailyDefaults(CommissionConfig.Settings original) {
        int count = original.dailyCount();
        if (count == 1 && original.limit() == 4) count = 4;
        var bonus = original.milestoneReward();
        if (original.milestoneEvery() == 4 && bonus.random().isEmpty()
                && bonus.fixed().equals(List.of(new RawStack("teyvatdelight:primogem", 6)))) {
            bonus = new CommissionConfig.Reward(List.of(new RawStack("teyvatdelight:primogem", 10)), List.of());
        }
        if (count == original.dailyCount() && bonus == original.milestoneReward()) return original;
        return new CommissionConfig.Settings(original.refreshTime(), original.durationTicks(), count,
            original.limit(), original.rotation(), original.reward(), original.milestoneEvery(), bonus,
            original.pools(), original.templates());
    }
}
