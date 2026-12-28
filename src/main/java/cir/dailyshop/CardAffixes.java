package cir.dailyshop;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.Affix;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixInstance;
import dev.shadowsoffire.apotheosis.affix.AffixType;
import dev.shadowsoffire.apotheosis.affix.AttributeAffix;
import dev.shadowsoffire.apotheosis.affix.ItemAffixes;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apothic_attributes.modifiers.StackAttributeModifiers;
import dev.shadowsoffire.apothic_attributes.modifiers.StackAttributeModifiersEvent;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.neoforge.common.util.AttributeTooltipContext;

/** Shared by the preview and the authoritative edit. Never accept a client-supplied result stack. */
public final class CardAffixes {
    private CardAffixes() {}

    private static final ResourceLocation TOOL_LUCK = ResourceLocation.parse("apotheosis:generic/attribute/lucky");

    private record Gear(ItemStack stack, ItemAffixes roll, LootCategory category, DynamicHolder<LootRarity> rarity) {
        static Gear read(ItemStack stack) {
            if (stack.isEmpty() || stack.getCount() != 1) return null;
            var roll = stack.getOrDefault(Apoth.Components.AFFIXES, ItemAffixes.EMPTY);
            var rarity = AffixHelper.getRarity(stack);
            if (roll.isEmpty() || !rarity.isBound()) return null;
            var category = LootCategory.forItem(stack);
            return category.isNone() ? null : new Gear(stack, roll, category, rarity);
        }

        boolean accepts(DynamicHolder<Affix> entry) {
            return entry.isBound() && entry.get() instanceof AttributeAffix attribute
                && attribute.definition().type() == AffixType.STAT
                && attribute.canApplyTo(stack, category, rarity.get());
        }

        boolean editable(DynamicHolder<Affix> entry) {
            // Do not transfer or silently truncate overcharged Malice rolls.
            float level = roll.getLevel(entry);
            return level >= 0 && level <= Affix.STANDARD_MAX_LEVEL && accepts(entry);
        }

        DynamicHolder<Affix> source(ResourceLocation id) {
            for (var entry : roll.keySet()) {
                if (entry.getId().equals(id) && editable(entry)) return entry;
            }
            return null;
        }

        boolean compatible(DynamicHolder<Affix> from, DynamicHolder<Affix> to) {
            if (!accepts(to)) return false;
            for (var kept : roll.keySet()) {
                if (kept.equals(from)) continue;
                // Apotheosis checks identity and both affixes' exclusive sets.
                if (kept.isBound() && !to.get().isCompatibleWith(kept.get())) return false;
            }
            return true;
        }

        boolean allowed(DynamicHolder<Affix> from, DynamicHolder<Affix> to) {
            if (!compatible(from, to)) return false;
            // Existing rolls stay adjustable and removable even if no longer offered as replacements.
            if (from.equals(to)) return true;
            // Use the actual modifier, not an affix path or its translated name. Called for both
            // server-generated previews and final edits, including after a datapack reload.
            var modifiers = modifiers(instance(to, Affix.STANDARD_MAX_LEVEL));
            if (modifiers.isEmpty()) return false;
            String role = category.getKey().toString();
            for (var modifier : modifiers) {
                if (!CardStatPool.matches(role, modifier.attribute().getRegisteredName())) return false;
            }
            return true;
        }

        // Only non-weapon digging tools can fall back to Apotheosis's own Luck stat.
        // Axes and hybrid weapons stay out even if a pack categorizes them as breakers.
        boolean pureDigger() {
            return category == Apoth.LootCategories.BREAKER
                && (stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.HOES))
                && !stack.is(ItemTags.AXES) && !stack.is(ItemTags.SWORDS)
                && !stack.is(ItemTags.WEAPON_ENCHANTABLE) && !stack.is(ItemTags.SHARP_WEAPON_ENCHANTABLE);
        }

        boolean toolLuck(DynamicHolder<Affix> from, DynamicHolder<Affix> to) {
            if (to == null || !TOOL_LUCK.equals(to.getId()) || from.equals(to)
                || !compatible(from, to)) return false;
            var stats = modifiers(instance(to, Affix.STANDARD_MAX_LEVEL));
            return stats.size() == 1 && stats.getFirst().attribute().getRegisteredName().equals("minecraft:generic.luck");
        }

