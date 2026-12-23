package cir.test;

import cir.dailyshop.NetheriteLoot;
import dev.shadowsoffire.apotheosis.Apoth;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootController;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.socket.SocketHelper;
import dev.shadowsoffire.apotheosis.tiers.GenContext;
import dev.shadowsoffire.apotheosis.tiers.WorldTier;
import java.util.ArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

final class NetheriteDropTests {
    private static final int TRIALS = 192;

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    // Keep vanilla's slot processing and spawnAtLocation. NeoForge captures the real ItemEntity
    // before it can enter the world. A guaranteed drop skips vanilla's durability reroll.
    private static final class Probe extends Zombie {
        Probe(ServerLevel level, String marker, long seed) {
            super(level);
            if (marker != null) getPersistentData().putBoolean(marker, true);
            setDropChance(EquipmentSlot.MAINHAND, 2F);
            getRandom().setSeed(seed);
        }

        ItemStack drop(ItemStack template) {
            setItemSlot(EquipmentSlot.MAINHAND, template.copy());
            var drops = new ArrayList<ItemEntity>(1);
            var previous = captureDrops(drops);
            try {
                super.dropCustomDeathLoot((ServerLevel) level(), damageSources().generic(), true);
            } finally {
                captureDrops(previous);
            }
            check(drops.size() == 1 && getMainHandItem().isEmpty(), "Expected exactly one equipment drop");
            return drops.getFirst().getItem();
        }
    }

    private static int countDiamonds(Probe mob, ItemStack source, String label) {
        ItemStack expected = source.transmuteCopy(Items.DIAMOND_SWORD);
        int diamonds = 0;
        for (int i = 0; i < TRIALS; i++) {
            ItemStack actual = mob.drop(source);
            if (actual.is(Items.DIAMOND_SWORD)) {
                diamonds++;
                check(ItemStack.matches(actual, expected), label + " lost components during conversion");
            } else check(ItemStack.matches(actual, source), label + " changed a retained Netherite item");
        }
        check(diamonds >= TRIALS / 3 && diamonds <= TRIALS * 2 / 3, label + " diamond count " + diamonds);
        return diamonds;
    }

    private static void checkDamage(ItemStack source) {
        ItemStack worn = source.copy();
        worn.setDamageValue(worn.getMaxDamage() - 1);
        ItemStack before = worn.copy();
        var random = RandomSource.create(842018L);
        for (int i = 0; i < 32; i++) {
            ItemStack result = NetheriteLoot.adjust(worn, random);
            check(ItemStack.matches(before, worn), "Modified original stack");
            if (!result.is(Items.DIAMOND_SWORD)) continue;
            var expected = before.transmuteCopy(Items.DIAMOND_SWORD);
            check(expected.getMaxDamage() < before.getMaxDamage(), "Invalid durability test setup");
            expected.setDamageValue(expected.getMaxDamage() - 1);
            check(ItemStack.matches(result, expected), "Wrong diamond defaults or lost enchantment, affix or socket data");
            return;
        }
        throw new IllegalStateException("No damaged Netherite sword converted");
    }

    static void run(ServerLevel level) throws Exception {
        var rarity = RarityRegistry.INSTANCE.holder(ResourceLocation.parse("apotheosis:mythic")).get();
        var gen = GenContext.standalone(RandomSource.create(612713L), WorldTier.PINNACLE, 0F,
            level, new BlockPos(0, 64, 0));
        var gear = LootController.createLootItem(new ItemStack(Items.NETHERITE_SWORD), rarity, gen);
        gear.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.SHARPNESS), 3);
        SocketHelper.setSockets(gear, 2);
        check(gear.is(Items.NETHERITE_SWORD) && AffixHelper.hasAffixes(gear) && gear.has(Apoth.Components.AFFIX_NAME)
            && gear.isEnchanted() && SocketHelper.getSockets(gear) == 2,
            "Missing source gear or live Mythic components");

        var invader = new Probe(level, "apoth.boss", 374813L);
        var elite = new Probe(level, "apoth.miniboss", 173551L);
        var ordinary = new Probe(level, null, 647381L);
        var bossLoot = gear.copy();
        bossLoot.set(Apoth.Components.FROM_BOSS, true);
        var mobLoot = gear.copy();
        mobLoot.set(Apoth.Components.FROM_MOB, true);
        int bosses = countDiamonds(invader, bossLoot, "Invader");
        int elites = countDiamonds(elite, bossLoot, "Miniboss");
        int mobs = countDiamonds(ordinary, mobLoot, "Mob");
        checkDamage(mobLoot);

        var plain = new ItemStack(Items.NETHERITE_SWORD);
        // Give the exclusions an otherwise eligible mob origin to exercise their own guards.
        var trade = mobLoot.copy();
        trade.set(Apoth.Components.FROM_TRADER, true);
        var chest = mobLoot.copy();
        chest.set(Apoth.Components.FROM_CHEST, true);
        for (int i = 0; i < 24; i++) {
            check(ItemStack.matches(invader.drop(plain), plain), "Changed plain equipment");
            check(ItemStack.matches(ordinary.drop(gear), gear), "Changed unmarked player equipment");
            check(ItemStack.matches(ordinary.drop(bossLoot), bossLoot), "Rerolled a picked-up boss drop");
            check(ItemStack.matches(ordinary.drop(trade), trade), "Changed trader equipment");
            check(ItemStack.matches(ordinary.drop(chest), chest), "Rerolled a chest drop");
        }
        System.out.println("[CIR test] Diamond swords per " + TRIALS + " actual equipment drops, invader="
            + bosses + ", miniboss=" + elites + ", mob=" + mobs + ", durability and exclusions verified");
    }
}
