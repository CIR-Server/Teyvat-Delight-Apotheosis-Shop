package cir.dailyshop.mixin;

import cir.dailyshop.DailyRefreshView;
import cir.dailyshop.GemTimerView;
import cir.dailyshop.RegionalShop;
import cir.dailyshop.ShopLockView;
import cir.dailyshop.WeeklyView;
import cir.dailyshop.client.DailyRefreshButton;
import cir.dailyshop.client.DailyRow;
import cir.dailyshop.client.GuildDialog;
import cir.dailyshop.client.GuildSkin;
import cir.dailyshop.client.MythicReveal;
import cir.dailyshop.client.PerfectGemBadge;
import cir.dailyshop.client.ShopLockButton;
import cir.dailyshop.client.ShopLockDialog;
import cir.dailyshop.client.ShopNavigation;
import cir.dailyshop.client.ShopTransition;
import net.minecraft.Util;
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
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import org.lwjgl.glfw.GLFW;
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
    @Shadow private String selected;
    @Shadow private boolean draggingScroll;
    @Shadow private void action(int kind, int index, String key) { throw new AssertionError(); }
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

    // Katheryne normally draws and handles the daily bonus on every tab. Leave the
    // balance icons and item hit map intact, but reserve the store header for its title.
    @Unique private boolean cir$storeHeader() {
        return cir$guild && cir$shopPage;
    }

    @WrapOperation(method = "renderLabels", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;fill(IIIII)V"),
        slice = @Slice(to = @At(value = "INVOKE",
            target = "Lcom/guoche/teyvatdelight/client/katheryne/KatheryneScreen;bonusCapacity()I")),
        require = 2, allow = 2)
    private void cir$meter(GuiGraphics g, int x, int y, int right, int bottom, int color, Operation<Void> fill) {
        if (!cir$guild) fill.call(g, x, y, right, bottom, color);
        else if (!cir$shopPage && color != 0xff344143) GuildSkin.progress(g, x, 44, right - x, view().claimable() > 0);
    }

    @WrapOperation(method = "renderLabels", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;drawCenteredString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;III)V"),
        require = 1, allow = 1)
    private void cir$header(GuiGraphics g, Font font, Component label, int x, int y, int color, Operation<Void> draw) {
        if (!cir$storeHeader()) {
            draw.call(g, font, label, x, y, color);
            return;
        }
        var stores = cir$source.stores();
        for (var header : stores.headers()) {
            if (!header.id().equals(stores.active())) continue;
            var name = Component.translatable(header.title());
            g.drawCenteredString(font, font.plainSubstrByWidth(name.getString(), 120), 144, y, GuildSkin.GOLD);
            break;
        }
    }

    @ModifyExpressionValue(method = {"renderLabels", "mouseClicked"}, at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/CommissionBook$Snapshot;bonus()Ljava/util/List;"),
        require = 7, allow = 7)
    private List<?> cir$bonusItems(List<?> rewards) {
        return cir$storeHeader() ? List.of() : rewards;
    }

    @Inject(method = "inside", at = @At("HEAD"), cancellable = true)
    private void cir$bonusHover(int x, int y, int left, int top, int right, int bottom, CallbackInfoReturnable<Boolean> cir) {
        // Exclude the native meter tooltip and reward carousel from hover and scrolling.
        if (top == 5 && (left == 83 || left == 132) && cir$storeHeader()) cir.setReturnValue(false);
    }

    @Unique private boolean cir$fourDaily() {
        var board = view();
        return board.limit() == 4 && board.every() == 4 && board.total() == 4;
    }

    @Unique private final ShopNavigation cir$nav = new ShopNavigation();
    @Unique private boolean cir$guild;
    @Unique private boolean cir$greeted;
    @Unique private boolean cir$dialog;
    @Unique private boolean cir$shopPage;
    @Unique private long cir$claimRevision = -1;
    @Unique private WeeklyPanel cir$panel;
    @Unique private final Map<View, DailyRow> cir$dailyRows = new IdentityHashMap<>();
    @Unique private final List<DailyRefreshButton> cir$refreshButtons = new ArrayList<>();
    @Unique private final List<ShopLockButton> cir$lockButtons = new ArrayList<>();
    @Unique private Set<String> cir$shopLocks;
    @Unique private Map<String, Long> cir$deadlines = Map.of();
    @Unique private long cir$lockClock;
    @Unique private long cir$lockRevision = -1;
    @Unique private DailyRefreshView cir$refresh;
    @Unique private long cir$refreshRevision = -1;
    @Unique private KatheryneSnapshot cir$source;
    @Unique private Button[] cir$rows;
    @Unique private DailyRefreshButton cir$specialtyRefresh;
    @Unique private Button cir$claim;
    @Unique private final MythicReveal cir$reveal = new MythicReveal();
    @Unique private final PerfectGemBadge cir$gem = new PerfectGemBadge();
    @Unique private final ShopTransition cir$turn = new ShopTransition();
    @Unique private Long cir$period;
    @Unique private boolean cir$closingSale;

    private WeeklyScreenMixin(KatheryneMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
    }

    @Unique private WeeklyPanel cir$current() {
        if (cir$source != menu.snapshot()) {
            cir$source = menu.snapshot();
            cir$dailyRows.clear();
            var value = WeeklyView.read(cir$source.commissions());
            cir$panel = value == null ? null : new WeeklyPanel(value);
            cir$guild = value != null && value.cirGuild() != null;
            cir$refresh = value == null ? null : value.cirDailyRefresh();
            cir$shopLocks = value == null ? null : value.cirShopLocks();
            cir$deadlines = value == null || value.cirLockDeadlines() == null ? Map.of() : value.cirLockDeadlines();
            if (!cir$deadlines.isEmpty()) cir$lockClock = value.cirLockTime() - Util.getMillis();
            cir$period = value == null ? null : value.cirShopCycle();
            cir$closingSale = value != null && value.cirClosingSale();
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

    // An empty menu is installed before the first server snapshot. Keep the native screen
    // underneath the dialogue so the player retains the original, server-validated container.
    @Unique private boolean cir$hidden() {
        if (cir$dialog || !cir$greeted && (menu.snapshot().revision() == 0 || cir$guild)) return true;
        return cir$guild && (cir$nav.destination() != null || cir$wrongPage());
    }

    @Unique private boolean cir$wrongPage() {
        return !cir$nav.weekly() && cir$shopPage == menu.snapshot().stores().active().isEmpty();
    }

    @Unique private boolean cir$blockInput() {
        return cir$hidden() || cir$guild && renderedSnapshot != menu.snapshot();
    }

    @Unique private void cir$showDialog(boolean greeting) {
        if (minecraft.screen != this || minecraft.player == null || minecraft.player.containerMenu != menu) return;
        cir$dialog = cir$greeted = true;
        cir$nav.leavePage();
        cir$turn.clear();
        cir$gem.hide();
        cir$reveal.show(null);
        itemHits.clear();
        setFocused(null);
        setDragging(false);
        draggingScroll = false;
        renderedSnapshot = null;
        minecraft.pushGuiLayer(greeting ? new GuildDialog(menu, this::cir$openPage)
            : new GuildDialog(menu, this::cir$openPage, false));
    }

    @Unique private void cir$openPage(String key) {
        // The dialogue pops itself first. A stale callback must never act on another menu.
        if (minecraft.screen != this || minecraft.player == null || minecraft.player.containerMenu != menu) return;
        cir$dialog = false;
        cir$current();
        if (!cir$guild) return;
        cir$shopPage = !key.isEmpty() && !WeeklyView.TAB.equals(key);
        if (cir$shopPage && !cir$available(key)) {
            cir$showDialog(false);
            return;
        }
        selected = "";
        scroll = tabOffset = 0;
        if (cir$shopPage) {
            var stores = cir$source.stores().headers();
            for (int i = 3; i < stores.size(); i++) {
                if (key.equals(stores.get(i).id())) tabOffset = i - 2;
            }
        }
        action(6, 0, key);
    }

    @Override
    public boolean keyPressed(int code, int scan, int modifiers) {
        cir$current();
        if (code == GLFW.GLFW_KEY_ESCAPE && cir$guild && cir$greeted) {
            cir$showDialog(false);
            return true;
        }
        // Keep Escape and the inventory binding available even while waiting for a packet.
        if (cir$blockInput() && code != GLFW.GLFW_KEY_ESCAPE && !minecraft.options.keyInventory.matches(code, scan)) return true;
        return super.keyPressed(code, scan, modifiers);
    }

    @ModifyReturnValue(method = "tabHeaders", at = @At("RETURN"))
    private List<StoreHeader> cir$tab(List<StoreHeader> original) {
        if (cir$current() == null) return original;
        if (cir$guild && cir$shopPage) return cir$source.stores().headers();
        var weekly = new StoreHeader(WeeklyView.TAB, "gui.cir_daily_shop.weekly.tab");
        if (cir$guild) return List.of(original.getFirst(), weekly);
        var headers = new ArrayList<>(original);
        headers.add(1, weekly);
        return headers;
    }

    @Inject(method = "action", at = @At("HEAD"), cancellable = true)
    private void cir$select(int kind, int index, String key, CallbackInfo ci) {
        if (cir$guild && kind != 6 && (cir$hidden() || cir$nav.weekly() || cir$shopPage != (kind == 5))) {
            ci.cancel();
            return;
        }
        if (kind == 5 && (cir$turn.hidden(index) || cir$regionalHeader(index) || index == MythicReveal.INDEX && cir$reveal.hidden())) {
            ci.cancel();
            return;
        }
        if (kind != 6) return;
        cir$gem.hide();
        if (cir$current() == null) return;
        ci.cancel();
        if (cir$guild && cir$shopPage != (!key.isEmpty() && !WeeklyView.TAB.equals(key))) return;
        if (cir$guild) renderedSnapshot = null;
        if (WeeklyView.TAB.equals(key)) {
            cir$nav.openWeekly();
            cir$reveal.show(null);
        } else {
            if (!cir$available(key)) return;
            cir$navigate(cir$nav.select(key, cir$source.stores().active(), cir$source.revision()));
            if (!cir$nav.weekly()) cir$updateReveal();
        }
        itemHits.clear();
        updateButtons();
    }

    @Unique private void cir$updateShop() {
        cir$turn.update(cir$source.stores(), cir$period, cir$closingSale, cir$shopLocks, scroll, Util.getMillis());
        cir$updateReveal();
    }

    @Unique private void cir$updateReveal() {
        // A retained item must never turn back into a mystery purchase.
        boolean pinned = cir$shopLocks != null && cir$shopLocks.contains("cir_mythic_gear");
        cir$reveal.show(pinned || cir$turn.active() ? null : cir$source.stores());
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

    // The 1.2.1 store shares its widget list with the five-row commission screen.
    // Reserve a full extra row above the two feedback lines, keeping the native margins.
    @Unique private static final int cir$baseHeight = 210;
    @Unique private static final int cir$rowStep = 24;

    @Unique private int cir$pageHeight() {
        boolean shop = cir$guild ? cir$shopPage : !menu.snapshot().stores().active().isEmpty();
        int expanded = cir$baseHeight + cir$rowStep;
        return shop && !cir$nav.weekly() && height >= expanded ? expanded : cir$baseHeight;
    }

    @Inject(method = "init", at = @At("HEAD"))
    private void cir$sizePage(CallbackInfo ci) {
        // AbstractContainerScreen.init will center the new height before creating buttons.
        imageHeight = cir$pageHeight();
        draggingScroll = false;
        // Native init calls updateButtons before our TAIL injection recreates these widgets.
        cir$refreshButtons.clear();
        cir$lockButtons.clear();
        cir$claim = null;
    }

    @Unique private int cir$visibleRows(int rows) {
        return imageHeight == cir$baseHeight + cir$rowStep ? rows + 1 : rows;
    }

    // Native purchase buttons, scroll clamp, dividers, scrollbar thumb and drag range.
    @ModifyConstant(method = {"init", "updateButtons", "renderBg", "mouseClicked", "setScroll"},
        constant = @Constant(intValue = 5), require = 8, allow = 8)
    private int cir$listRows(int rows) {
        return cir$visibleRows(rows);
    }

    // Only the last five in each method limits store rows. Earlier fives belong
    // to the bonus carousel, header coordinates or the commission list.
    @ModifyConstant(method = "renderLabels", constant = @Constant(intValue = 5, ordinal = 5), require = 1, allow = 1)
    private int cir$storeLabelRows(int rows) {
        return cir$visibleRows(rows);
    }

    @ModifyConstant(method = "render", constant = @Constant(intValue = 5, ordinal = 4), require = 1, allow = 1)
    private int cir$storeTooltipRows(int rows) {
        return cir$visibleRows(rows);
    }

    @ModifyConstant(method = "mouseScrolled", constant = @Constant(intValue = 5, ordinal = 1), require = 1, allow = 1)
    private int cir$storeWheelRows(int rows) {
        return cir$visibleRows(rows);
    }

    // Track length, track bottom, and the bottom of the clickable store entries.
    @ModifyConstant(method = {"renderBg", "mouseClicked"}, constant = {
        @Constant(intValue = 119), @Constant(intValue = 170), @Constant(intValue = 171, ordinal = 0)
    }, require = 4, allow = 4)
    private int cir$storeBounds(int original) {
        return original + (imageHeight - cir$baseHeight);
    }

    @ModifyConstant(method = "setScroll", constant = @Constant(doubleValue = 119.0), require = 1, allow = 1)
    private double cir$storeDragLength(double original) {
        return original + (imageHeight - cir$baseHeight);
    }

    // Feedback drawing and its hover area must move together with the refresh timer.
    @ModifyConstant(method = {"render", "renderLabels"}, constant = {
        @Constant(intValue = 173), @Constant(intValue = 196, ordinal = 1)
    }, require = 3, allow = 3)
    private int cir$storeFooter(int original) {
        return original + (imageHeight - cir$baseHeight);
    }

    // Let Katheryne create the extra button with her own click handler and locked-store checks.
    @ModifyConstant(method = "init", constant = @Constant(intValue = 3), require = 1, allow = 1)
    private int cir$createTabs(int count) {
        return count + 1;
    }

    @Unique private boolean cir$fourTabs() {
        return !cir$guild && cir$panel != null && menu.snapshot().stores().headers().size() == 2;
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
        if (cir$guild) {
            int count = cir$shopPage ? cir$source.stores().headers().size() : 2;
            if (count <= 2) {
                button.setX(leftPos + 8 + slot * 154);
                button.setWidth(count == 1 ? 304 : 150);
            } else if (slot == 3) {
                button.visible = false; // Native arrows advance a three-tab window.
            }
            return;
        }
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
        for (int i = 0; i < purchases.size(); i++) {
            int row = i;
            cir$refreshButtons.add(addRenderableWidget(new DailyRefreshButton(purchases.get(i), b -> cir$refreshDaily(row))));
            cir$lockButtons.add(addRenderableWidget(new ShopLockButton(b -> cir$askLock(row))));
        }
        cir$rows = new Button[WeeklyView.ROWS];
        for (int i = 0; i < cir$rows.length; i++) cir$rows[i] = cir$button(i);
        cir$specialtyRefresh = addRenderableWidget(new DailyRefreshButton(cir$rows[WeeklyView.SPECIALTY],
            b -> cir$send(WeeklyView.REROLL_SPECIALTY)));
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
        if (row == WeeklyView.REROLL_SPECIALTY && !cir$panel.view().canRerollSpecialty()) return;
        cir$claimRevision = renderedSnapshot.revision();
        KatheryneNetwork.sendAction(menu.containerId, WeeklyView.ACTION, row, cir$claimRevision,
            cir$panel.view().actionId());
    }

    @Unique private void cir$refreshDaily(int row) {
        if (!cir$dailyList() || cir$refresh == null || renderedSnapshot != menu.snapshot()
                || cir$refreshRevision == renderedSnapshot.revision()) return;
        var quests = view().quests();
        if (scroll + row >= quests.size()) return;
        View quest = quests.get(scroll + row);
        // Scrolling can change the row index between the last render and this click.
        if (!cir$refreshButtons.get(row).canRefresh(quest)) return;
        cir$refreshRevision = renderedSnapshot.revision();
        KatheryneNetwork.sendAction(menu.containerId, DailyRefreshView.ACTION, 0, renderedSnapshot.revision(), quest.id());
    }

    @Unique private boolean cir$dailyShop() {
        return cir$shopLocks != null && !cir$nav.weekly() && "daily_shop".equals(cir$source.stores().active());
    }

    @Unique private void cir$askLock(int row) {
        if (!cir$dailyShop() || cir$turn.hidden(scroll + row)
                || renderedSnapshot != menu.snapshot() || cir$source != renderedSnapshot
                || cir$lockRevision == renderedSnapshot.revision()) return;
        int index = scroll + row;
        var offers = renderedSnapshot.stores().rows();
        if (index >= offers.size() || index == MythicReveal.INDEX && cir$reveal.hidden()) return;
        var offer = offers.get(index);
        // A wheel or scrollbar input can change the offset before the next render.
        if (!cir$lockButtons.get(row).canLock(offer)) return;
        itemHits.clear();
        boolean renew = cir$lockButtons.get(row).renewal();
        minecraft.pushGuiLayer(new ShopLockDialog(menu, index, offer, renew, revision -> {
            cir$lockRevision = revision;
            KatheryneNetwork.sendAction(menu.containerId, renew ? ShopLockView.RENEW : ShopLockView.ACTION, index, revision, offer.id());
        }));
    }

    @Inject(method = "updateButtons", at = @At("TAIL"))
    private void cir$buttons(CallbackInfo ci) {
        for (var button : cir$refreshButtons) button.visible = button.active = false;
        for (var button : cir$lockButtons) button.visible = button.active = false;
        if (cir$turn.active()) {
            for (int i = 0; i < purchases.size(); i++) {
                if (cir$turn.hidden(scroll + i)) {
                    var button = purchases.get(i);
                    button.visible = button.active = false;
                    button.setTooltip(null);
                }
            }
        }
        if (cir$dailyShop()) {
            var offers = cir$source.stores().rows();
            long now = Util.getMillis() + cir$lockClock;
            for (int i = 0; i < cir$lockButtons.size() && scroll + i < offers.size(); i++) {
                if (scroll + i == MythicReveal.INDEX && cir$reveal.hidden()) continue;
                StoreRow offer = offers.get(scroll + i);
                cir$lockButtons.get(i).bind(purchases.get(i), offer, cir$shopLocks.contains(offer.id()),
                    cir$lockRevision == cir$source.revision(), cir$deadlines.getOrDefault(offer.id(), 0L) - now);
            }
        }
        if (cir$dailyList()) {
            var quests = menu.commissionView().quests();
            for (int i = 0; i < purchases.size() && scroll + i < quests.size(); i++) {
                Button action = purchases.get(i);
                View quest = quests.get(scroll + i);
                // Keep the native settlement checks, full story rows and item preview on valid submissions.
                if (cir$refresh != null && i < cir$refreshButtons.size() && action.visible) {
                    cir$refreshButtons.get(i).bind(action, quest, cir$refresh, cir$refreshRevision == cir$source.revision());
                } else if (!action.active && !quest.done()) {
                    action.setMessage(DailyRow.unfinished());
                }
                if (!action.active || !quest.pendingSubmission()) action.setTooltip(null);
            }
        }
        if ("shop".equals(menu.snapshot().stores().active())) {
            for (int i = 0; i < purchases.size(); i++) {
                if (!cir$regionalHeader(scroll + i)) continue;
                Button buy = purchases.get(i);
                buy.visible = buy.active = false;
                buy.setTooltip(null);
            }
        }
        int hiddenRow = MythicReveal.INDEX - scroll;
        if (cir$reveal.hidden() && hiddenRow >= 0 && hiddenRow < purchases.size()) {
            Button buy = purchases.get(hiddenRow);
            buy.active = false;
            buy.setTooltip(null);
        }
        if (cir$guild) {
            for (var tab : tabs) if (!tab.visible) tab.active = false;
        }
        if (cir$claim == null) return;
        for (Button button : cir$rows) button.visible = false;
        cir$specialtyRefresh.visible = cir$specialtyRefresh.active = false;
        cir$claim.visible = false;
        if (!cir$nav.weekly() || cir$panel == null) return;
        submit.visible = pageLeft.visible = pageRight.visible = false;
        for (Button b : purchases) b.visible = false;
        // On older servers the weekly panel shares its tabs with stores.
        for (int i = 0; i < tabs.size(); i++) {
            Button b = tabs.get(i);
            if (!b.visible) continue;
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
        cir$specialtyRefresh.bindSpecialty(cir$rows[WeeklyView.SPECIALTY], value,
            cir$claimRevision == cir$source.revision());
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

    // Both refresh and submit stay in the original action column, outside the details click area.
    @ModifyConstant(method = "mouseClicked", constant = @Constant(intValue = 269), require = 1, allow = 1)
    private int cir$detailsEdge(int edge) {
        return cir$dailyList() ? DailyRow.ACTION_X : edge;
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void cir$render(GuiGraphics graphics, int x, int y, float partial, CallbackInfo ci) {
        cir$current();
        if (cir$hidden()) {
            ci.cancel(); // NeoForge also renders every screen below a pushed layer.
            itemHits.clear();
            renderedSnapshot = null;
            String destination = cir$nav.destination();
            if (!cir$dialog && destination != null && minecraft.screen == this) {
                // Keep painting the last acknowledged shop while the other tab is in flight.
                // Do not mark it as actionable: input, stale revisions and item hits stay blocked.
                int previous = cir$turn.pendingOffset(cir$source.stores().active());
                if (cir$shopPage && previous >= 0) {
                    int requestedScroll = scroll;
                    try {
                        scroll = previous;
                        // Inventory updates can replace the old tab's row list while the
                        // destination is in flight. Rebind both masks before painting it.
                        cir$updateShop();
                        updateButtons();
                        super.render(graphics, x, y, partial);
                    } finally {
                        scroll = requestedScroll;
                        itemHits.clear();
                    }
                    return;
                }
                String translation = "gui.teyvatdelight.katheryne.quest";
                for (var store : cir$source.stores().headers()) {
                    if (destination.equals(store.id())) translation = store.title();
                }
                var page = Component.translatable(translation).append(CommonComponents.ELLIPSIS);
                graphics.drawCenteredString(font, page, width / 2, height / 2 - 4, GuildSkin.TEXT);
            }
            return;
        }
        // Recreate the matching native purchase and lock buttons only on a layout change.
        if (imageHeight != cir$pageHeight()) rebuildWidgets();
        if (!cir$nav.weekly()) {
            if (cir$storeHeader()) cir$updateShop();
            else {
                cir$turn.clear();
                cir$updateReveal();
            }
            return;
        }
        cir$turn.clear();
        cir$gem.hide();
        ci.cancel();
        itemHits.clear();
        updateButtons();
        renderedSnapshot = menu.snapshot();
        super.render(graphics, x, y, partial);
        for (Button button : cir$rows) if (button.visible && button.active) claimMarker(graphics, button);
        claimMarker(graphics, cir$claim);
        // The refresh arrow owns its tooltip, even while disabled.
        if (!cir$specialtyRefresh.visible || !cir$specialtyRefresh.isHovered()) {
            cir$panel.tooltip(graphics, font, x, y, leftPos, topPos);
        }
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        cir$current();
        cir$nav.tick();
        if (cir$guild && !cir$dialog && (!cir$greeted || cir$nav.destination() == null && cir$wrongPage())) {
            // On timeout or if a shop closes server-side, return to dialogue rather than
            // showing the other page's actions beneath the requested tabs.
            cir$showDialog(!cir$greeted);
            return;
        }
        if (cir$hidden()) return;
        boolean ticking = minecraft.level != null && minecraft.level.tickRateManager().runsNormally();
        if (ticking) cir$reveal.tick();
        if (!cir$gemVisible()) {
            cir$gem.hide();
        } else if (ticking && cir$gem.tick(menu.snapshot().stores(), ((GemTimerView) (Object) menu).cir$gemSeconds())) {
            KatheryneNetwork.sendAction(menu.containerId, GemTimerView.SEEN, 0, menu.snapshot().revision(), GemTimerView.OFFER);
        }
    }

    @Unique private boolean cir$gemVisible() {
        return scroll == 0 && !cir$turn.hidden(0) && !cir$nav.weekly() && minecraft.screen == this
            && minecraft.isWindowActive() && minecraft.getOverlay() == null;
    }

    @Unique private boolean cir$regionalHeader(int index) {
        var store = menu.snapshot().stores();
        if (!"shop".equals(store.active()) || index < 0 || index >= store.rows().size()) return false;
        StoreRow row = store.rows().get(index);
        return RegionalShop.HEADER.equals(row.id()) && RegionalShop.TITLE.equals(row.name());
    }

    // Non-gacha rows need an output on the wire. Strip the placeholder only for rendering and
    // hover, keeping the same scroll positions and purchase indices on the client and server.
    @ModifyReturnValue(method = {"outputs", "prices"}, at = @At("RETURN"), require = 2, allow = 2)
    private List<StackAmount> cir$hideHeaderItems(List<StackAmount> items, int index) {
        return cir$regionalHeader(index) ? List.of() : items;
    }

    @WrapOperation(method = "renderLabels", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I"),
        slice = @Slice(from = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneSnapshot$StoreRow;name()Ljava/lang/String;"),
            to = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneSnapshot$StoreRow;remaining()I")),
        require = 1, allow = 1)
    private int cir$regionalTitle(GuiGraphics g, Font font, String name, int x, int y, int color, boolean shadow,
                                  Operation<Integer> draw) {
        int index = scroll + (y - 51) / 24;
        if (cir$turn.hidden(index)) return 0;
        if (!cir$regionalHeader(index)) return draw.call(g, font, name, x, y, color, shadow);
        Component label = Component.translatable(RegionalShop.TITLE);
        int middle = y + 9;
        int width = font.width(label);
        int left = 160 - width / 2;
        g.fill(10, y, 309, y + 20, 0xff454545);
        g.fill(18, middle, left - 8, middle + 1, 0xff8b8b8b);
        g.fill(left + width + 8, middle, 301, middle + 1, 0xff8b8b8b);
        return g.drawString(font, label, left, middle - font.lineHeight / 2, 0xFFFFD57D, false);
    }

    @WrapOperation(method = "renderLabels", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/client/gui/GuiGraphics;drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/network/chat/Component;IIIZ)I"),
        slice = @Slice(from = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneSnapshot$StoreRow;remaining()I"),
            to = @At(value = "INVOKE", target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneSnapshot$StoreView;seconds()I")),
        require = 1, allow = 1)
    private int cir$regionalStock(GuiGraphics g, Font font, Component stock, int x, int y, int color, boolean shadow,
                                  Operation<Integer> draw) {
        int index = scroll + (y - 51) / 24;
        return cir$turn.hidden(index) || cir$regionalHeader(index) ? 0 : draw.call(g, font, stock, x, y, color, shadow);
    }

    @ModifyReturnValue(method = "storeRows", at = @At("RETURN"))
    private List<StoreRow> cir$maskGear(List<StoreRow> rows) {
        return cir$turn.active() ? cir$turn.rows(rows) : cir$reveal.rows(rows);
    }

    @Inject(method = "itemTooltip", at = @At("HEAD"), cancellable = true)
    private void cir$hideGearTooltip(GuiGraphics graphics, List<StackAmount> items, int x, int y, int startX,
                                     int rowY, int spacing, CallbackInfoReturnable<Boolean> cir) {
        if (items.isEmpty() || cir$reveal.conceals(items)) cir.setReturnValue(true);
    }

    @Inject(method = "renderLabels", at = @At("TAIL"))
    private void cir$drawReveal(GuiGraphics graphics, int x, int y, CallbackInfo ci) {
        if (cir$turn.active()) cir$turn.draw(graphics, scroll, purchases.size(), Util.getMillis());
        else cir$reveal.draw(graphics, font, scroll);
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
        if (cir$blockInput()) cir.setReturnValue(true);
        else if (cir$nav.weekly()) cir.setReturnValue(super.mouseClicked(x, y, button));
    }

    @Inject(method = "mouseScrolled", at = @At("HEAD"), cancellable = true)
    private void cir$scroll(double x, double y, double sx, double sy, CallbackInfoReturnable<Boolean> cir) {
        if (cir$blockInput() || cir$nav.weekly()) cir.setReturnValue(true);
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void cir$drag(double x, double y, int button, double dx, double dy, CallbackInfoReturnable<Boolean> cir) {
        if (cir$blockInput() || cir$nav.weekly()) cir.setReturnValue(true);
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
