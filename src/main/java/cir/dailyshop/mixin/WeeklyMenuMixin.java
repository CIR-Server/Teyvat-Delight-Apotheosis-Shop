package cir.dailyshop.mixin;

import cir.dailyshop.ActiveInput;
import cir.dailyshop.WeeklyTasks;
import cir.dailyshop.WeeklyView;
import com.google.gson.Gson;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = KatheryneMenu.class, remap = false)
abstract class WeeklyMenuMixin {
    @Shadow @Final private ServerPlayer serverPlayer;
    @Shadow @Final private KatheryneEntity katheryne;
    @Shadow private long frame;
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
