package cir.dailyshop.mixin;

import cir.dailyshop.WeeklyTasks;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = CommissionBook.class, remap = false)
abstract class WeeklyDailyCompletionMixin {
    // The top-bar claim consumes one pending milestone before give(). Individual commissions use claimCommission().
    @Inject(method = "claim", at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/CommissionBook;give(Lnet/minecraft/server/level/ServerPlayer;Ljava/util/List;)V",
        shift = At.Shift.AFTER), require = 1, allow = 1)
    private void cir$milestoneCollected(ServerPlayer player, CommissionBook.State state,
                                        CallbackInfoReturnable<String> cir) {
        WeeklyTasks.dailyComplete(player);
    }
}
