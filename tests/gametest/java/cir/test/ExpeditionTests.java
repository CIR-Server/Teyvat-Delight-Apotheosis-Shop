package cir.test;

import cir.dailyshop.Expeditions;
import cir.dailyshop.GuildView;
import cir.dailyshop.GuildView.Trip;
import com.mojang.authlib.GameProfile;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;

public final class ExpeditionTests {
    private static final long HOUR = 3_600_000L;

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    private static long reset(LocalDate day) {
        return day.atTime(4, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
    }

    private static List<Trip> offers(GuildView view, LocalDate day) {
        var today = view.trips().stream().filter(t -> t.day() == day.toEpochDay()).toList();
        check(view.nextReset() == reset(day.plusDays(1)), "Expedition reset must follow server-local 04:00");
        check(today.size() == 6 && today.stream().filter(Trip::rare).count() == 3,
            "Expected three ordinary products and three specialties");
        check(today.stream().map(Trip::product).distinct().count() == 6
            && today.stream().allMatch(t -> t.finish() == 0 && GuildView.item(t.product()) != Items.AIR),
            "Duplicate, missing or unavailable expedition product");
        return today;
    }

    private static Trip find(GuildView view, Trip trip) {
        return view.trips().stream().filter(t -> t.key().equals(trip.key())).findFirst().orElseThrow();
    }

    private static Expeditions reload(Expeditions data, ServerLevel level) {
        var tag = data.save(new CompoundTag(), level.registryAccess());
        return Expeditions.load(tag.copy(), level.registryAccess());
    }

    public static void run(ServerLevel level) {
        // An isolated ledger and synthetic timestamps avoid changing the world clock or live player progress.
        var data = new Expeditions();
        var profile = new GameProfile(UUID.randomUUID(), "test-trip");
        var player = new FakePlayer(level, profile);
        var peer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "other-trip"));
        LocalDate day = LocalDate.of(2027, 1, 16);
        long boundary = reset(day), now = boundary - 1;
        var view = data.apply(player, now, 0, "", null);
        var old = offers(view, day.minusDays(1));
        Trip common = old.stream().filter(t -> !t.rare()).findFirst().orElseThrow();
        Trip rare = old.stream().filter(Trip::rare).findFirst().orElseThrow();
        Trip unused = old.stream().filter(t -> !t.rare() && !t.equals(common)).findFirst().orElseThrow();

        var one = data.apply(player, now, GuildView.SEND, common.key(), view);
        check("started".equals(one.notice()) && one.occupied() == 1 && data.isDirty()
            && find(one, common).finish() == now + 12 * HOUR, "Ordinary expedition duration or save flag");
        var repeat = data.apply(player, now, GuildView.SEND, common.key(), view);
        check(repeat.occupied() == 1 && !"started".equals(repeat.notice()), "Repeated send succeeded");
        var both = data.apply(player, now, GuildView.SEND, rare.key(), repeat);
        check("started".equals(both.notice()) && both.occupied() == 2
            && find(both, rare).finish() == now + 20 * HOUR, "Specialty expedition duration");
        var busy = data.apply(player, now, GuildView.SEND, unused.key(), both);
        check("busy".equals(busy.notice()) && busy.occupied() == 2, "A third expedition was accepted");
        check(data.apply(peer, now, 0, "", null).occupied() == 0, "Shared expedition slots across players");

        data = reload(data, level);
        player = new FakePlayer(level, profile);
        var next = data.apply(player, boundary, 0, "", null);
        var today = offers(next, day);
        check(next.occupied() == 2 && find(next, common).equals(find(both, common))
            && find(next, rare).equals(find(both, rare)), "Rollover or relog lost a running trip");

        long due = now + 12 * HOUR;
        var product = GuildView.item(common.product());
        var early = data.apply(player, due - 1, GuildView.CLAIM, common.key(), next);
        check(early.occupied() == 2 && player.getInventory().countItem(product) == 0, "Early expedition payout");
        var unauthorized = data.apply(peer, due, GuildView.CLAIM, common.key(), next);
        check(unauthorized.occupied() == 0 && peer.getInventory().countItem(product) == 0,
            "Another player claimed an active trip using a copied menu");
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.items.size(); i++) inventory.setItem(i, new ItemStack(Items.STONE, 64));
        var full = data.apply(player, due, GuildView.CLAIM, common.key(), early);
        check("full".equals(full.notice()) && full.occupied() == 2 && find(full, common).ready(due)
            && inventory.countItem(product) == 0, "Full inventory lost or duplicated an expedition");
        inventory.clearContent();
        data = reload(data, level);
        var paid = data.apply(player, due, GuildView.CLAIM, common.key(), null);
        int count = inventory.countItem(product);
        check("reward".equals(paid.notice()) && paid.occupied() == 1 && data.isDirty()
            && count >= 3 && count <= 8 && paid.quantity() == count && common.product().equals(paid.product()),
            "Ordinary reward was not delivered exactly once after freeing space");
        data = reload(data, level);
        var duplicate = data.apply(player, due, GuildView.CLAIM, common.key(), full);
        check("stale".equals(duplicate.notice()) && duplicate.occupied() == 1 && inventory.countItem(product) == count,
            "Replayed claim paid out after a reload");
        check("stale".equals(data.apply(player, due, GuildView.SEND, unused.key(), view).notice()),
            "Yesterday's unstarted offer was accepted");
        check(offers(data.apply(player, due, 0, "", null), day).equals(today), "Daily offers rerolled on load");

        long finish = now + 20 * HOUR;
        var specialty = GuildView.item(rare.product());
        var claim = data.apply(player, finish, GuildView.CLAIM, rare.key(), null);
        int amount = inventory.countItem(specialty);
        boolean success = "reward".equals(claim.notice()) && amount >= 1 && amount <= 4
            && amount == claim.quantity() && rare.product().equals(claim.product());
        boolean failed = "failed".equals(claim.notice()) && amount == 0;
        check(claim.occupied() == 0 && (success || failed), "Invalid specialty reward or failure result");
        var replay = data.apply(player, finish, GuildView.CLAIM, rare.key(), next);
        check("stale".equals(replay.notice()) && inventory.countItem(specialty) == amount,
            "Specialty outcome could be claimed or rerolled twice");

        Trip fresh = today.stream().filter(t -> !t.rare()).findFirst().orElseThrow();
        var sent = data.apply(player, finish, GuildView.SEND, fresh.key(), replay);
        check("started".equals(sent.notice()) && sent.occupied() == 1, "Claim did not free a slot");
        long later = reset(day.plusDays(3));
        data = reload(data, level);
        var unclaimed = data.apply(player, later, 0, "", null);
        check(unclaimed.occupied() == 1 && find(unclaimed, fresh).equals(find(sent, fresh))
            && find(unclaimed, fresh).ready(later), "Uncollected reward disappeared after multiple days offline");
        var collected = data.apply(player, later, GuildView.CLAIM, fresh.key(), unclaimed);
        check("reward".equals(collected.notice()) && collected.occupied() == 0,
            "Returning player could not collect a finished expedition");
    }
}
