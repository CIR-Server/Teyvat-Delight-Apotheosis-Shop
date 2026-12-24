package cir.dailyshop.mixin;

import cir.dailyshop.ElementalCommissions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Entity.class)
abstract class CommissionLightningMixin {
    @WrapOperation(method = "thunderHit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean cir$attributeLightning(Entity target, DamageSource source, float amount,
            Operation<Boolean> original, ServerLevel level, LightningBolt bolt) {
        return ElementalCommissions.withStrike(target, source, bolt.getCause(),
                () -> original.call(target, source, amount));
    }
}
