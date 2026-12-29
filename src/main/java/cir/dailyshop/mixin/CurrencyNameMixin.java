package cir.dailyshop.mixin;

import cir.dailyshop.CompassRank;
import cir.dailyshop.TreasureCompass;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemStack.class)
abstract class CurrencyNameMixin {
    @Unique private static final ResourceLocation cir$primogem = ResourceLocation.parse("teyvatdelight:primogem");
    @Unique private static final ResourceLocation cir$primogemBlock = ResourceLocation.parse("teyvatdelight:primogem_block");
    @Unique private static final ResourceLocation cir$primogemKnife = ResourceLocation.parse("teyvatdelight:primogem_knife");
    @Unique private static final ResourceLocation cir$mora = ResourceLocation.parse("teyvatdelight:mora");
    @Unique private static final ResourceLocation cir$moraBlock = ResourceLocation.parse("teyvatdelight:mora_block");
    @Unique private static final ResourceLocation cir$blackCard = ResourceLocation.parse("teyvatshop:dawei_black_gold_card");
    @Unique private static final ResourceLocation cir$resetCard = ResourceLocation.parse("teyvatshop:reset_card");
    @Unique private static final ResourceLocation cir$shopRefreshCard = ResourceLocation.parse("teyvatshop:shop_refresh_card");
    @Unique private static final ResourceLocation cir$shopLockCard = ResourceLocation.parse("teyvatshop:shop_lock_card");
    @Unique private static final ResourceLocation cir$mythic = ResourceLocation.parse("apotheosis:mythic");

    @ModifyReturnValue(method = "getHoverName", at = @At("RETURN"))
    private Component cir$currencyName(Component name) {
        ItemStack stack = (ItemStack) (Object) this;
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        TextColor color;
        if (cir$primogem.equals(id) || cir$primogemBlock.equals(id) || cir$primogemKnife.equals(id)
                || cir$blackCard.equals(id) || TreasureCompass.ascended(stack)) {
            // The same live Placebo GradientColor.RAINBOW that CIR Addition uses.
            color = Purity.PERFECT.getColor();
        } else if (cir$shopRefreshCard.equals(id) || cir$shopLockCard.equals(id)) {
            color = Purity.NORMAL.getColor();
        } else if (cir$mora.equals(id) || cir$moraBlock.equals(id) || cir$resetCard.equals(id)
                || (stack.getItem() instanceof TreasureCompass && TreasureCompass.rank(stack) == CompassRank.II)) {
            // Before rarity sync, FLAWLESS matches the default Mythic gold (#ED7014).
            var rarity = RarityRegistry.INSTANCE.getValue(cir$mythic);
            color = rarity == null ? Purity.FLAWLESS.getColor() : rarity.color();
        } else return name;

        // Respect explicit styles and never write cosmetic changes to the stack.
        if (name.getStyle().getColor() != null) return name;
        return name.copy().withStyle(style -> style.withColor(color).withItalic(false));
    }
}
