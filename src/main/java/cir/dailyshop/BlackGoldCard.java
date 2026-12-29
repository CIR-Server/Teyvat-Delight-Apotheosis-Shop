package cir.dailyshop;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import com.guoche.teyvatdelight.registry.ModCreativeTabs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class BlackGoldCard extends Item {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("teyvatshop");
    public static final DeferredItem<BlackGoldCard> CARD = ITEMS.registerItem("dawei_black_gold_card",
        BlackGoldCard::new, new Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<ResetCard> RESET = ITEMS.registerItem("reset_card",
        ResetCard::new, new Properties().rarity(Rarity.RARE));
    public static final DeferredItem<ShopRefreshCard> SHOP_REFRESH = ITEMS.registerItem("shop_refresh_card",
        ShopRefreshCard::new, new Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<ShopLockCard> SHOP_LOCK = ITEMS.registerItem("shop_lock_card",
        ShopLockCard::new, new Properties().rarity(Rarity.EPIC));
    public static final DeferredItem<TreasureCompass> COMPASS = ITEMS.registerItem("treasure_compass",
        TreasureCompass::new, new Properties().stacksTo(1).rarity(Rarity.EPIC));
    public static final DeferredItem<TreasureCompass> ASCENDED = ITEMS.registerItem("ascended_treasure_compass",
        props -> new TreasureCompass(props, true), new Properties().durability(100).setNoRepair().rarity(Rarity.EPIC));

    static void register(IEventBus bus) {
        ITEMS.register(bus);
        CompassInventory.register();
        bus.addListener((ModifyDefaultComponentsEvent event) ->
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse("teyvatdelight:portable_nutrition_bag"))
                .ifPresent(bag -> event.modify(bag, patch -> patch.set(DataComponents.RARITY, Rarity.EPIC))));
        PerfectGemRecipe.register(bus);
        BuriedCardLoot.register(bus);
        bus.addListener(CardEditing::register);
        bus.addListener(CompassAscension::register);
        bus.addListener((BuildCreativeModeTabContentsEvent event) -> {
            if (event.getTabKey().equals(ModCreativeTabs.TEYVAT_DELIGHT_TAB.getKey())
                    || event.getTabKey().location().equals(ResourceLocation.withDefaultNamespace("ingredients"))) {
                event.accept(CARD.get());
                event.accept(RESET.get());
                event.accept(SHOP_REFRESH.get());
                event.accept(SHOP_LOCK.get());
                event.accept(COMPASS.get());
            }
        });
    }

    private BlackGoldCard(Properties properties) {
        super(properties);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tip1").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(getDescriptionId() + ".tip2").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".tip3").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".tip4").withStyle(ChatFormatting.GOLD));
        lines.add(Component.translatable(getDescriptionId() + ".tip5").withStyle(ChatFormatting.LIGHT_PURPLE));
        lines.add(Component.translatable(getDescriptionId() + ".tip6").withStyle(ChatFormatting.RED));
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        var card = player.getItemInHand(hand);
        if (hand == InteractionHand.MAIN_HAND && player.getOffhandItem().getItem() instanceof TreasureCompass) {
            if (player instanceof ServerPlayer server) CompassAscension.open(server);
            return InteractionResultHolder.sidedSuccess(card, level.isClientSide);
        }
        if (hand != InteractionHand.MAIN_HAND || player.containerMenu != player.inventoryMenu
                || !player.inventoryMenu.getCarried().isEmpty() || CardAffixes.editable(player.getOffhandItem()).isEmpty()) {
            if (!level.isClientSide) player.displayClientMessage(Component.translatable(getDescriptionId() + ".help"), true);
            return InteractionResultHolder.fail(card);
        }
        if (player instanceof ServerPlayer server) CardEditing.open(server);
        return InteractionResultHolder.sidedSuccess(card, level.isClientSide);
    }
}
