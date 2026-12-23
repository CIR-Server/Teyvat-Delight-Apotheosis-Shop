package cir.dailyshop.mixin;

import cir.dailyshop.WeeklyView;
import cir.dailyshop.client.WeeklyPanel;
import com.guoche.teyvatdelight.client.katheryne.KatheryneItemHitMap;
import com.guoche.teyvatdelight.client.katheryne.KatheryneScreen;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneNetwork;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreHeader;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = KatheryneScreen.class, remap = false)
abstract class WeeklyScreenMixin extends AbstractContainerScreen<KatheryneMenu> {
    @Shadow @Final private List<Button> tabs;
    @Shadow @Final private List<Button> purchases;
    @Shadow @Final private KatheryneItemHitMap itemHits;
    @Shadow private Button submit;
    @Shadow private Button pageLeft;
    @Shadow private Button pageRight;
    @Shadow private int tabOffset;
    @Shadow private KatheryneSnapshot renderedSnapshot;
    @Shadow private void claimMarker(GuiGraphics graphics, Button button) { throw new AssertionError(); }
    @Shadow private void updateButtons() { throw new AssertionError(); }

    @Unique private boolean cir$open;
    @Unique private long cir$sent = -1;
    @Unique private String cir$leaving;
    @Unique private WeeklyPanel cir$panel;
    @Unique private KatheryneSnapshot cir$source;
    @Unique private Button cir$material;
    @Unique private Button cir$specialty;
    @Unique private Button cir$claim;

    private WeeklyScreenMixin(KatheryneMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Unique private WeeklyPanel cir$current() {
        if (cir$source != menu.snapshot()) {
            cir$source = menu.snapshot();
            var value = WeeklyView.read(cir$source.commissions());
            cir$panel = value == null ? null : new WeeklyPanel(value);
            if (cir$panel == null || cir$source.stores().active().equals(cir$leaving)) {
                cir$open = false;
                itemHits.clear();
            }
            cir$leaving = null;
        }
        return cir$panel;
    }

    @ModifyReturnValue(method = "tabHeaders", at = @At("RETURN"))
    private List<StoreHeader> cir$tab(List<StoreHeader> original) {
        if (cir$current() == null) return original;
        var headers = new ArrayList<>(original);
        headers.add(1, new StoreHeader(WeeklyView.TAB, "gui.cir_daily_shop.weekly.tab"));
        return headers;
    }

    @Inject(method = "action", at = @At("HEAD"), cancellable = true)
    private void cir$select(int kind, int index, String key, CallbackInfo ci) {
        if (kind != 6) return;
        if (renderedSnapshot != menu.snapshot() || cir$sent == renderedSnapshot.revision()) {
            ci.cancel();
            return;
        }
        if (WeeklyView.TAB.equals(key)) {
            ci.cancel();
            if (cir$current() != null) {
                cir$open = true;
                itemHits.clear();
                updateButtons();
            }
        } else if (cir$open) {
            // The parent sends the regular tab request. Wait for its server snapshot before switching.
            cir$leaving = key;
            cir$sent = renderedSnapshot.revision();
        }
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void cir$init(CallbackInfo ci) {
        cir$material = cir$button(WeeklyView.MATERIAL);
        cir$specialty = cir$button(WeeklyView.SPECIALTY);
        cir$claim = addRenderableWidget(Button.builder(WeeklyPanel.text("claim"), b -> cir$send(WeeklyView.CLAIM))
            .bounds(leftPos + 219, topPos + 185, 91, 19).build());
        updateButtons();
    }

    @Unique private Button cir$button(int row) {
        // The parent's ready marker starts four pixels above the button.
        return addRenderableWidget(Button.builder(WeeklyPanel.text("submit"), b -> cir$send(row))
            .bounds(leftPos + 246, topPos + WeeklyPanel.y(row) + 2, 63, WeeklyPanel.ROW_HEIGHT - 4).build());
    }

    @Unique private void cir$send(int row) {
        if (!cir$open || renderedSnapshot != menu.snapshot() || cir$panel == null) return;
        if (cir$sent == renderedSnapshot.revision()) return;
        cir$sent = renderedSnapshot.revision();
        KatheryneNetwork.sendAction(menu.containerId, WeeklyView.ACTION, row, cir$sent,
            Long.toString(cir$panel.view().week()));
    }

    @Inject(method = "updateButtons", at = @At("TAIL"))
    private void cir$buttons(CallbackInfo ci) {
        if (cir$claim == null) return;
        cir$material.visible = cir$specialty.visible = cir$claim.visible = false;
        if (!cir$open || cir$panel == null) return;
        submit.visible = pageLeft.visible = pageRight.visible = false;
        for (Button b : purchases) b.visible = false;
        // Parent still knows the previously selected store. Keep that tab accessible.
        for (int i = 0; i < tabs.size(); i++) {
            Button b = tabs.get(i);
            if (i + tabOffset == 1) b.active = false;
            else if (i + tabOffset == 0) b.active = true;
            else if (i + tabOffset - 2 < menu.snapshot().stores().headers().size()) {
                b.active = !menu.snapshot().stores().headers().get(i + tabOffset - 2).locked();
            }
        }
        WeeklyView value = cir$panel.view();
        cir$material.visible = !value.materialPaid();
        cir$material.active = value.materialCount() >= value.target(WeeklyView.MATERIAL);
        cir$specialty.visible = !value.specialtyPaid();
        cir$specialty.active = value.specialtyCount() >= value.target(WeeklyView.SPECIALTY);
        cir$claim.visible = true;
        cir$claim.active = !value.claimed() && value.points() >= WeeklyView.REQUIRED;
        cir$claim.setMessage(WeeklyPanel.text(value.claimed() ? "claimed" : cir$claim.active ? "claim" : "locked"));
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void cir$render(GuiGraphics graphics, int x, int y, float partial, CallbackInfo ci) {
        if (cir$current() == null || !cir$open) return;
        ci.cancel();
        itemHits.clear();
        updateButtons();
        renderedSnapshot = menu.snapshot();
        super.render(graphics, x, y, partial);
        claimMarker(graphics, cir$material);
        claimMarker(graphics, cir$specialty);
        claimMarker(graphics, cir$claim);
        cir$panel.tooltip(graphics, font, x, y, leftPos, topPos);
    }

    @Inject(method = "renderBg", at = @At("HEAD"), cancellable = true)
    private void cir$background(GuiGraphics graphics, float partial, int x, int y, CallbackInfo ci) {
        if (!cir$open) return;
        ci.cancel();
        WeeklyPanel.background(graphics, leftPos, topPos);
    }

    @Inject(method = "renderLabels", at = @At("HEAD"), cancellable = true)
    private void cir$labels(GuiGraphics graphics, int x, int y, CallbackInfo ci) {
        if (!cir$open) return;
        ci.cancel();
        cir$panel.draw(graphics, font, title, itemHits, leftPos, topPos);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void cir$click(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (cir$open) cir.setReturnValue(super.mouseClicked(x, y, button));
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void cir$scroll(double x, double y, double sx, double sy, CallbackInfoReturnable<Boolean> cir) {
        if (cir$open) cir.setReturnValue(true);
    }
}
