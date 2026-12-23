package cir.dailyshop.mixin;

import cir.dailyshop.ElementalCommissions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.github.L_Ender.cataclysm.event.ServerEventHandler", remap = false)
abstract class CataclysmRetaliationMixin {
    @WrapOperation(method = "onLivingDamage", require = 0,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;igniteForSeconds(F)V"))
    private static void cir$leggings(Entity attacker, float seconds, Operation<Void> ignite, LivingDamageEvent.Post event) {
        int before = attacker.getRemainingFireTicks();
        ignite.call(attacker, seconds);
        if (attacker.getRemainingFireTicks() > before) ElementalCommissions.markFire(attacker, event.getEntity());
    }

    @WrapOperation(method = "onShieldDamage", require = 0,
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;igniteForSeconds(F)V"))
    private static void cir$shield(LivingEntity attacker, float seconds, Operation<Void> ignite, LivingShieldBlockEvent event) {
        int before = attacker.getRemainingFireTicks();
        ignite.call(attacker, seconds);
        if (attacker.getRemainingFireTicks() > before) ElementalCommissions.markFire(attacker, event.getEntity());
    }
}
