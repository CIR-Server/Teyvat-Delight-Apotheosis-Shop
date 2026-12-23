package cir.dailyshop.mixin;

import cir.dailyshop.ElementalCommissions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class FireTimerMixin {
    @Shadow private int remainingFireTicks;

    @Inject(method = "setRemainingFireTicks", at = @At("HEAD"))
    private void cir$trackFireOwner(int next, CallbackInfo ci) {
        if (next > 0 ? next <= remainingFireTicks : remainingFireTicks <= 0) return;
        if ((Object) this instanceof LivingEntity living && !living.level().isClientSide) {
            ElementalCommissions.fireChanged(living, next);
        }
    }
}
