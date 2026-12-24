package cir.test;

import cir.dailyshop.WeeklyStats;
import cir.dailyshop.WeeklyTasks;
import cir.dailyshop.WeeklyView;
import com.mojang.authlib.GameProfile;
import java.util.OptionalInt;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stat;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.items.ItemStackHandler;

final class WeeklyStatTests {
    private static final class Cook extends FakePlayer {
        boolean denyMenu;
        boolean watching;
        int menus;

        Cook(ServerLevel level) {
            super(level, new GameProfile(UUID.randomUUID(), "weekly-cook"));
        }

        @Override
        public boolean isSpectator() {
            return watching;
        }

        // NeoForge's FakePlayer normally ignores every stat and every request to open a menu.
        @Override
        public void awardStat(Stat<?> stat, int amount) {
            getStats().increment(this, stat, amount);
        }

        @Override
        public OptionalInt openMenu(MenuProvider provider, BlockPos pos) {
            if (denyMenu || provider.createMenu(1, getInventory(), this) == null) return OptionalInt.empty();
            menus++;
            return OptionalInt.of(1);
        }
    }

    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static void use(ServerLevel level, Cook cook, BlockPos pos, ItemStack held) {
        cook.setItemInHand(InteractionHand.MAIN_HAND, held);
        var hit = new BlockHitResult(pos.getCenter(), Direction.UP, pos, false);
        level.getBlockState(pos).useItemOn(held, level, cook, InteractionHand.MAIN_HAND, hit);
    }

