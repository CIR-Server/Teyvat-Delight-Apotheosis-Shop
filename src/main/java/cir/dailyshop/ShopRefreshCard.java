package cir.dailyshop;

import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.WanderingTrader;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.trading.MerchantOffers;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@EventBusSubscriber(modid = "teyvat_shop")
public final class ShopRefreshCard extends Item {
    public interface TraderStock {
        int cir$restockSoldOut();
    }

    private static final String KEY = "item.teyvatshop.shop_refresh_card.";

    public ShopRefreshCard(Properties properties) {
        super(properties);
    }

    @Override public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(KEY + "tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(KEY + "tip2").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.translatable(KEY + "tip3").withStyle(ChatFormatting.GRAY));
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        var target = event.getTarget();
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getItemStack().is(BlackGoldCard.SHOP_REFRESH.get())
                || !(target instanceof KatheryneEntity || target instanceof WanderingTrader)
                || !target.isAlive() || event.getEntity().isSpectator() || !event.getEntity().isAlive()) return;

        // Do not also open the NPC menu or trigger Katheryne's commission interaction.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        var card = BlackGoldCard.SHOP_REFRESH.get();
        if (player.getCooldowns().isOnCooldown(card)) return;
        if (player.containerMenu != player.inventoryMenu || target instanceof WanderingTrader trader && trader.isTrading()) {
            player.displayClientMessage(Component.translatable(KEY + "busy").withStyle(ChatFormatting.RED), true);
            return;
        }

        MutableComponent message;
        if (target instanceof WanderingTrader trader) {
            int count = ((TraderStock) trader).cir$restockSoldOut();
            if (count == 0) {
                player.displayClientMessage(Component.translatable(KEY + "empty").withStyle(ChatFormatting.RED), true);
                return;
            }
            message = Component.translatable(KEY + "restocked", count);
        } else {
            var stock = (PerfectGemStock) (Object) KatheryneData.get(player.server).stores;
            if (!stock.cir$refreshShops(player)) {
                player.displayClientMessage(Component.translatable(KEY + "failed").withStyle(ChatFormatting.RED), true);
                return;
            }
            message = Component.translatable(KEY + "success");
        }

        event.getItemStack().shrink(1);
        player.getCooldowns().addCooldown(card, 10);
        player.displayClientMessage(message.withColor(0xB5F454), true);
    }

    public static int restock(MerchantOffers offers) {
        int count = 0;
        for (var offer : offers) {
            if (!offer.isOutOfStock() || offer.getMaxUses() <= 0 || offer.getResult().getItem() instanceof GemItem) continue;
            offer.resetUses();
            count++;
        }
        return count;
    }
}
