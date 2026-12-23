package cir.test;

import cir.dailyshop.WeeklyTasks;
import cir.dailyshop.WeeklyView;
import com.guoche.teyvatdelight.api.TeyvatTags;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

final class WeeklyRewardTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static Item item(String id) {
        Item found = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
        check(found != Items.AIR, "Missing weekly item " + id);
        return found;
    }

    private static void progress(ServerPlayer player, int points, int gems, boolean claimed) {
        var view = WeeklyTasks.view(player);
        int actual = player.getInventory().countItem(item("teyvatdelight:primogem"));
        check(view.points() == points && actual == gems && view.claimed() == claimed,
            player.getGameProfile().getName() + " got " + view.points() + " points, " + actual
                + " primogems, claimed=" + view.claimed() + " (expected " + points + "/" + gems + "/" + claimed + ")");
    }

    private static void reject(ServerPlayer player, int action, long week, String reason) {
        var inventory = player.getInventory();
        var before = inventory.items.stream().map(ItemStack::copy).toList();
        var state = WeeklyTasks.view(player);
        String result = WeeklyTasks.act(player, action, Long.toString(week));
        check(reason.equals(result), "Weekly action " + action + " expected " + reason + ", got " + result);
        for (int i = 0; i < before.size(); i++) {
            check(ItemStack.matches(before.get(i), inventory.getItem(i)), "Rejected weekly action changed slot " + i);
        }
        var after = WeeklyTasks.view(player);
        check(after.claimed() == state.claimed() && after.points() == state.points()
                && after.prize().equals(state.prize()), "Rejected action changed progress or rerolled prize");
    }

    private static void submit(ServerPlayer player, int row, Item ingredient, int count) {
        var inv = player.getInventory();
        long week = WeeklyTasks.view(player).week();
        inv.setItem(17, new ItemStack(ingredient, 2));
        inv.setItem(32, new ItemStack(ingredient, count - 3));
        check(WeeklyTasks.view(player).progress(row) == count - 1, "Wrong split-stack preview");
        reject(player, row, week, "missing");
        inv.getItem(32).grow(2);
        reject(player, row, week - 7, "stale");
        check(WeeklyTasks.act(player, row, Long.toString(week)).isEmpty(), "Weekly submission failed");
        check(inv.countItem(ingredient) == 1 && WeeklyTasks.view(player).done(row),
            "Weekly submission should consume exactly " + count + " across both stacks");
        inv.setItem(17, new ItemStack(ingredient, count));
        reject(player, row, week, "stale");
        inv.setItem(17, ItemStack.EMPTY);
        inv.setItem(32, ItemStack.EMPTY);
    }

    private static void submitBoth(ServerPlayer player, WeeklyView initial) {
        submit(player, WeeklyView.MATERIAL, item("teyvatdelight:" + initial.material()), 16);
        progress(player, 1, 10, false);
        submit(player, WeeklyView.SPECIALTY, item("teyvatdelight:" + initial.specialty()), 5);
        progress(player, 3, 30, false);
        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
    }

    private static ItemStack shopSpecialty(ServerPlayer player, WeeklyView initial) {
        var shop = ShopDefinitions.get("daily_shop");
        check(shop != null, "Missing daily shop");
        var offer = shop.offer("specialty_sale");
        check(offer != null, "Missing native daily specialty offer");
        check(item(initial.prize()).getDefaultInstance().is(TeyvatTags.Items.TEYVAT_SPECIALTIES)
                && CommissionConfig.itemChoices(offer.goods().pool()).stream().anyMatch(c -> c.id().equals(initial.prize())),
            "Weekly prize outside the daily specialty pool: " + initial.prize());
        var view = WeeklyTasks.view(player);
        check(view.material().equals(initial.material()) && view.specialty().equals(initial.specialty()) && view.prize().equals(initial.prize()),
            "Reopening weekly tasks rerolled the request or prize");
        return KatheryneData.get(player.server).stores.products(player, shop, offer).getFirst().icon().copy();
    }

    private static void earnAndClaim(ServerPlayer player, WeeklyView initial) throws Exception {
        for (int i = 0; i < 4; i++) WeeklyTasks.dailyComplete(player);
        for (int i = 0; i < 9; i++) WeeklyTasks.onPot(player);
        progress(player, 3, 30, false);
        WeeklyTasks.dailyComplete(player);
        progress(player, 6, 60, false);
        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
        WeeklyTasks.onPot(player);
        progress(player, 7, 70, false);
        WeeklyTasks.dailyComplete(player);
        WeeklyTasks.onPot(player);
        progress(player, 7, 70, false);

        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
        WeeklyClockTests.credit(player, 7_200_000L);
        progress(player, 10, 100, false);

        var inv = player.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            if (inv.getItem(i).isEmpty()) inv.setItem(i, new ItemStack(Items.STONE, 64));
        }
        reject(player, WeeklyView.CLAIM, initial.week(), "full");
        // Some currency fits, but not the whole bundle. No slot may be written on rejection.
        inv.setItem(35, ItemStack.EMPTY);
        reject(player, WeeklyView.CLAIM, initial.week(), "full");
        progress(player, 10, 100, false);
        inv.clearContent();
        reject(player, WeeklyView.CLAIM, initial.week() - 7, "stale");
        check("success".equals(WeeklyTasks.act(player, WeeklyView.CLAIM, Long.toString(initial.week()))),
            "Valid weekly claim failed");
        progress(player, 10, 160, true);
        check(inv.countItem(item("teyvatdelight:mora")) == 100 && inv.countItem(item(initial.prize())) == 10,
            "Claim did not give the advertised mora and specialty");
        reject(player, WeeklyView.CLAIM, initial.week(), "stale");

        for (int i = 0; i < 4; i++) WeeklyTasks.onInvader(player);
        progress(player, 10, 160, true);
        WeeklyTasks.onInvader(player);
        progress(player, 12, 180, true);
        WeeklyTasks.onInvader(player);
        progress(player, 12, 180, true);
        reject(player, WeeklyView.CLAIM, initial.week(), "stale");
    }

    static void run(ServerLevel level) throws Exception {
        var first = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-prize-a"));
        var second = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-prize-b"));
        var a = WeeklyTasks.view(first);
        var b = WeeklyTasks.view(second);
        var dailyA = shopSpecialty(first, a);
        var dailyB = shopSpecialty(second, b);
        submitBoth(first, a);
        progress(second, 0, 0, false);
        submitBoth(second, b);
        earnAndClaim(first, a);
        progress(second, 3, 30, false);
        earnAndClaim(second, b);
        progress(first, 12, 180, true);
        check(ItemStack.matches(dailyA, shopSpecialty(first, a)) && ItemStack.matches(dailyB, shopSpecialty(second, b)),
            "Weekly actions changed daily shop rolls");
        System.out.println("[CIR test] 10 points, immediate rewards, full bags, one claim per UUID, specialty pool passed");
    }
}
