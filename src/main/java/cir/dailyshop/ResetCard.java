package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = "teyvat_shop")
public final class ResetCard extends Item {
    private static final String WEEK = "teyvatshop:reset_card_week";
    private static final String KEY = "item.teyvatshop.reset_card.";

    public ResetCard(Item.Properties properties) {
        super(properties);
    }

    @Override public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(KEY + "tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(KEY + "tip2").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable("item.teyvatshop.shop_refresh_card.tip2").withStyle(ChatFormatting.LIGHT_PURPLE));
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getTarget() instanceof KatheryneEntity npc)
                || !npc.isAlive() || !event.getItemStack().is(BlackGoldCard.RESET.get())
                || event.getEntity().isSpectator() || !event.getEntity().isAlive()) return;

        // Katheryne opens the menu before the held item's interactLivingEntity can run.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer player)) return;

        long week = WeeklyTasks.weekKey();
        // NeoForge copies this subtag on respawn. Keep the quota independent of the personal quest week.
        var data = player.getPersistentData();
        var persistent = data.getCompound(Player.PERSISTED_NBT_TAG);
        if ((persistent.contains(WEEK, Tag.TAG_LONG) && persistent.getLong(WEEK) >= week)
                || !CommissionConfig.runtimeValid || ShopDefinitions.get("shop") == null || ShopDefinitions.get("daily_shop") == null) {
            player.displayClientMessage(Component.translatable(KEY + "failed").withStyle(ChatFormatting.RED), true);
            return;
        }

        reset(player);
        persistent.putLong(WEEK, week);
        data.put(Player.PERSISTED_NBT_TAG, persistent);
        event.getItemStack().shrink(1);
        npc.updateQuestVisual(player);
        player.displayClientMessage(Component.translatable(KEY + "success").withColor(0xB5F454), true);
    }

    private static void reset(ServerPlayer player) {
        var ledger = KatheryneData.get(player.server);
        ((PerfectGemStock) (Object) ledger.stores).cir$clearPurchases(player);
        ledger.stores.refresh(player);

        // Ask the parent mod for a new daily draw without erasing lifetime statistics, events or story flags.
        var state = ledger.commissionState(player);
        state.quests.clear();
        state.pending.clear();
        state.remainder = 0;
        state.milestoneEvery = 0;
        state.nextBonus = null;
        state.cycle = Long.MIN_VALUE;
        ledger.commissionState(player);
        ledger.setDirty();
        WeeklyTasks.resetWeek(player);
    }
}
