package cir.dailyshop.mixin;

import cir.dailyshop.client.CompassHighlights;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LevelRenderer.class, remap = false)
abstract class CompassGlowColorMixin {
    // Limit the override to vanilla's outline buffer. Never recolor nameplates or edit a team.
    @WrapOperation(method = "renderLevel", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/entity/Entity;getTeamColor()I"))
    private int cir$compassOutline(Entity entity, Operation<Integer> original) {
        return CompassHighlights.glowing(entity) ? 0xffff55 : original.call(entity);
    }
}
