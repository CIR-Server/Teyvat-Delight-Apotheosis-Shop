package cir.dailyshop.mixin;

import cir.dailyshop.ActiveInput;
import cir.dailyshop.DailyShopClock;
import cir.dailyshop.GemTimerView;
import cir.dailyshop.PerfectGemStock;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import cir.dailyshop.WeeklyTasks;
import cir.dailyshop.WeeklyView;
import com.google.gson.Gson;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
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
abstract class WeeklyMenuMixin implements GemTimerView {
    @Shadow @Final private ServerPlayer serverPlayer;
    @Shadow @Final private KatheryneEntity katheryne;
    @Shadow private long frame;
    @Shadow private String activeStore;
    @Unique private DailyShopClock.StoreTimer cir$timer;
    @Unique private long cir$lockedSince = -1;
    @Unique private PerfectGemStock cir$stock;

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
    @Unique private WeeklyView cir$last;
    @Unique private String cir$notice = "";

    // Keep the parent's existing per-viewer packet, revision checks and inventory sync.
    @WrapOperation(method = "commissions", at = @At(value = "INVOKE",
        target = "Lcom/google/gson/Gson;toJson(Ljava/lang/Object;)Ljava/lang/String;"))
    private String cir$attach(Gson gson, Object commissions, Operation<String> original) {
        if (serverPlayer == null) return original.call(gson, commissions);
        cir$last = WeeklyTasks.view(serverPlayer);
        return cir$last.attach(gson, commissions, cir$notice);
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
            if (cir$book().cir$gemSeconds(serverPlayer) == GemTimerView.LOCKED) {
                if (cir$lockedSince < 0) cir$lockedSince = serverPlayer.server.overworld().getGameTime();
                return;
            }
        }
        cir$lockedSince = -1;
    }

    @Inject(method = "broadcastChanges", at = @At("TAIL"))
    private void cir$refresh(CallbackInfo ci) {
        if (serverPlayer != null && serverPlayer.server.getTickCount() % 20 == 0
                && !WeeklyTasks.view(serverPlayer).equals(cir$last)) {
            cir$notice = "";
            ((KatheryneMenu) (Object) this).sendCommissionUpdate();
        }
    }

    @Inject(method = "handleGacha", at = @At("HEAD"))
    private void cir$gachaActivity(ServerPlayer player, long revision, String shop, String offer,
                                   boolean select, String target, long rules, CallbackInfo ci) {
        if (player == serverPlayer && revision == frame && player.containerMenu == (Object) this) ActiveInput.mark(player);
    }

    @Inject(method = "handleAction(Lnet/minecraft/server/level/ServerPlayer;IIJLjava/lang/String;)V",
        at = @At("HEAD"), cancellable = true)
    private void cir$weeklyAction(ServerPlayer player, int kind, int index, long revision, String week, CallbackInfo ci) {
        if (kind == GemTimerView.SEEN) {
            ci.cancel();
            KatheryneMenu current = (KatheryneMenu) (Object) this;
            if (player == null || player != serverPlayer || player.containerMenu != current || revision != frame
                    || !"daily_shop".equals(activeStore) || index != 0 || !GemTimerView.OFFER.equals(week)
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
        if (revision != frame || cir$last == null || !Long.toString(cir$last.week()).equals(week)) {
            cir$notice = "stale";
        } else {
            ActiveInput.mark(player);
            List<ItemStack> before = inventorySnapshot();
            cir$notice = WeeklyTasks.act(player, index, week);
            syncInventory(player, before);
        }
        menu.sendSnapshot();
    }
}