        AffixInstance instance(DynamicHolder<Affix> entry, float level) {
            return new AffixInstance(entry, level, rarity, stack);
        }
    }

    private static DynamicHolder<Affix> stat(ResourceLocation id) {
        // Resolve only registered stats. Never intern arbitrary IDs received in a packet.
        for (var entry : AffixHelper.byType(AffixType.STAT)) {
            if (entry.getId().equals(id)) return entry;
        }
        return null;
    }

    public static List<ResourceLocation> editable(ItemStack stack) {
        var gear = Gear.read(stack);
        if (gear == null) return List.of();
        return gear.roll.keySet().stream().filter(gear::editable).map(DynamicHolder::getId).sorted().toList();
    }

    public static List<ResourceLocation> choices(ItemStack stack, ResourceLocation source) {
        var gear = Gear.read(stack);
        if (gear == null) return List.of();
        var from = gear.source(source);
        if (from == null) return List.of();
        var options = new ArrayList<ResourceLocation>();
        for (var to : AffixHelper.byType(AffixType.STAT)) {
            if (!to.equals(from) && gear.allowed(from, to)) options.add(to.getId());
        }
        if (options.isEmpty() && gear.pureDigger() && gear.toolLuck(from, stat(TOOL_LUCK))) {
            options.add(TOOL_LUCK);
        }
        options.sort(null);
        options.addFirst(source);
        return List.copyOf(options);
    }

    public static int percent(ItemStack stack, ResourceLocation source) {
        var gear = Gear.read(stack);
        var from = gear == null ? null : gear.source(source);
        return from == null ? -1 : Math.round(gear.roll.getLevel(from) * 100);
    }

    public static Component label(ItemStack stack, ResourceLocation id, int percent) {
        if (percent < -1 || percent > 100) return Component.empty();
        var gear = Gear.read(stack);
        if (gear == null) return Component.empty();
        var entry = percent == -1 ? gear.source(id) : stat(id);
        if (entry == null || !gear.accepts(entry)) return Component.empty();
        float level = percent == -1 ? gear.roll.getLevel(entry) : percent / 100F;
        var context = AttributeTooltipContext.of(null, Item.TooltipContext.EMPTY, TooltipFlag.NORMAL);
        return gear.instance(entry, level).getAugmentingText(context);
    }

    /** Returns an edited copy, or EMPTY for invalid edits and no-ops. -1 preserves the exact float roll. */
    public static ItemStack apply(ItemStack stack, ResourceLocation source, ResourceLocation target, int percent) {
        if (percent < -1 || percent > 100) return ItemStack.EMPTY;
        var gear = Gear.read(stack);
        if (gear == null) return ItemStack.EMPTY;
        var from = gear.source(source);
        var to = stat(target);
        if (from == null || to == null) return ItemStack.EMPTY;
        // On commit, re-evaluate the fallback against the current registry, including datapack changes.
        if (!gear.allowed(from, to) && !(TOOL_LUCK.equals(target) && !from.equals(to)
                && choices(stack, source).contains(target))) return ItemStack.EMPTY;

        float before = gear.roll.getLevel(from);
        float after = percent == -1 ? before : percent / 100F;
        if (from.equals(to) && (before == after
            || amounts(gear.instance(from, before)).equals(amounts(gear.instance(to, after))))) {
            return ItemStack.EMPTY;
        }
        ItemStack result = stack.copy();
        AffixHelper.setAffixes(result, gear.roll.toBuilder().remove(from).put(to, after).build());
        if (!from.equals(to)) updateGeneratedName(result, from.get(), to.get());
        return result;
    }

    // Evaluate a single affix without posting an event or including the rest of the item's modifiers.
    private static List<StackAttributeModifiers.Entry> modifiers(AffixInstance instance) {
        var event = new StackAttributeModifiersEvent(instance.stack(), StackAttributeModifiers.EMPTY);
        instance.addModifiers(event);
        return event.getModifiers();
    }

    // A 1% slider change can land on the same step.
    private static List<Double> amounts(AffixInstance instance) {
        return modifiers(instance).stream().map(entry -> entry.modifier().amount()).toList();
    }

    private static void updateGeneratedName(ItemStack result, Affix from, Affix to) {
        var name = AffixHelper.getName(result);
        if (name == null || !(name.getContents() instanceof TranslatableContents text)
            || !text.getKey().startsWith("misc.apotheosis.affix_name.")) return;
        // Replace only a matching prefix/suffix in the generated name. Preserve custom names and other parts.
        var args = text.getArgs().clone();
        boolean changed = false;
        for (int i = 0; i < args.length; i++) {
            if (from.getName(true).equals(args[i])) args[i] = to.getName(true);
            else if (from.getName(false).equals(args[i])) args[i] = to.getName(false);
            else continue;
            changed = true;
        }
        if (changed) {
            var updated = Component.translatableWithFallback(text.getKey(), text.getFallback(), args).setStyle(name.getStyle());
            name.getSiblings().forEach(updated::append);
            AffixHelper.setName(result, updated);
        }
    }
}
