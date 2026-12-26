package cir.dailyshop.mixin;

import cir.dailyshop.ElementalCommissions;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(Entity.class)
abstract class CommissionLightningMixin {
    @WrapOperation(method = "thunderHit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean cir$attributeLightning(Entity target, DamageSource source, float amount,
            Operation<Boolean> original, ServerLevel level, LightningBolt bolt) {
        return ElementalCommissions.withStrike(target, source, bolt,
                () -> original.call(target, source, amount));
    }
}

@Mixin(LivingEntity.class)
abstract class ChannelingCooldownMixin {
    // Only the rejection between lastHurt and actuallyHurt. Canceled, immune, dead,
    // and fully shielded targets must not gain any progress from a failed hurt call.
    @ModifyReturnValue(method = "hurt", at = @At("RETURN"), require = 1, allow = 1,
        slice = @Slice(from = @At(value = "FIELD", ordinal = 0,
            target = "Lnet/minecraft/world/entity/LivingEntity;lastHurt:F"),
            to = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/world/entity/LivingEntity;actuallyHurt(Lnet/minecraft/world/damagesource/DamageSource;F)V")))
    private boolean cir$channelingCooldown(boolean hurt, DamageSource source, float amount) {
        if (!hurt && source.is(DamageTypes.LIGHTNING_BOLT)) {
            ElementalCommissions.strikeDamage((LivingEntity) (Object) this, source, amount, true);
        }
        return hurt;
    }
}
