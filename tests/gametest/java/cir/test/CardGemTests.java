package cir.test;

import cir.dailyshop.PerfectGemRecipe;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.inventory.ResultSlot;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.util.FakePlayer;

public final class CardGemTests {
    private static final ResourceLocation RECIPE = ResourceLocation.parse("teyvatshop:perfect_gem");

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static void reject(ServerLevel level, PerfectGemRecipe recipe, ItemStack... stacks) {
        var input = CraftingInput.of(stacks.length, 1, List.of(stacks));
        check(!recipe.matches(input, level) && recipe.assemble(input, level.registryAccess()).isEmpty(),
            "Black gold card accepted invalid input " + input.items());
    }

    public static void run(ServerLevel level) {
        var recipe = (PerfectGemRecipe) level.getRecipeManager().byKey(RECIPE).orElseThrow().value();
        var card = new ItemStack(BuiltInRegistries.ITEM.getOptional(
            ResourceLocation.parse("teyvatshop:dawei_black_gold_card")).orElseThrow());
        check(recipe.canCraftInDimensions(2, 2) && recipe.canCraftInDimensions(3, 3)
            && !recipe.canCraftInDimensions(1, 1), "Wrong black gold card crafting dimensions");

        ItemStack sample = ItemStack.EMPTY;
        for (var gem : GemRegistry.INSTANCE.getValues()) {
            for (var purity : Purity.values()) {
                var original = gem.toStack(gem.getMinPurity());
                original.set(Apoth.Components.PURITY, purity);
                original.set(DataComponents.CUSTOM_NAME, Component.literal("Keep this name"));
                if (purity == Purity.PERFECT || !purity.isAtLeast(gem.getMinPurity())) {
                    reject(level, recipe, card, original);
                    continue;
                }
                var input = CraftingInput.of(2, 2, List.of(original, ItemStack.EMPTY, ItemStack.EMPTY, card));
                var expected = original.copyWithCount(1);
                expected.set(Apoth.Components.PURITY, Purity.PERFECT);
                check(recipe.matches(input, level)
                    && ItemStack.matches(expected, recipe.assemble(input, level.registryAccess()))
                    && original.get(Apoth.Components.PURITY) == purity,
                    "Failed to upgrade " + gem.getId() + " at " + purity + " without changing other components");
                sample = original;
            }
        }
        check(!sample.isEmpty(), "Found no upgradeable Apotheosis gems");
        reject(level, recipe, sample);
        reject(level, recipe, card, card);
        reject(level, recipe, sample, sample);
        reject(level, recipe, card, sample, sample);
        reject(level, recipe, card, card, sample);
        reject(level, recipe, card, sample, new ItemStack(Items.DIRT));
        var forged = new ItemStack(Items.DIAMOND);
        forged.set(Apoth.Components.GEM, sample.get(Apoth.Components.GEM));
        forged.set(Apoth.Components.PURITY, Purity.NORMAL);
        reject(level, recipe, forged, card);
        var missingType = sample.copy();
        missingType.remove(Apoth.Components.GEM);
        reject(level, recipe, missingType, card);
        var missingPurity = sample.copy();
        missingPurity.remove(Apoth.Components.PURITY);
        reject(level, recipe, card, missingPurity);

        // Run the vanilla result-slot consumption path with a stack of two gems.
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "card-crafter"));
        var grid = new TransientCraftingContainer(new CraftingMenu(1, player.getInventory()), 3, 3);
        grid.setItem(0, card.copy());
        grid.setItem(8, sample.copyWithCount(2));
        var input = grid.asCraftInput();
        var match = level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level).orElseThrow();
        check(match.id().equals(RECIPE), "Wrong recipe selected for black gold card");
        var result = match.value().assemble(input, level.registryAccess());
        check(result.getCount() == 1 && result.get(Apoth.Components.PURITY) == Purity.PERFECT,
            "Expected one perfect gem from stacked input");
        new ResultSlot(player, grid, new ResultContainer(), 0, 0, 0).onTake(player, result);
        check(grid.getItem(0).isEmpty() && ItemStack.matches(grid.getItem(8), sample),
            "Crafting must consume exactly one card and one original gem");
    }
}
