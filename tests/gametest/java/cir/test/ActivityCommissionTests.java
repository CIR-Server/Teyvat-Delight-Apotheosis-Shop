package cir.test;

import cir.dailyshop.ActivityCommissions;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;

final class ActivityCommissionTests {
    private static CommissionBook.Instance accept(ServerPlayer player, String id) throws Exception {
        var data = KatheryneData.get(player.server);
        var state = data.commissionState(player);
        state.quests.clear();
        var template = CommissionConfig.settings().templates().stream().filter(t -> t.id().equals(id)).findFirst().orElseThrow();
        var accept = CommissionBook.class.getDeclaredMethod("accept", ServerPlayer.class, CommissionBook.State.class,
            CommissionConfig.Template.class, long.class);
        accept.setAccessible(true);
        accept.invoke(data.commissions, player, state, template, state.cycle);
        return state.quests.getFirst();
    }

    private static void expect(CommissionBook.Instance quest, int expected, String action) {
        int progress = quest.objectives.getFirst().progress;
        if (progress != expected) throw new IllegalStateException(action + ": expected " + expected + ", got " + progress);
    }

    private static void inventory(ServerPlayer player, int slot, ItemStack stack) {
        var inventory = player.getInventory();
        inventory.setItem(slot, stack);
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, inventory, stack);
    }

    private static void discs(ServerLevel level) throws Exception {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "disc-owner"));
        var disc = new ItemStack(Items.MUSIC_DISC_13);
        player.getInventory().setItem(0, disc);
        var quest = accept(player, ActivityCommissions.DISC);
        inventory(player, 0, ItemStack.EMPTY);
        inventory(player, 4, disc);
        inventory(player, 1, new ItemStack(Items.EMERALD));
        expect(quest, 0, "Already owned disc moved within inventory");
        inventory(player, 5, disc.copy());
        expect(quest, 1, "Second copy acquired");
        if (!quest.ready() || player.getInventory().countItem(Items.MUSIC_DISC_13) != 2)
            throw new IllegalStateException("Obtaining a disc must leave both copies in the player's inventory");

        player.containerMenu.setCarried(new ItemStack(Items.MUSIC_DISC_CAT));
        quest = accept(player, ActivityCommissions.DISC);
        player.containerMenu.setCarried(ItemStack.EMPTY);
        inventory(player, 6, new ItemStack(Items.MUSIC_DISC_CAT));
        expect(quest, 0, "Disc carried on the cursor at acceptance");
        inventory(player, 4, new ItemStack(Items.MUSIC_DISC_BLOCKS));
        expect(quest, 1, "Different disc with unchanged total count");
    }

    private static void seeds(ServerLevel level) throws Exception {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "seed-sower"));
        var quest = accept(player, ActivityCommissions.SEEDS);
        BlockPos soil = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 4);
        BlockPos crop = soil.above();
        if (!level.isEmptyBlock(soil) || !level.isEmptyBlock(crop)) throw new IllegalStateException("Seed test space occupied");
        player.moveTo(soil.getCenter().add(0, 1, 2));
        var hit = new BlockHitResult(soil.getCenter().add(0, 0.5, 0), Direction.UP, soil, false);
        try {
            level.setBlock(soil, Blocks.STONE.defaultBlockState(), Block.UPDATE_CLIENTS);
            var seeds = new ItemStack(Items.WHEAT_SEEDS, 10);
            player.setItemInHand(InteractionHand.MAIN_HAND, seeds);
            seeds.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
            expect(quest, 0, "Planting failed on stone");
            level.setBlock(soil, Blocks.FARMLAND.defaultBlockState(), Block.UPDATE_CLIENTS);
            var before = BlockSnapshot.create(level.dimension(), level, crop);
            level.setBlock(crop, Blocks.WHEAT.defaultBlockState(), Block.UPDATE_CLIENTS);
            var denied = new BlockEvent.EntityPlaceEvent(before, level.getBlockState(soil), player);
            denied.setCanceled(true);
            ActivityCommissions.plant(denied);
            expect(quest, 0, "Canceled placement");
            var oldCrop = BlockSnapshot.create(level.dimension(), level, crop);
            ActivityCommissions.plant(new BlockEvent.EntityPlaceEvent(oldCrop, level.getBlockState(soil), player));
            expect(quest, 0, "Existing crop updated");
            for (int i = 1; i <= 10; i++) {
                level.removeBlock(crop, false);
                var hand = i == 10 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
                if (hand == InteractionHand.OFF_HAND) {
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                    player.setItemInHand(hand, seeds);
                }
                seeds.useOn(new UseOnContext(player, hand, hit));
                if (!level.getBlockState(crop).is(Blocks.WHEAT)) throw new IllegalStateException("Wheat not planted");
                expect(quest, i, "Seed planted exactly once");
            }
            if (!quest.ready()) throw new IllegalStateException("Ten plantings must unlock the reward");
        } finally {
            level.removeBlock(crop, false);
            level.removeBlock(soil, false);
        }
    }

    static void run(ServerLevel level) throws Exception {
        discs(level);
        seeds(level);
    }
}
