package cir.dailyshop.mixin;

import cir.dailyshop.WeeklyStats;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
abstract class WeeklyInvaderMixin {
    // Vanilla assigns kill credit after NeoForge's death cancellation checks.
    @Inject(method = "awardKillScore", at = @At("RETURN"))
    private void cir$invaderKill(Entity victim, int score, DamageSource source, CallbackInfo ci) {
        WeeklyStats.creditedKill((ServerPlayer) (Object) this, victim);
    }
}
