package cir.dailyshop.mixin;

import cir.dailyshop.ActivityCommissions;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = CommissionBook.class, remap = false)
abstract class ActivityCommissionMixin {
    // Includes manual redraws. The parent inserts the accepted instance at index zero.
    @Inject(method = "accept", at = @At("RETURN"))
    private void cir$discBaseline(ServerPlayer player, CommissionBook.State state, CommissionConfig.Template template,
            long cycle, CallbackInfo ci) {
        if (ActivityCommissions.DISC.equals(template.id())) {
            ActivityCommissions.watch(player, state.quests.getFirst().id);
        }
    }
}
