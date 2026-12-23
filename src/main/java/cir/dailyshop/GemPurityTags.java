package cir.dailyshop;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.socket.gem.Gem;
import dev.shadowsoffire.apotheosis.socket.gem.GemItem;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import dev.shadowsoffire.apotheosis.socket.gem.Purity;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.core.component.DataComponentPredicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;

/**
 * Apotheosis uses one item for every gem. A holder-level tag would accept every purity.
 * Create discovers attributes through ItemStack.getTags() and tests them with ItemStack.is().
 */
public final class GemPurityTags {
    // ItemStack.is() also runs during early bootstrap. Build the keys on the first gem query.
    private static final class Keys {
        private static final EnumMap<Purity, TagKey<Item>> TAGS = new EnumMap<>(Purity.class);
        private static final Map<TagKey<Item>, Purity> BY_TAG = new HashMap<>();

        static {
            for (Purity purity : Purity.values()) {
                String name = purity.getSerializedName();
                TagKey<Item> tag = TagKey.create(Registries.ITEM, ResourceLocation.parse("apoth:gem/" + name));
                TAGS.put(purity, tag);
                BY_TAG.put(tag, purity);
                // Unqualified #apothgem/... in old recipes and filters resolves to minecraft.
                BY_TAG.put(TagKey.create(Registries.ITEM, ResourceLocation.withDefaultNamespace("apothgem/" + name)), purity);
            }
        }
    }

    private GemPurityTags() {}

    public static TagKey<Item> tagOf(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof GemItem)) return null;
        Purity purity = stack.get(Apoth.Components.PURITY);
        DynamicHolder<Gem> gem = stack.get(Apoth.Components.GEM);
        if (purity == null || gem == null || !gem.isBound() || !purity.isAtLeast(gem.get().getMinPurity())) return null;
        return Keys.TAGS.get(purity);
    }

    private static Purity lookup(TagKey<Item> tag) {
        String path = tag.location().getPath();
        if (!path.startsWith("gem/") && !path.startsWith("apothgem/")) return null;
        return Keys.BY_TAG.get(tag); // Also verifies the namespace and the exact purity name.
    }

    public static boolean matches(ItemStack stack, TagKey<Item> tag, boolean original) {
        Purity purity = lookup(tag);
        return purity == null ? original : Keys.TAGS.get(purity).equals(tagOf(stack));
    }

    // A tag recipe must carry both components across the network, including in shapeless recipes.
    // Use NeoForge's own compound/components codecs and do not require an extra ingredient type.
    public static Ingredient expand(Ingredient.Value[] values) {
        List<Ingredient> children = new ArrayList<>();
        for (Ingredient.Value value : values) {
            Purity purity = value instanceof Ingredient.TagValue tag ? lookup(tag.tag()) : null;
            if (purity == null) {
                children.add(Ingredient.fromValues(Stream.of(value)));
                continue;
            }
            Collection<Gem> registered = GemRegistry.INSTANCE.getValues();
            if (registered.isEmpty()) {
                // On a cold start recipes may load before the Placebo dynamic registry.
                GemCatalog.forEach(purity, id -> children.add(variant(id, purity)));
            } else {
                for (Gem gem : registered) {
                    if (purity.isAtLeast(gem.getMinPurity())) children.add(variant(gem.getId(), purity));
                }
            }
        }
        return CompoundIngredient.of(children.toArray(Ingredient[]::new));
    }

    public static boolean supported(TagKey<Item> tag) {
        return lookup(tag) != null;
    }

    public static TagKey<Item> canonical(TagKey<Item> tag) {
        Purity purity = lookup(tag);
        return purity == null ? tag : Keys.TAGS.get(purity);
    }

    private static Ingredient variant(ResourceLocation id, Purity purity) {
        DataComponentPredicate predicate = DataComponentPredicate.builder()
            .expect(Apoth.Components.GEM, GemRegistry.INSTANCE.holder(id))
            .expect(Apoth.Components.PURITY, purity).build();
        return DataComponentIngredient.of(false, predicate, Apoth.Items.GEM);
    }
}
