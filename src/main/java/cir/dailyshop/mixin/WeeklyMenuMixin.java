package cir.dailyshop.mixin;

import cir.dailyshop.ActiveInput;
import cir.dailyshop.DailyRefresh;
import cir.dailyshop.DailyRefreshView;
import cir.dailyshop.DailyShopClock;
import cir.dailyshop.Expeditions;
import cir.dailyshop.GuildView;
import cir.dailyshop.GuildScout;
import cir.dailyshop.ScoutTracking;
import java.util.UUID;
import cir.dailyshop.GemTimerView;
import cir.dailyshop.PerfectGemStock;
import cir.dailyshop.RewardFrames;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneRules;
import cir.dailyshop.ShopLockView;
import cir.dailyshop.WeeklyTasks;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot;
import java.util.Map;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import cir.dailyshop.WeeklyView;
import com.google.gson.Gson;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KatheryneMenu.class, remap = false)
abstract class WeeklyMenuMixin implements GemTimerView, ScoutTracking.Menu, DailyShopClock.Checkout {
    @Shadow @Final private ServerPlayer serverPlayer;
    @Shadow @Final private KatheryneEntity katheryne;
    @Shadow private long frame;
    @Shadow private long lastRules;
    @Shadow private long lastShopCycle;
    @Shadow private long lastQuestCycle;
    @Unique private final RewardFrames cir$rewards = new RewardFrames();
    @Unique private Map<String, Object> cir$previewEntries = Map.of();
    @Unique private long cir$shopFrame;
    @Unique private long cir$lockTime, cir$nextUnlock;
    @Shadow private String feedback;
    @Unique private DailyRefreshView cir$refreshView;
    @Shadow private String activeStore;
    @Unique private DailyShopClock.StoreTimer cir$timer;
    @Unique private long cir$lockedSince = -1;
    @Unique private PerfectGemStock cir$stock;
    @Unique private String cir$shownStore = "";
    @Unique private Object cir$shownStock;
    @Unique private boolean cir$closing;
    @Unique private int cir$closingTick;
    @Unique private int cir$lastSaleTick = -1;
    @Unique private ShopDefinitions.Shop cir$checkout;

    @Override public int cir$gemSeconds() {
        return cir$timer == null ? 0 : cir$timer.gemSeconds();
    }

    @Unique private PerfectGemStock cir$book() {
        if (cir$stock == null) cir$stock = (PerfectGemStock) (Object) KatheryneData.get(serverPlayer.server).stores;
        return cir$stock;
    }


