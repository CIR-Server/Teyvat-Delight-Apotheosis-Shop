package cir.dailyshop.mixin;

import cir.dailyshop.WeeklyTasks;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ServerPlayer.class)
abstract class ActiveGameModeMixin {
    // A cancellable pre-change event cannot tell whether the player actually entered spectator mode.
    @Inject(method = "setGameMode", at = @At("RETURN"))
    private void cir$changedMode(GameType mode, CallbackInfoReturnable<Boolean> result) {
        if (result.getReturnValueZ()) WeeklyTasks.modeChanged((ServerPlayer) (Object) this);
    }
}
