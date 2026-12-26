package cir.dailyshop;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

public final class ShopLockCard extends Item {
    public ShopLockCard(Properties properties) {
        super(properties);
    }

    @Override public boolean isFoil(ItemStack stack) {
        return true;
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".tip1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(getDescriptionId() + ".tip2").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