    @ModifyArg(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/server/level/ServerPlayer;Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneEntity;)V", at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneMenu;addDataSlots(Lnet/minecraft/world/inventory/ContainerData;)V"),
        index = 0, require = 1, allow = 1)
    private ContainerData cir$storeTimer(ContainerData timer) {
        cir$timer = new DailyShopClock.StoreTimer(timer, serverPlayer == null ? null : serverPlayer.server,
            () -> activeStore, () -> "daily_shop".equals(activeStore) ? cir$book().cir$gemSeconds(serverPlayer) : 0);
        return cir$timer;
    }

    @Shadow protected abstract List<ItemStack> inventorySnapshot();
    @Shadow protected abstract void syncInventory(ServerPlayer player, List<ItemStack> before);
    @Unique private GuildView cir$guild;
    @Unique private WeeklyView cir$last;
    @Unique private String cir$notice = "";

    @Override public boolean cir$scouted(ServerPlayer player, UUID id, boolean existingMark) {
        return serverPlayer == player && player.containerMenu == (Object) this && katheryne != null
            && player.level() == katheryne.level() && player.containerMenu.stillValid(player)
            // Only the server's existing marker may be upgraded from a different results page.
            && cir$guild != null && (existingMark || cir$guild.report().rows().stream().anyMatch(t -> t.id().equals(id)));
    }

    @Override public boolean cir$payTracking(ServerPlayer player) {
        var menu = (KatheryneMenu) (Object) this;
        if (player != serverPlayer || player.containerMenu != menu || menu.getMoraBalance() < ScoutTracking.COST) {
            return false;
        }
        // Match ShopBook.buy: prepare the entire payment across the player's slots
        // (including offhand) before mutating any stack, then sync only changed slots.
        var inventory = player.getInventory();
        var mora = GuildView.item("mora");
        if (mora == net.minecraft.world.item.Items.AIR) return false;
        int[] costs = new int[inventory.getContainerSize()];
        int remaining = ScoutTracking.COST;
        for (int i = 0; i < costs.length && remaining > 0; i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.is(mora)) {
                costs[i] = Math.min(remaining, stack.getCount());
                remaining -= costs[i];
            }
        }
        if (remaining != 0) return false;
        var before = inventorySnapshot();
        for (int i = 0; i < costs.length; i++) {
            if (costs[i] > 0) inventory.getItem(i).shrink(costs[i]);
        }
        inventory.setChanged();
        syncInventory(player, before);
        return true;
    }

    // Only resample the server clock on a real packet. commissions() is also compared
    // outside send() to detect changes, so a moving sample there would force extra sends.
    @Inject(method = "send", at = @At("HEAD"))
    private void cir$sampleClock(CallbackInfo ci) {
        cir$lockTime = System.currentTimeMillis();
    }

    // commissions() also runs during dirty checks. Only bind eligibility to frames actually sent.
    @Inject(method = "send", at = @At("RETURN"), require = 1, allow = 1)
    private void cir$rememberRewards(CallbackInfo ci) {
        var menu = (KatheryneMenu) (Object) this;
        cir$rewards.sent(frame, lastRules, lastQuestCycle,
            activeStore.isEmpty() ? menu.commissionView() : null, cir$last);
    }

    // The parent checks the sender and menu before this read, then resolves the quest by UUID
    // and performs its normal one-time settlement. Never change the menu's actual frame.
    @ModifyExpressionValue(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;IIJLjava/lang/String;)V",
        at = @At(value = "FIELD", target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneMenu;frame:J"),
        require = 1, allow = 1)
    private long cir$dailyClaimFrame(long current, ServerPlayer player, int kind, int index, long revision, String key) {
        if (revision >= current || (kind != RewardFrames.DAILY_ROW && kind != RewardFrames.DAILY_BONUS)
                || !activeStore.isEmpty() || !CommissionConfig.runtimeValid || player.isSpectator()
                || !player.isAlive() || lastRules != CommissionConfig.revision()) return current;
        int reset = KatheryneRules.questRefreshTime();
        long cycle = KatheryneRules.cycle(player.server, reset == 0 ? 22000 : reset);
        var state = KatheryneData.get(player.server).commissions.conditionState(player);
        if (state == null || !cir$rewards.daily(revision, current, lastRules, cycle, state.revision, kind, key))
            return current;
        ActiveInput.mark(player);
        return revision;
    }

    // Keep the parent's existing per-viewer packet, revision checks and inventory sync.
    @WrapOperation(method = "commissions", at = @At(value = "INVOKE",
        target = "Lcom/google/gson/Gson;toJson(Ljava/lang/Object;)Ljava/lang/String;"))
    private String cir$attach(Gson gson, Object commissions, Operation<String> original) {
        if (serverPlayer == null) return original.call(gson, commissions);
        cir$last = WeeklyTasks.view(serverPlayer);
        cir$refreshView = DailyRefresh.view(serverPlayer);
        long now = System.currentTimeMillis();
        var deadlines = ShopLockView.DAILY.equals(activeStore)
            ? ShopLockView.deadlines(cir$book().cir$dailyEntries(serverPlayer), now) : Map.<String, Long>of();
        cir$nextUnlock = 0L;
        for (long end : deadlines.values())
            if (cir$nextUnlock == 0L || end < cir$nextUnlock) cir$nextUnlock = end;
        if (cir$guild == null || now >= cir$guild.nextReset()) {
            cir$guild = Expeditions.get(serverPlayer).apply(serverPlayer, now, 0, "", cir$guild);
        }
        // lastShopCycle describes the stock in the packet, even if a commission-only
        // patch happens to be sent before the new day's full shop snapshot.
        Long period = activeStore.isEmpty() ? null : lastShopCycle;
        return cir$last.attach(gson, commissions, cir$notice, cir$refreshView, deadlines.keySet(), cir$guild,
            period, period != null && cir$lastSaleTick == serverPlayer.server.getTickCount(), deadlines, cir$lockTime);
    }

    // Do not let the automatic broadcast beat a purchase queued for the same server tick.
    // The ticket belongs to this menu and the exact stock instance that was shown.
    @Unique private boolean cir$closingNow(long current) {
        if (serverPlayer == null || serverPlayer.containerMenu != (Object) this || cir$shownStock == null
                || !activeStore.equals(cir$shownStore) || lastShopCycle == Long.MIN_VALUE
                || current <= lastShopCycle || lastRules != CommissionConfig.revision()
                || cir$book().cir$stockIdentity(serverPlayer, activeStore) != cir$shownStock) return false;
        int tick = serverPlayer.server.getTickCount();
        if (!cir$closing) {
            cir$closing = true;
            cir$closingTick = tick;
        }
        return tick == cir$closingTick;
    }

    @Inject(method = "broadcastChanges", at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/KatheryneMenu;sendSnapshot()V"), cancellable = true)
    private void cir$finishTick(CallbackInfo ci) {
        var shop = ShopDefinitions.get(activeStore);
        if (shop != null && cir$closingNow(ShopDefinitions.cycle(serverPlayer.server, shop))) ci.cancel();
    }

    // Retain all native frame, key, visible-index, rules, balance and limit checks.
    @ModifyExpressionValue(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;IIJLjava/lang/String;)V",
        at = @At(value = "INVOKE",
            target = "Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions;cycle(Lnet/minecraft/server/MinecraftServer;Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Shop;)J"),
        require = 1, allow = 1)
    private long cir$validatePeriod(long now, ServerPlayer player, int kind, int index, long revision, String key) {
        return kind == 5 && player == serverPlayer && revision == frame && cir$closingNow(now) ? lastShopCycle : now;
    }

    @WrapOperation(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;II)V", at = @At(value = "INVOKE",
        target = "Lcom/guoche/teyvatdelight/entity/katheryne/ShopBook;buy(Lnet/minecraft/server/level/ServerPlayer;Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Shop;Lcom/guoche/teyvatdelight/entity/katheryne/ShopDefinitions$Offer;)Ljava/lang/String;"),
        require = 1, allow = 1)
    private String cir$buy(com.guoche.teyvatdelight.entity.katheryne.ShopBook book, ServerPlayer buyer,
                            ShopDefinitions.Shop shop, ShopDefinitions.Offer offer, Operation<String> buy,
                            ServerPlayer player, int kind, int index) {
        if (kind != 5 || buyer != serverPlayer || !shop.id().equals(activeStore)) return buy.call(book, buyer, shop, offer);
        if (cir$closing) {
            if (!cir$closingNow(ShopDefinitions.cycle(buyer.server, shop)) || cir$checkout != null)
                return "gui.teyvatdelight.katheryne.stale";
            cir$checkout = shop;
        }
        try {
            String status = buy.call(book, buyer, shop, offer);
            if (status.isEmpty()) cir$lastSaleTick = buyer.server.getTickCount();
            return status;
        } finally {
            // The parent's following sendActionSnapshot immediately rolls the new stock.
            cir$checkout = null;
        }
    }

    @Override public long cir$purchaseCycle(ServerPlayer player, ShopDefinitions.Shop shop, long current) {
        return cir$checkout == shop && player == serverPlayer ? lastShopCycle : current;
    }

    // A sale may expire mid-day without changing the shop cycle. Replace only its first Entry.
    @Inject(method = "broadcastChanges", at = @At("HEAD"))
    private void cir$checkGem(CallbackInfo ci) {
        if (serverPlayer == null) return;
        if ("daily_shop".equals(activeStore)) {
            if (cir$book().cir$expireGem(serverPlayer)) {
                cir$lockedSince = -1;
                ((KatheryneMenu) (Object) this).sendSnapshot();
            }
            if (cir$nextUnlock > 0 && System.currentTimeMillis() >= cir$nextUnlock)
                ((KatheryneMenu) (Object) this).sendCommissionUpdate();
            if (cir$book().cir$gemSeconds(serverPlayer) == GemTimerView.LOCKED) {
                if (cir$lockedSince < 0) cir$lockedSince = serverPlayer.server.overworld().getGameTime();
                return;
            }
        }
        cir$lockedSince = -1;
    }

    @Inject(method = "broadcastChanges", at = @At("TAIL"))
    private void cir$refresh(CallbackInfo ci) {
        if (serverPlayer != null && cir$guild != null && cir$guild.report().scanning()) {
            var completed = GuildScout.completed(serverPlayer);
            if (completed != null) {
                cir$guild = cir$guild.completed(completed);
                ((KatheryneMenu) (Object) this).sendCommissionUpdate();
                return;
            }
        }
        if (serverPlayer != null && serverPlayer.server.getTickCount() % 20 == 0
                && (cir$guild != null && System.currentTimeMillis() >= cir$guild.nextReset()
                    || !WeeklyTasks.view(serverPlayer).equals(cir$last)
                    || cir$refreshView != null && cir$refreshView.cycle() != DailyRefresh.cycle(serverPlayer))) {
            cir$notice = "";
            ((KatheryneMenu) (Object) this).sendCommissionUpdate();
        }
    }

    // Remember the identity of the entries actually shown. A same-day redraw can keep an
    // offer ID and change its contents, so comparing only the shop cycle is insufficient.
    @Inject(method = "storeView", at = @At("RETURN"))
    private void cir$rememberOffers(boolean replace, int index, CallbackInfoReturnable<KatheryneSnapshot.StoreView> ci) {
        if (serverPlayer == null) return;
        // Only store changes invalidate an in-flight lock. Other updates also advance frame.
        if (replace || index >= 0) cir$shopFrame = frame;
        if (!replace) return;
        cir$closing = false;
        cir$shownStore = activeStore;
        cir$shownStock = activeStore.isEmpty() ? null : cir$book().cir$stockIdentity(serverPlayer, activeStore);
        cir$previewEntries = ShopLockView.DAILY.equals(activeStore)
            ? Map.copyOf(cir$book().cir$dailyEntries(serverPlayer)) : Map.of();
    }

    @Unique private void cir$guildAction(ServerPlayer player, int kind, int index, long revision, String key) {
        KatheryneMenu menu = (KatheryneMenu) (Object) this;
        if (player == null || player != serverPlayer || player.containerMenu != menu || katheryne == null
                || player.level() != katheryne.level() || !menu.stillValid(player) || !player.isAlive()
                || player.isSpectator() || cir$guild == null) return;
        boolean valid = revision == frame && lastRules == CommissionConfig.revision()
            && (kind == GuildView.SCOUT ? index >= 0 : index == 0)
            && key != null && (kind >= GuildView.SCOUT ? key.isEmpty() :
                cir$guild.trips().stream().anyMatch(t -> t.key().equals(key)));
        List<ItemStack> before = valid && kind == GuildView.CLAIM ? inventorySnapshot() : null;
        cir$guild = valid && kind == GuildView.SCOUT
            ? cir$guild.withReport(GuildScout.request(player, index))
            : Expeditions.get(player).apply(player, System.currentTimeMillis(), valid ? kind : -1, key, cir$guild);
        if (valid && kind != GuildView.SYNC) ActiveInput.mark(player);
        if (before != null && "reward".equals(cir$guild.notice())) syncInventory(player, before);
        feedback = "";
        // Update the guild dialogue without regenerating or visiting any shop.
        menu.sendCommissionUpdate();
    }

    @Unique private void cir$confirmLock(ServerPlayer player, int index, long revision, String key, boolean renewal) {
        KatheryneMenu menu = (KatheryneMenu) (Object) this;
        if (player == null || serverPlayer != player || player.containerMenu != menu || katheryne == null
                || player.level() != katheryne.level() || !menu.stillValid(player) || !player.isAlive()
                || player.isSpectator()) return;
        var result = ShopLockView.Result.STALE;
        var daily = ShopDefinitions.get(ShopLockView.DAILY);
        if (cir$shopFrame > 0 && revision >= cir$shopFrame && revision <= frame
                && lastRules == CommissionConfig.revision() && CommissionConfig.runtimeValid
                && ShopLockView.DAILY.equals(activeStore) && key != null && daily != null
                && lastShopCycle == ShopDefinitions.cycle(player.server, daily) && !cir$book().cir$expireGem(player)) {
            List<ItemStack> before = inventorySnapshot();
            result = ShopLockView.confirm(player, KatheryneData.get(player.server).stores, index, key,
                cir$previewEntries.get(key), renewal);
            if (result == ShopLockView.Result.SUCCESS) {
                ActiveInput.mark(player);
                syncInventory(player, before);
            }
        }
        String message = switch (result) {
            case SUCCESS -> renewal ? "renew_success" : "success";
            case MISSING -> "missing";
            case STALE -> "stale";
        };
        feedback = "";
        player.displayClientMessage(Component.translatable("gui.cir_daily_shop.lock." + message)
            .withColor(result == ShopLockView.Result.SUCCESS ? 0xB5F454 : 0xFF5555), true);
        menu.sendSnapshot();
    }

    @Unique private void cir$reroll(ServerPlayer player, int index, long revision, String questId) {
        KatheryneMenu menu = (KatheryneMenu) (Object) this;
        if (player == null || player != serverPlayer || player.containerMenu != menu || katheryne == null
                || player.level() != katheryne.level() || !menu.stillValid(player)) return;
        DailyRefresh.Result result = DailyRefresh.Result.STALE;
        if (index == 0 && activeStore.isEmpty() && player.isAlive() && !player.isSpectator()
                && revision == frame && lastRules == CommissionConfig.revision()
                && cir$refreshView != null && "ready".equals(cir$refreshView.status(questId))) {
            result = DailyRefresh.reroll(player, questId, menu.commissionView().revision(), cir$refreshView.cycle());
        }
        feedback = result == DailyRefresh.Result.STALE ? "gui.teyvatdelight.katheryne.stale" : "";
        if (result == DailyRefresh.Result.SUCCESS) {
            ActiveInput.mark(player);
            katheryne.updateQuestVisual(player);
            player.displayClientMessage(Component.translatable("gui.cir_daily_shop.daily.refresh.success",
                cir$refreshView.remaining() - 1).withColor(0xB5F454), true);
        } else if (result == DailyRefresh.Result.EMPTY) {
            player.displayClientMessage(Component.translatable("gui.cir_daily_shop.daily.refresh.empty"), true);
        }
        // Also acknowledge an exhausted pool: the client debounces clicks by frame.
        menu.sendSnapshot();
    }

    @Inject(method = "handleGacha", at = @At("HEAD"))
    private void cir$gachaActivity(ServerPlayer player, long revision, String shop, String offer,
                                   boolean select, String target, long rules, CallbackInfo ci) {
        if (player == serverPlayer && revision == frame && player.containerMenu == (Object) this) ActiveInput.mark(player);
    }

    @Inject(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;IIJLjava/lang/String;)V",
        at = @At("HEAD"), cancellable = true)
    private void cir$weeklyAction(ServerPlayer player, int kind, int index, long revision, String key, CallbackInfo ci) {
        if (kind >= GuildView.SEND && kind <= GuildView.SYNC) {
            ci.cancel();
            cir$guildAction(player, kind, index, revision, key);
            return;
        }
        if (kind == ShopLockView.ACTION || kind == ShopLockView.RENEW) {
            ci.cancel();
            cir$confirmLock(player, index, revision, key, kind == ShopLockView.RENEW);
            return;
        }
        if (kind == DailyRefreshView.ACTION) {
            ci.cancel();
            cir$reroll(player, index, revision, key);
            return;
        }
        if (kind == GemTimerView.SEEN) {
            ci.cancel();
            KatheryneMenu current = (KatheryneMenu) (Object) this;
            if (player == null || player != serverPlayer || player.containerMenu != current || revision != frame
                    || !"daily_shop".equals(activeStore) || index != 0 || !GemTimerView.OFFER.equals(key)
                    || katheryne == null || player.level() != katheryne.level() || !current.stillValid(player)
                    || cir$lockedSince < 0 || player.server.overworld().getGameTime() - cir$lockedSince < 39L) return;
            // First broadcast and the next 39 ticks cover 40 displayed ticks. Replays cannot extend the timer.
            cir$book().cir$unlockGem(player);
            cir$lockedSince = -1;
            return;
        }
        if ((kind == 5 || kind == 2) && serverPlayer != null && player == serverPlayer
                && player.containerMenu == (Object) this && (kind == 2 || "daily_shop".equals(activeStore))
                && cir$book().cir$expireGem(player)) {
            // Never charge a newly drawn price for a click on an expired offer.
            ci.cancel();
            cir$lockedSince = -1;
            ((KatheryneMenu) (Object) this).sendSnapshot();
            return;
        }
        if (kind != WeeklyView.ACTION) {
            if (kind != 4 && player == serverPlayer && revision == frame && player.containerMenu == (Object) this) {
                ActiveInput.mark(player);
            }
            return;
        }
        ci.cancel();
        KatheryneMenu menu = (KatheryneMenu) (Object) this;
        if (serverPlayer != player || player.containerMenu != menu || katheryne == null
                || player.level() != katheryne.level() || !menu.stillValid(player)) return;
        if (cir$last == null || !cir$last.actionId().equals(key)
                || revision != frame && !cir$rewards.weekly(revision, frame, CommissionConfig.revision(), index, key)) {
            cir$notice = "stale";
        } else {
            ActiveInput.mark(player);
            List<ItemStack> before = inventorySnapshot();
            cir$notice = WeeklyTasks.act(player, index, key);
            syncInventory(player, before);
        }
        menu.sendSnapshot();
    }
}
