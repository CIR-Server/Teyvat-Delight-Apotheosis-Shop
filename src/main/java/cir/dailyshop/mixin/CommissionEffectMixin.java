package cir.dailyshop.mixin;

import cir.dailyshop.CombatCommissions;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LivingEntity.class)
abstract class CommissionEffectMixin {
    // NeoForge's Added event runs before update() can reject a weaker/shorter effect.
    @ModifyReturnValue(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("RETURN"))
    private boolean cir$appliedEffect(boolean applied, MobEffectInstance effect, Entity source) {
        if (applied && source != null) CombatCommissions.applied((LivingEntity) (Object) this, effect, source);
        return applied;
    }
}
