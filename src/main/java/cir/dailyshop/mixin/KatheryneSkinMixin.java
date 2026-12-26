package cir.dailyshop.mixin;

import cir.dailyshop.client.GuildSkin;
import com.guoche.teyvatdelight.client.katheryne.KatheryneScreen;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Re-skin Katheryne's own drawing calls. Leave widget layout, hit boxes and scrolling to the menu. */
@Mixin(value = KatheryneScreen.class, remap = false)
abstract class KatheryneSkinMixin {
    @WrapOperation(method = "renderBg", require = 0, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"))
    private void cir$container(GuiGraphics g, int x, int y, int right, int bottom, int color, Operation<Void> fill) {
        int width = right - x, height = bottom - y;
        switch (color) {
            case 0xc01c2527 -> GuildSkin.panel(g, x - 2, y - 2, width + 4, height + 4);
            case 0xff779693 -> {
                // The popup sprite includes all four 2 px outer strokes.
                if (width == 2 || height == 2) return;
                if (height == 1) GuildSkin.divider(g, x, y, width);
                else {
                    g.fill(x, y, right, bottom, 0xff8b8b8b);
                    g.fill(x, y, right - 1, bottom - 1, 0xffffffff);
                    g.fill(x + 1, y + 1, right - 1, bottom - 1, 0xffc6c6c6);
                }
            }
            case 0xff344143 -> {
                if (height == 1) g.fill(x, y, right, bottom, GuildSkin.LINE);
                else GuildSkin.inset(g, x, y, width, height);
            }
            default -> fill.call(g, x, y, right, bottom, color);
        }
    }

    @ModifyConstant(method = {"renderLabels", "renderIntroduction"}, require = 0, constant = @Constant(intValue = 0xff779693))
    private int cir$scrollThumb(int color) {
        return 0xffc6c6c6;
    }

    @ModifyConstant(method = "renderLabels", require = 0, constant = @Constant(intValue = 0xffadc2ba))
    private int cir$secondaryText(int color) {
        return GuildSkin.MUTED;
    }

    @Inject(method = "displayItem", require = 0, at = @At("HEAD"))
    private void cir$itemSlot(GuiGraphics g, ItemStack stack, int x, int y, CallbackInfo ci) {
        // Output and objective icons use dedicated slots. Keep balances and prices inline.
        if (!stack.isEmpty() && x < 70 && y >= 49) GuildSkin.slot(g, x, y);
    }

    @Inject(method = "renderCreature", require = 0, at = @At("HEAD"))
    private void cir$creatureSlot(GuiGraphics g, LivingEntity entity, int x, int y, int scale, CallbackInfo ci) {
        // Creature previews use an 18 by 20 scissor instead of the item renderer.
        GuildSkin.inset(g, x - 1, y - 1, 20, 22);
    }
}
