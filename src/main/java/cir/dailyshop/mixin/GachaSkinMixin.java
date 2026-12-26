package cir.dailyshop.mixin;

import cir.dailyshop.client.GuildSkin;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** Only the outer frame of Katheryne's reward preview. Leave rarity cells and the reveal intact. */
@Pseudo
@Mixin(targets = "com.guoche.teyvatdelight.client.katheryne.GachaScreen", remap = false)
abstract class GachaSkinMixin {
    @WrapOperation(method = "render", require = 0, at = @At(value = "INVOKE", ordinal = 1,
        target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
    private void cir$wishPanel(GuiGraphics g, int x, int y, int right, int bottom, int color, Operation<Void> fill) {
        if (color == 0xff18282b) GuildSkin.panel(g, x, y, right - x, bottom - y);
        else fill.call(g, x, y, right, bottom, color);
    }

    @WrapOperation(method = "render", require = 0, at = @At(value = "INVOKE", ordinal = 0,
        target = "Lnet/minecraft/client/gui/GuiGraphics;renderOutline(IIIII)V"))
    private void cir$wishFrame(GuiGraphics g, int x, int y, int width, int height, int color, Operation<Void> draw) {
        if (color != 0xff91b5ac) draw.call(g, x, y, width, height, color);
    }
}
