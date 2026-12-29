package cir.dailyshop.mixin;

import cir.dailyshop.client.CompassHighlights;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = Minecraft.class, remap = false)
abstract class CompassGlowMixin {
    @ModifyReturnValue(method = "shouldEntityAppearGlowing", at = @At("RETURN"))
    private boolean cir$compassGlow(boolean original, Entity entity) {
        return original || CompassHighlights.glowing(entity);
    }
}
