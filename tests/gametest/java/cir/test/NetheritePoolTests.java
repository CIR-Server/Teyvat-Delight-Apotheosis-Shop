package cir.test;

import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.AffixLootRegistry;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.loot.entry.AffixLootPoolEntry;
import dev.shadowsoffire.apotheosis.loot.modifiers.AffixLootModifier;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import dev.shadowsoffire.apotheosis.util.LootPatternMatcher;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraft.world.phys.Vec3;

final class NetheritePoolTests {
    private static final int TRIALS = 192;
    private static final ResourceLocation MYTHIC = ResourceLocation.parse("apotheosis:mythic");

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static int inspect(ItemStack item, boolean chest) {
        check(item.is(Items.DIAMOND_SWORD) || item.is(Items.NETHERITE_SWORD), "Wrong loot target " + item);
        check(item.getCount() == 1 && AffixHelper.hasAffixes(item) && MYTHIC.equals(AffixHelper.getRarity(item).getId()),
            "Lost Mythic rarity or affixes");
        check(!AffixHelper.getAffixes(item).isEmpty() && AffixHelper.getName(item) != null, "Missing live affix data");
        check(SocketHelper.getSockets(item) > 0, "Missing Mythic sockets");
        if (chest) check(item.getOrDefault(Apoth.Components.FROM_CHEST, false), "Lost chest provenance");
        return item.is(Items.DIAMOND_SWORD) ? 1 : 0;
    }

    static void run(ServerLevel level) throws Exception {
        var entry = AffixLootRegistry.INSTANCE.holder(ResourceLocation.parse("apotheosis:netherite_sword"));
        var rarity = RarityRegistry.INSTANCE.holder(MYTHIC);
        check(entry.isBound() && rarity.isBound() && entry.get().stack().is(Items.NETHERITE_SWORD),
            "Missing Apotheosis Netherite sword entry or Mythic rarity");
        var origin = new BlockPos(0, 64, 0);
        var params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(origin))
            .create(LootContextParamSets.CHEST);
        var context = new LootContext.Builder(params).withOptionalRandomSeed(981231L)
            .withQueriedLootTableId(ResourceLocation.parse("minecraft:chests/simple_dungeon")).create(Optional.empty());
        // Netherite and Mythic both have positive weight at Pinnacle, regardless of the current player's tier.
        var gen = GenContext.standalone(RandomSource.create(231914L), WorldTier.PINNACLE, 0F, level, origin);
        var pool = new AffixLootPoolEntry(Set.of(rarity), Set.of(entry), 1, 0, List.of(), List.of());
        var table = new AffixLootModifier.AffixTableEntry(LootPatternMatcher.of("chests.*"), 1F,
            Set.of(entry), Set.of(rarity));
        var modifier = new AffixLootModifier(new LootItemCondition[0], List.of(table));
        var draw = AffixLootPoolEntry.class.getDeclaredMethod("createItemStack", Consumer.class, LootContext.class, GenContext.class);
        var inject = AffixLootModifier.class.getDeclaredMethod("doApply", ObjectArrayList.class, LootContext.class, GenContext.class);
        draw.setAccessible(true);
        inject.setAccessible(true);

        // Neither direct affix generation nor an earlier result in the same loot list is eligible for another roll.
        var existing = LootController.createLootItem(entry.get().stack(), rarity.get(), gen);
        existing.set(Apoth.Components.FROM_CHEST, true);
        var before = existing.copy();
        check(existing.is(Items.NETHERITE_SWORD), "Direct loot creation changed the source material");
        var vanilla = new ItemStack(Items.NETHERITE_SWORD);
        var plain = vanilla.copy();
        int fromPool = 0, fromInjection = 0;
        var batch = new ObjectArrayList<ItemStack>();
        Consumer<ItemStack> accept = batch::add;
        for (int i = 0; i < TRIALS; i++) {
            batch.clear();
            batch.add(existing);
            batch.add(vanilla);
            draw.invoke(pool, accept, context, gen);
            check(batch.size() == 3, "Wrong direct affix pool yield");
            ItemStack rolled = batch.get(2).copy();
            fromPool += inspect(rolled, false);
            Object returned = inject.invoke(modifier, batch, context, gen);
            check(returned == batch && batch.size() == 4, "Wrong injected affix yield");
            check(ItemStack.matches(batch.get(0), before) && ItemStack.matches(batch.get(1), plain)
                && ItemStack.matches(batch.get(2), rolled), "Loot modifier changed a pre-existing product");
            fromInjection += inspect(batch.get(3), true);
        }
        check(fromPool >= TRIALS / 3 && fromPool <= 2 * TRIALS / 3, "Direct pool diamond count " + fromPool);
        check(fromInjection >= TRIALS / 3 && fromInjection <= 2 * TRIALS / 3, "Injected diamond count " + fromInjection);
        check(entry.get().stack().is(Items.NETHERITE_SWORD) && !AffixHelper.hasAffixes(entry.get().stack()),
            "Mutated the shared loot registry template");
        System.out.println("[CIR test] Diamond swords per " + TRIALS + " Netherite draws, pool=" + fromPool
            + ", injection=" + fromInjection + ", sockets, affixes and previous loot preserved");
    }
}
