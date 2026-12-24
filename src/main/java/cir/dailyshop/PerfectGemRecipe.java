package cir.dailyshop;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.function.Supplier;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredRegister;

/** One black gold card upgrades one valid gem, including gems from data packs. */
public final class PerfectGemRecipe extends CustomRecipe {
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, "teyvatshop");
    private static final Supplier<RecipeSerializer<PerfectGemRecipe>> SERIALIZER =
        SERIALIZERS.register("perfect_gem", () -> new SimpleCraftingRecipeSerializer<>(PerfectGemRecipe::new));

    static void register(IEventBus bus) {
        SERIALIZERS.register(bus);
    }

    private PerfectGemRecipe(CraftingBookCategory category) {
        super(category);
    }

    private static ItemStack upgradeableGem(CraftingInput input) {
        if (input.ingredientCount() != 2) return ItemStack.EMPTY;
        boolean hasCard = false;
        ItemStack gem = ItemStack.EMPTY;
        for (ItemStack stack : input.items()) {
            if (stack.isEmpty()) continue;
            if (stack.is(BlackGoldCard.CARD.get())) hasCard = true;
            else gem = stack;
        }
        // Use the same holder and minimum-purity checks as the Create gem filters.
        if (!hasCard || GemPurityTags.tagOf(gem) == null || gem.get(Apoth.Components.PURITY) == Purity.PERFECT) {
            return ItemStack.EMPTY;
        }
        return gem;
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return !upgradeableGem(input).isEmpty();
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack gem = upgradeableGem(input);
        if (gem.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = gem.copyWithCount(1);
        GemItem.setPurity(result, Purity.PERFECT);
        return result;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }
}
