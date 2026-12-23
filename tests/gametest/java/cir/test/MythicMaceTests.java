package cir.test;

import cir.dailyshop.MythicMace;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.AffixType;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apothic_attributes.api.ALObjects;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.common.util.FakePlayer;

final class MythicMaceTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static double modifier(ItemStack mace, Holder<Attribute> target, double min, double max) {
        // This goes through the NeoForge + Apothic Attributes event chain, including slot filtering.
        double[] value = {Double.NaN};
        mace.forEachModifier(EquipmentSlot.MAINHAND, (attribute, mod) -> {
            if (!target.equals(attribute) || mod.operation() != AttributeModifier.Operation.ADD_VALUE) return;
            if (mod.amount() >= min - 1.0e-5 && mod.amount() <= max + 1.0e-5) value[0] = mod.amount();
        });
        check(Double.isFinite(value[0]), "Missing main-hand Mythic mace modifier for " + target);
        return value[0];
    }

    private static Set<AttributeModifier> baseModifiers(ItemStack stack) {
        var result = new HashSet<AttributeModifier>();
        stack.forEachModifier(EquipmentSlot.MAINHAND, (attribute, mod) -> {
            if (attribute.equals(Attributes.ATTACK_DAMAGE) && mod.id().equals(Item.BASE_ATTACK_DAMAGE_ID)
                || attribute.equals(Attributes.ATTACK_SPEED) && mod.id().equals(Item.BASE_ATTACK_SPEED_ID)) result.add(mod);
        });
        return result;
    }

    static void run(ServerLevel level) {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "mace-buyer"));
        player.getRandom().setSeed(0xCA885EEDL);
        var base = baseModifiers(new ItemStack(Items.MACE));
        check(base.size() == 2, "Missing vanilla mace damage or speed");
        var required = Set.of("apotheosis:melee/attribute/intricate", "apotheosis:melee/attribute/lacerating",
            "apotheosis:melee/attribute/lengthy");
        var chances = new HashSet<Double>();
        var damage = new HashSet<Double>();
        var reaches = new HashSet<Double>();
        var variants = new HashSet<Set<String>>();
        for (int i = 0; i < 128; i++) {
            ItemStack mace = MythicMace.roll(player);
            check(mace.is(Items.MACE), "Mace unavailable at roll " + i);
            check(LootCategory.forItem(mace) == Apoth.LootCategories.MELEE_WEAPON, "Mace category at roll " + i);
            check(AffixHelper.getRarity(mace).getId().toString().equals("apotheosis:mythic"), "Mace rarity");
            check(baseModifiers(mace).equals(base), "Mace lost original attack damage or speed");
            check(SocketHelper.getSockets(mace) == 4 && !mace.has(Apoth.Components.SOCKETED_GEMS)
                && SocketHelper.getGems(mace).streamValidGems().findAny().isEmpty(), "Mace sockets");
            var enchants = EnchantmentHelper.getEnchantmentsForCrafting(mace).keySet();
            check(!enchants.isEmpty() && enchants.stream().noneMatch(e -> e.is(EnchantmentTags.CURSE)), "Mace enchantments");
            var keys = new HashSet<String>();
            int stats = 0;
            for (var affix : AffixHelper.getAffixes(mace).keySet()) {
                keys.add(affix.getId().toString());
                if (affix.get().definition().type() == AffixType.STAT) stats++;
            }
            check(keys.containsAll(required) && stats == 4 && keys.size() > stats, "Unexpected mace affixes " + keys);
            keys.removeAll(required);
            variants.add(keys);
            chances.add(modifier(mace, ALObjects.Attributes.CRIT_CHANCE, .25, .55));
            damage.add(modifier(mace, ALObjects.Attributes.CRIT_DAMAGE, .25, .40));
            reaches.add(modifier(mace, Attributes.ENTITY_INTERACTION_RANGE, 1.5, 3.0));
        }
        check(variants.size() > 1 && chances.size() > 1 && damage.size() > 1 && reaches.size() > 1, "Fixed mace rolls");
        System.out.println("[CIR test] 128 Mythic maces, four empty sockets, main-hand criticals, reach and base stats passed");
    }
}