    private static void cooking(ServerLevel level, Cook cook) throws Exception {
        Block pot = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("farmersdelight:cooking_pot")).orElseThrow();
        BlockPos pos = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 2);
        check(level.isEmptyBlock(pos), "Cooking pot test space occupied");
        cook.moveTo(pos.getCenter().add(0, 0, 1));
        int baseline = WeeklyStats.potUses(cook);
        check(level.setBlock(pos, pot.defaultBlockState(), Block.UPDATE_CLIENTS), "Could not place cooking pot");
        try {
            cook.denyMenu = true;
            use(level, cook, pos, ItemStack.EMPTY);
            cook.denyMenu = false;
            cook.setShiftKeyDown(true);
            use(level, cook, pos, ItemStack.EMPTY);
            cook.setShiftKeyDown(false);
            cook.watching = true;
            use(level, cook, pos, ItemStack.EMPTY);
            cook.watching = false;
            check(WeeklyStats.potUses(cook) == baseline && WeeklyTasks.view(cook).pots() == 0,
                "Rejected, support-toggle or spectator interaction counted");
            int opened = cook.menus;
            use(level, cook, pos, ItemStack.EMPTY);
            check(cook.menus == opened + 1 && WeeklyStats.potUses(cook) == baseline
                && WeeklyTasks.view(cook).pots() == 0, "Opening a menu counted as serving");

            // Seed the actual meal display and serving container without a compile-time FD dependency.
            var be = level.getBlockEntity(pos);
            var inventory = (ItemStackHandler) be.getClass().getMethod("getInventory").invoke(be);
            int meal = be.getClass().getField("MEAL_DISPLAY_SLOT").getInt(null);
            inventory.setStackInSlot(meal, new ItemStack(Items.MUSHROOM_STEW));
            var data = be.saveWithoutMetadata(level.registryAccess());
            data.put("Container", new ItemStack(Items.BOWL).save(level.registryAccess()));
            be.loadWithComponents(data, level.registryAccess());
            use(level, cook, pos, new ItemStack(Items.BOWL));
            check(cook.menus == opened + 1 && cook.getInventory().countItem(Items.MUSHROOM_STEW) == 1,
                "The cooking pot did not serve a bowl directly");
            check(WeeklyStats.potUses(cook) == baseline + 1 && WeeklyTasks.view(cook).pots() == 1,
                "Direct serving must count exactly once");
            for (int i = 0; i < 12; i++) use(level, cook, pos, ItemStack.EMPTY);
            var menu = ((MenuProvider) be).createMenu(2, cook.getInventory(), cook);
            int output = be.getClass().getField("OUTPUT_SLOT").getInt(null);
            check(menu.quickMoveStack(cook, output).isEmpty(), "Unexpected extra meal");
            inventory.setStackInSlot(output, new ItemStack(Items.BREAD, 3));
            inventory.extractItem(output, 3, false);
            check(WeeklyStats.potUses(cook) == baseline + 1 && WeeklyTasks.view(cook).pots() == 1,
                "Empty slot, automation or open menu advanced the task");
            inventory.setStackInSlot(output, new ItemStack(Items.BREAD, 3));
            menu.clicked(output, 0, net.minecraft.world.inventory.ClickType.PICKUP, cook);
            check(menu.getCarried().getCount() == 3 && WeeklyTasks.view(cook).pots() == 2, "Pickup must count once per stack");
            menu.setCarried(ItemStack.EMPTY);
            for (int i = 0; i < 8; i++) {
                inventory.setStackInSlot(output, new ItemStack(Items.BREAD, 3));
                check(!menu.quickMoveStack(cook, output).isEmpty() && WeeklyTasks.view(cook).pots() == i + 3,
                    "Quick move missed or duplicated a serving");
            }
            check(WeeklyStats.potUses(cook) == baseline + 10 && WeeklyTasks.view(cook).pots() == 10,
                "Ten interactions did not complete the cooking task");
        } finally {
            if (level.getBlockState(pos).is(pot)) level.removeBlock(pos, false);
        }
    }

    private static void invaders(ServerLevel level, Cook cook) {
        var other = new Cook(level);
        var ordinary = EntityType.ZOMBIE.create(level);
        ordinary.getPersistentData().putBoolean("apoth.miniboss", true);
        cook.awardKillScore(ordinary, 0, level.damageSources().playerAttack(cook));
        check(WeeklyTasks.view(cook).invaders() == 0, "A non-invader was counted");
        for (int i = 0; i < 5; i++) {
            var invader = EntityType.ZOMBIE.create(level);
            invader.moveTo(cook.position());
            invader.getPersistentData().putBoolean("apoth.boss", true);
            // Exercise vanilla kill credit, including delayed deaths without a direct attacker.
            invader.setLastHurtByPlayer(cook);
            var source = i == 0 ? level.damageSources().fall() : level.damageSources().playerAttack(cook);
            invader.die(source);
            invader.die(source);
            check(WeeklyTasks.view(cook).invaders() == i + 1, "Credited death missed or counted twice");
        }
        check(WeeklyTasks.view(other).invaders() == 0, "Kill credit leaked to a different player");
    }

    static void run(ServerLevel level) throws Exception {
        var cook = new Cook(level);
        cooking(level, cook);
        invaders(level, cook);
        var view = WeeklyTasks.view(cook);
        var gems = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        check(view.points() == 3 && cook.getInventory().countItem(gems) == 0, "Stats paid rewards automatically");
        cook.watching = true;
        check("stale".equals(WeeklyTasks.act(cook, WeeklyView.claimAction(1), Long.toString(view.week())))
            && cook.getInventory().countItem(gems) == 0, "Spectator claimed a weekly reward");
        cook.watching = false;
        WeeklyRewardTests.claim(cook, 1);
        WeeklyRewardTests.claim(cook, WeeklyView.INVADERS);
        int totalPots = WeeklyStats.potUses(cook);
        WeeklyTasks.resetWeek(cook);
        WeeklyStats.cookingPot(cook);
        check(WeeklyStats.potUses(cook) == totalPots + 1 && WeeklyTasks.view(cook).pots() == 1,
            "Reset erased lifetime pot uses or counted past uses again");
        System.out.println("[CIR test] 10 meal pickups, empty/automation/menu ignored, denied/spectator actions, 5 Apotheosis kill credits passed");
    }
}
