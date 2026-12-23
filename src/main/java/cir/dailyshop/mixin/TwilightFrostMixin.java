package cir.dailyshop.mixin;

import cir.dailyshop.ElementalCommissions;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.enchantment.EnchantedItemInUse;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "twilightforest.enchantment.ApplyFrostedEffect", remap = false)
abstract class TwilightFrostMixin {
    @WrapOperation(method = "apply", require = 0, at = @At(value = "INVOKE",
        target = "Ltwilightforest/enchantment/ApplyFrostedEffect;doChillAuraEffect(Lnet/minecraft/world/entity/LivingEntity;IIZ)V"))
    private void cir$frostEnchant(LivingEntity target, int duration, int amplifier, boolean enabled,
            Operation<Void> original, ServerLevel level, int rank, EnchantedItemInUse item) {
        ElementalCommissions.withAura(target, item.owner(), () -> original.call(target, duration, amplifier, enabled));
    }
}

@Pseudo
@Mixin(targets = "twilightforest.events.EntityEvents", remap = false)
abstract class TwilightArmorMixin {
    @WrapOperation(method = "entityHurts", require = 0, at = @At(value = "INVOKE",
        target = "Ltwilightforest/enchantment/ApplyFrostedEffect;doChillAuraEffect(Lnet/minecraft/world/entity/LivingEntity;IIZ)V"))
    private void cir$frostArmor(LivingEntity target, int duration, int amplifier, boolean enabled,
            Operation<Void> original, LivingDamageEvent.Post event) {
        if (!enabled) {
            original.call(target, duration, amplifier, false);
            return;
        }
        ElementalCommissions.withAura(target, event.getEntity(), () -> original.call(target, duration, amplifier, true));
    }
}
