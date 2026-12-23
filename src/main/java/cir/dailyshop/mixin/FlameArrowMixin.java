package cir.dailyshop.mixin;

import cir.dailyshop.ElementalCommissions;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalBooleanRef;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractArrow.class)
abstract class FlameArrowMixin {
    // Vanilla ignites before the damage check and restores the previous timer if the hit fails.
    @WrapOperation(method = "onHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;igniteForSeconds(F)V"))
    private void cir$beforeArrowHit(Entity target, float seconds, Operation<Void> original,
            @Share("extended") LocalBooleanRef extended, @Share("prior") LocalRef<ServerPlayer> prior) {
        int before = target.getRemainingFireTicks();
        prior.set(ElementalCommissions.fireOwner(target));
        original.call(target, seconds);
        extended.set(target.getRemainingFireTicks() > before);
    }

    @ModifyExpressionValue(method = "onHitEntity", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean cir$afterArrowHit(boolean success, EntityHitResult hit,
            @Share("extended") LocalBooleanRef extended, @Share("prior") LocalRef<ServerPlayer> prior) {
        if (extended.get()) {
            Entity owner = success ? ((AbstractArrow) (Object) this).getOwner() : prior.get();
            ElementalCommissions.markFire(hit.getEntity(), owner);
        }
        return success;
    }
}
