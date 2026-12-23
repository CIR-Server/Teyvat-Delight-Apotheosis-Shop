package cir.dailyshop.mixin;

import cir.dailyshop.ElementalCommissions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.minecraft.world.item.enchantment.effects.Ignite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Ignite.class)
abstract class IgniteMixin {
    @WrapOperation(method = "apply", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;igniteForSeconds(F)V"))
    private void cir$fireAspect(Entity target, float seconds, Operation<Void> original, ServerLevel level,
                                int rank, EnchantedItemInUse item) {
        int before = target.getRemainingFireTicks();
        original.call(target, seconds);
        if (target.getRemainingFireTicks() > before) ElementalCommissions.markFire(target, item.owner());
    }
}
