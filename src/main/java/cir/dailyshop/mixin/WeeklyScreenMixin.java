package cir.dailyshop.mixin;

import cir.dailyshop.GemTimerView;
import cir.dailyshop.WeeklyView;
import cir.dailyshop.client.DailyRow;
import cir.dailyshop.client.MythicReveal;
import cir.dailyshop.client.PerfectGemBadge;
import cir.dailyshop.client.ShopNavigation;
import cir.dailyshop.client.WeeklyPanel;
import com.guoche.teyvatdelight.client.katheryne.KatheryneItemHitMap;
import com.guoche.teyvatdelight.client.katheryne.KatheryneScreen;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.ObjectiveView;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.Snapshot;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook.View;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneNetwork;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StackAmount;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreHeader;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot.StoreRow;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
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
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Slice;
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
    @Shadow private int scroll;
    @Shadow private KatheryneSnapshot renderedSnapshot;
    @Shadow private Component title(View quest) { throw new AssertionError(); }
    @Shadow private Component targetName(ObjectiveView goal) { throw new AssertionError(); }
    @Shadow private void claimMarker(GuiGraphics graphics, Button button) { throw new AssertionError(); }
    @Shadow private void updateButtons() { throw new AssertionError(); }
    @Shadow private Snapshot view() { throw new AssertionError(); }

    // Only the meter width and numerator use today's settled rows. Claim markers,
    // button hit testing and any unpaid bonus from yesterday use the original queue.
    @ModifyExpressionValue(method = "renderLabels", at = {
        @At(value = "INVOKE", ordinal = 0, target = "Lcom/guoche/teyvatdelight/entity/katheryne/CommissionBook$Snapshot;claimable()I"),
        @At(value = "INVOKE", ordinal = 2, target = "Lcom/guoche/teyvatdelight/entity/katheryne/CommissionBook$Snapshot;claimable()I")
    }, require = 2, allow = 2)
    private int cir$separateClaimMarker(int count) {
        return cir$fourDaily() ? 0 : count;
    }

    @ModifyExpressionValue(method = "renderLabels", at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/CommissionBook$Snapshot;remainder()I"),
        require = 2, allow = 2)
    private int cir$completedToday(int remainder) {
        return cir$fourDaily() ? view().completed() : remainder;
    }

    @Unique private boolean cir$fourDaily() {
        var board = view();
        return board.limit() == 4 && board.every() == 4 && board.total() == 4;
    }

    @Unique private final ShopNavigation cir$nav = new ShopNavigation();
    @Unique private long cir$claimRevision = -1;
    @Unique private WeeklyPanel cir$panel;
    @Unique private final Map<View, DailyRow> cir$dailyRows = new IdentityHashMap<>();
    @Unique private KatheryneSnapshot cir$source;
    @Unique private Button[] cir$rows;
    @Unique private Button cir$claim;
    @Unique private final MythicReveal cir$reveal = new MythicReveal();
    @Unique private final PerfectGemBadge cir$gem = new PerfectGemBadge();

    private WeeklyScreenMixin(KatheryneMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Unique private WeeklyPanel cir$current() {
        if (cir$source != menu.snapshot()) {
            cir$source = menu.snapshot();
            cir$dailyRows.clear();
            var value = WeeklyView.read(cir$source.commissions());
            cir$panel = value == null ? null : new WeeklyPanel(value);
            boolean weekly = cir$nav.weekly();
            if (cir$panel == null) {
                cir$nav.reset();
            } else {
                cir$navigate(cir$nav.receive(cir$source.stores().active(), cir$source.revision(),
                    "gui.teyvatdelight.katheryne.stale".equals(cir$source.feedback())));
            }
            if (weekly != cir$nav.weekly()) itemHits.clear();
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
        if (kind == 5 && index == MythicReveal.INDEX && cir$reveal.hidden()) {
            ci.cancel();
            return;
        }
        if (kind != 6) return;
        cir$gem.hide();
        if (cir$current() == null) return;
        ci.cancel();
        if (WeeklyView.TAB.equals(key)) {
            cir$nav.openWeekly();
            cir$reveal.show(null);
        } else {
            if (!cir$available(key)) return;
            cir$navigate(cir$nav.select(key, cir$source.stores().active(), cir$source.revision()));
            if (!cir$nav.weekly()) cir$reveal.show(cir$source.stores());
        }
        itemHits.clear();
        updateButtons();
    }

    @Unique private boolean cir$available(String key) {
        if (key.isEmpty()) return true;
        for (var header : cir$source.stores().headers()) {
            if (header.id().equals(key)) return !header.locked();
        }
        return false;
    }

    @Unique private void cir$navigate(String key) {
        if (key == null) return;
        if (!cir$available(key)) {
            cir$nav.reset();
            return;
        }
        // Only read-only tab changes can retry. Purchases and claims retain the rendered revision.
        KatheryneNetwork.sendAction(menu.containerId, 6, 0, cir$source.revision(), key);
    }

    // Let Katheryne create the extra button with her own click handler and locked-store checks.
    @ModifyConstant(method = "init", constant = @Constant(intValue = 3), require = 1, allow = 1)
    private int cir$createTabs(int count) {
        return count + 1;
    }

    @Unique private boolean cir$fourTabs() {
        return cir$panel != null && menu.snapshot().stores().headers().size() == 2;
    }

    // The three constants control the offset clamp, arrow visibility and right arrow.
    // Stop before the separate commission page tooltip, which also has three arguments.
    @ModifyConstant(method = "updateButtons", constant = @Constant(intValue = 3), require = 3, allow = 3,
        slice = @Slice(to = @At(value = "FIELD", ordinal = 0,
            target = "Lcom/guoche/teyvatdelight/client/katheryne/KatheryneScreen;pageLeft:Lnet/minecraft/client/gui/components/Button;")))
    private int cir$visibleTabs(int count) {
        return cir$fourTabs() ? 4 : count;
    }

    // Fit the progress counter and the English weekly label before vanilla clips the text.
    // Three 4 px gaps plus the four widths fill x=8..311. Custom shops keep native paging.
    @Unique private static final int[] cir$tabEdges = {8, 108, 198, 248, 316};

    @Inject(method = "updateButtons", at = @At(value = "INVOKE", ordinal = 0, shift = At.Shift.AFTER,
        target = "Lnet/minecraft/client/gui/components/Button;setWidth(I)V"))
    private void cir$layoutTabs(CallbackInfo ci, @Local Button button) {
        int slot = tabs.indexOf(button);
        if (!cir$fourTabs()) {
            if (slot == 3) button.visible = false;
            return;
        }
        button.setX(leftPos + cir$tabEdges[slot]);
        button.setWidth(cir$tabEdges[slot + 1] - cir$tabEdges[slot] - 4);
    }

    @Inject(method = "init", at = @At("TAIL"))
    private void cir$init(CallbackInfo ci) {
        cir$gem.hide();
        cir$dailyRows.clear();
        cir$rows = new Button[WeeklyView.ROWS];
        for (int i = 0; i < cir$rows.length; i++) cir$rows[i] = cir$button(i);
        cir$claim = addRenderableWidget(Button.builder(WeeklyPanel.text("claim"), b -> cir$send(WeeklyView.CLAIM))
            .bounds(leftPos + 219, topPos + 185, 91, 19).build());
        updateButtons();
    }

    @Unique private Button cir$button(int row) {
        // The parent's ready marker starts four pixels above the button.
        return addRenderableWidget(Button.builder(WeeklyPanel.text("submit"), b -> {
            if (cir$panel == null) return;
            cir$send(cir$panel.view().done(row) ? WeeklyView.claimAction(row) : row);
        })
            .bounds(leftPos + 246, topPos + WeeklyPanel.y(row) + 2, 63, WeeklyPanel.ROW_HEIGHT - 4).build());
    }

    @Unique private void cir$send(int row) {
        if (!cir$nav.weekly() || renderedSnapshot != menu.snapshot() || cir$panel == null) return;
        if (cir$claimRevision == renderedSnapshot.revision()) return;
        cir$claimRevision = renderedSnapshot.revision();
        KatheryneNetwork.sendAction(menu.containerId, WeeklyView.ACTION, row, cir$claimRevision,
            cir$panel.view().actionId());
    }

    @Inject(method = "updateButtons", at = @At("TAIL"))
    private void cir$buttons(CallbackInfo ci) {
        if (cir$dailyList()) {
            var quests = menu.commissionView().quests();
            for (int i = 0; i < purchases.size() && scroll + i < quests.size(); i++) {
                Button action = purchases.get(i);
                View quest = quests.get(scroll + i);
                // Keep the native settlement checks, full story rows and item preview on valid submissions.
                if (!action.active && !quest.done()) action.setMessage(DailyRow.unfinished());
                if (!action.active || !quest.pendingSubmission()) action.setTooltip(null);
            }
        }
        int hiddenRow = MythicReveal.INDEX - scroll;
        if (cir$reveal.hidden() && hiddenRow >= 0 && hiddenRow < purchases.size()) {
            Button buy = purchases.get(hiddenRow);
            buy.active = false;
            buy.setTooltip(null);
        }
        if (cir$claim == null) return;
        for (Button button : cir$rows) button.visible = false;
        cir$claim.visible = false;
        if (!cir$nav.weekly() || cir$panel == null) return;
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
        for (int row = 0; row < cir$rows.length; row++) {
            Button button = cir$rows[row];
            boolean submitItems = value.needsSubmission(row);
            button.visible = submitItems || value.done(row) && !value.rewardClaimed(row);
            button.active = button.visible && value.progress(row) >= value.target(row);
            if (button.visible) button.setMessage(WeeklyPanel.text(submitItems ? "submit" : "collect"));
        }
        cir$claim.visible = true;
        cir$claim.active = !value.claimed() && value.points() >= WeeklyView.REQUIRED;
        cir$claim.setMessage(WeeklyPanel.text(value.claimed() ? "claimed" : cir$claim.active ? "claim" : "locked"));
    }

    @Unique private boolean cir$dailyList() {
        return cir$panel != null && !cir$nav.weekly() && cir$source.stores().active().isEmpty() && !submit.visible;
    }

    @Unique private DailyRow cir$dailyRow(View quest) {
        DailyRow row = cir$dailyRows.get(quest);
        if (row == null) {
            row = new DailyRow(quest, title(quest), this::targetName);
            cir$dailyRows.put(quest, row);
        }
        return row;
    }

    // Leave the body hover (including the unabridged story) to Katheryne. The second listSize
    // is the list-tooltip loop, after the claim markers. Inactive buttons still need hover hints.
    @ModifyExpressionValue(method = "render", at = @At(value = "INVOKE", ordinal = 1,
        target = "Lcom/guoche/teyvatdelight/client/katheryne/KatheryneScreen;listSize()I"), require = 1, allow = 1)
    private int cir$dailyTip(int size, GuiGraphics g, int x, int y, float partial) {
        if (!cir$dailyList() || x < leftPos + DailyRow.ACTION_X) return size;
        for (int i = 0; i < purchases.size() && scroll + i < size; i++) {
            Button action = purchases.get(i);
            if (!action.visible || !DailyRow.contains(x - action.getX(), y - action.getY(),
                    action.getWidth(), action.getHeight())) continue;
            if (action.getTooltip() == null) {
                cir$dailyRow(menu.commissionView().quests().get(scroll + i)).render(g, font, x, y);
            }
            break;
        }
        return 0;
    }

    // The native details click area extends into the left side of the submit button.
    @ModifyConstant(method = "mouseClicked", constant = @Constant(intValue = 269), require = 1, allow = 1)
    private int cir$detailsEdge(int edge) {
        return cir$dailyList() ? DailyRow.ACTION_X : edge;
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void cir$render(GuiGraphics graphics, int x, int y, float partial, CallbackInfo ci) {
        if (cir$current() == null || !cir$nav.weekly()) {
            cir$reveal.show(menu.snapshot().stores());
            return;
        }
        cir$gem.hide();
        ci.cancel();
        itemHits.clear();
        updateButtons();
        renderedSnapshot = menu.snapshot();
        super.render(graphics, x, y, partial);
        for (Button button : cir$rows) if (button.visible && button.active) claimMarker(graphics, button);
        claimMarker(graphics, cir$claim);
        cir$panel.tooltip(graphics, font, x, y, leftPos, topPos);
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        cir$nav.tick();
        boolean ticking = minecraft.level != null && minecraft.level.tickRateManager().runsNormally();
        if (ticking) cir$reveal.tick();
        if (!cir$gemVisible()) {
            cir$gem.hide();
        } else if (ticking && cir$gem.tick(menu.snapshot().stores(), ((GemTimerView) (Object) menu).cir$gemSeconds())) {
            KatheryneNetwork.sendAction(menu.containerId, GemTimerView.SEEN, 0, menu.snapshot().revision(), GemTimerView.OFFER);
        }
    }

    @Unique private boolean cir$gemVisible() {
        return scroll == 0 && !cir$nav.weekly() && minecraft.screen == this
            && minecraft.isWindowActive() && minecraft.getOverlay() == null;
    }

    @ModifyReturnValue(method = "storeRows", at = @At("RETURN"))
    private List<StoreRow> cir$maskGear(List<StoreRow> rows) {
        return cir$reveal.rows(rows);
    }

    @Inject(method = "itemTooltip", at = @At("HEAD"), cancellable = true)
    private void cir$hideGearTooltip(GuiGraphics graphics, List<StackAmount> items, int x, int y, int startX,
                                     int rowY, int spacing, CallbackInfoReturnable<Boolean> cir) {
        if (cir$reveal.conceals(items)) cir.setReturnValue(true);
    }

    @Inject(method = "renderLabels", at = @At("TAIL"))
    private void cir$drawReveal(GuiGraphics graphics, int x, int y, CallbackInfo ci) {
        cir$reveal.draw(graphics, font, scroll);
        if (cir$gemVisible()) {
            cir$gem.draw(graphics, font, menu.snapshot().stores(), ((GemTimerView) (Object) menu).cir$gemSeconds(),
                leftPos, topPos);
        } else {
            cir$gem.hide();
        }
    }

    @Inject(method = "renderBg", at = @At("HEAD"), cancellable = true)
    private void cir$background(GuiGraphics graphics, float partial, int x, int y, CallbackInfo ci) {
        if (!cir$nav.weekly()) return;
        ci.cancel();
        WeeklyPanel.background(graphics, leftPos, topPos);
    }

    @Inject(method = "renderLabels", at = @At("HEAD"), cancellable = true)
    private void cir$labels(GuiGraphics graphics, int x, int y, CallbackInfo ci) {
        if (!cir$nav.weekly()) return;
        ci.cancel();
        cir$panel.draw(graphics, font, title, itemHits, leftPos, topPos);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void cir$click(double x, double y, int button, CallbackInfoReturnable<Boolean> cir) {
        if (cir$nav.weekly()) cir.setReturnValue(super.mouseClicked(x, y, button));
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void cir$scroll(double x, double y, double sx, double sy, CallbackInfoReturnable<Boolean> cir) {
        if (cir$nav.weekly()) cir.setReturnValue(true);
    }

    @ModifyExpressionValue(method = "renderLabels", at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneSnapshot$StoreView;seconds()I"),
        require = 1, allow = 1)
    private int cir$liveShopSeconds(int snapshot) {
        if (snapshot < 0 || !"daily_shop".equals(menu.snapshot().stores().active())) return snapshot;
        int seconds = menu.getShopSecondsUntilRefresh();
        return seconds > 0 && seconds <= 1200 ? seconds : snapshot;
    }
}
