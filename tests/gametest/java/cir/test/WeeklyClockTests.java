package cir.test;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.WeeklyTasks;
import cir.dailyshop.WeeklyView;
import com.google.gson.Gson;
import com.google.gson.JsonParser;
import com.guoche.teyvatdelight.api.TeyvatTags;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.mojang.authlib.GameProfile;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.DimensionDataStorage;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.common.util.FakePlayer;

final class WeeklyClockTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new IllegalStateException(message);
    }

    private static Object field(Object instance, String key) throws Exception {
        Class<?> owner = instance == null ? WeeklyTasks.class : instance.getClass();
        var field = owner.getDeclaredField(key);
        field.setAccessible(true);
        return field.get(instance);
    }

    private static long reset(LocalDate date, ZoneId zone) {
        return date.atTime(4, 0).atZone(zone).toInstant().toEpochMilli();
    }

    private static void calendar() throws Exception {
        var period = WeeklyTasks.class.getDeclaredMethod("period", long.class, ZoneId.class);
        period.setAccessible(true);
        for (String name : new String[]{"Asia/Shanghai", "America/New_York", "Europe/Berlin"}) {
            ZoneId zone = ZoneId.of(name);
            for (LocalDate monday : new LocalDate[]{LocalDate.of(2026, 3, 9), LocalDate.of(2026, 10, 26)}) {
                long start = reset(monday, zone);
                Object previous = period.invoke(null, start - 1L, zone);
                Object current = period.invoke(null, start, zone);
                Object tuesday = period.invoke(null, reset(monday.plusDays(1), zone), zone);
                check((long) field(previous, "end") == start && (long) field(previous, "week") == monday.minusWeeks(1).toEpochDay(),
                    "Wrong previous week in " + name);
                check((long) field(current, "week") == monday.toEpochDay() && (long) field(current, "start") == start
                    && (long) field(current, "nextDay") == reset(monday.plusDays(1), zone)
                    && (long) field(current, "end") == reset(monday.plusWeeks(1), zone), "Wrong week boundary in " + name);
                check((long) field(tuesday, "week") == monday.toEpochDay()
                    && (long) field(tuesday, "day") == monday.plusDays(1).toEpochDay(), "Premature weekly reset");
            }
        }
    }

    static void credit(ServerPlayer player, long ms) throws Exception {
        // Synthetic wall time inside the current week. Never change the JVM or OS clock.
        var ledger = ledger(player.serverLevel());
        var method = WeeklyTasks.class.getDeclaredMethod("active", ServerPlayer.class, long.class, long.class, long.class);
        method.setAccessible(true);
        long start = (long) field(field(ledger, "period"), "start");
        method.invoke(null, player, start + 86400000L, 0L, ms);
    }

    @SuppressWarnings("unchecked")
    private static WeeklyTasks ledger(ServerLevel level) throws Exception {
        var factory = (SavedData.Factory<WeeklyTasks>) field(null, "FACTORY");
        return level.getServer().overworld().getDataStorage().get(factory, "cir_daily_shop_weekly");
    }

    private static void allSeven(ServerLevel level) throws Exception {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-all"));
        var first = WeeklyTasks.view(player);
        var gems = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        String week = Long.toString(first.week());
        credit(player, 7199999L);
        check("stale".equals(WeeklyTasks.act(player, WeeklyView.claimAction(WeeklyView.TWO_HOURS), week))
            && player.getInventory().countItem(gems) == 0, "Premature two-hour reward");
        credit(player, 1L);
        check(player.getInventory().countItem(gems) == 0 && WeeklyTasks.view(player).points() == 3, "Two-hour threshold");
        credit(player, 14399999L);
        check("stale".equals(WeeklyTasks.act(player, WeeklyView.claimAction(WeeklyView.SIX_HOURS), week))
            && player.getInventory().countItem(gems) == 0 && WeeklyTasks.view(player).progress(5) == 120, "Premature six hours");
        credit(player, 1L);
        credit(player, 20000L);
        check(player.getInventory().countItem(gems) == 0 && WeeklyTasks.view(player).points() == 8, "Six-hour threshold");
        for (int i = 0; i < 10; i++) {
            WeeklyTasks.onPot(player);
            WeeklyTasks.dailyComplete(player);
            WeeklyTasks.onInvader(player);
        }
        var inv = player.getInventory();
        inv.setItem(24, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:" + first.material())), 16));
        inv.setItem(25, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:" + first.specialty())), 5));
        WeeklyTasks.act(player, WeeklyView.MATERIAL, week);
        WeeklyTasks.act(player, WeeklyView.SPECIALTY, week);
        var card = BlackGoldCard.CARD.get();
        var refresh = BlackGoldCard.SHOP_REFRESH.get();
        check(WeeklyTasks.view(player).points() == 17 && inv.countItem(gems) == 0 && inv.countItem(card) == 0
            && inv.countItem(refresh) == 0,
            "Automatic payout on completion");
        check("success".equals(WeeklyTasks.act(player, WeeklyView.CLAIM, week))
            && inv.countItem(gems) == 160 && inv.countItem(card) == 1 && inv.countItem(refresh) == 0,
            "Weekly bundle should be available independently of row claims");
        for (int row = WeeklyView.ROWS - 1; row >= 0; row--) WeeklyRewardTests.claim(player, row);
        check(inv.countItem(gems) == 330 && inv.countItem(card) == 1
            && inv.countItem(BlackGoldCard.RESET.get()) == 1 && inv.countItem(refresh) == 10, "Combined weekly payout");
        System.out.println("[CIR test] All seven missions, 17 points, 170 + 160 Primogems and 10 shop refresh cards passed");
    }

    private static void ingredients(ServerLevel level) throws Exception {
        var expected = java.util.Set.of("salt", "pepper", "cheese", "sausage", "jam");
        var seen = new java.util.HashSet<String>();
        for (int i = 0; i < 100 && seen.size() < expected.size(); i++) {
            // GameTest worlds retain weekly progress across runs. Use a fresh ledger entry.
            var id = UUID.randomUUID();
            var player = new FakePlayer(level, new GameProfile(id, "weekly-" + i));
            var view = WeeklyTasks.view(player);
            String request = view.material();
            if (!seen.add(request)) continue;
            String wrong = request.equals("salt") ? "jam" : "salt";
            var inv = player.getInventory();
            var wrongItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:" + wrong));
            var rightItem = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:" + request));
            String week = Long.toString(view.week());
            inv.setItem(3, new ItemStack(wrongItem, 16));
            String rejected = WeeklyTasks.act(player, WeeklyView.MATERIAL, week);
            check("missing".equals(rejected) && inv.countItem(wrongItem) == 16 && WeeklyTasks.view(player).points() == 0,
                "Expected missing for " + wrong + " instead of " + request + ", got " + rejected);
            inv.setItem(6, new ItemStack(rightItem, 16));
            check(WeeklyTasks.act(player, WeeklyView.MATERIAL, week).isEmpty()
                && inv.countItem(rightItem) == 0 && inv.countItem(wrongItem) == 16
                && WeeklyTasks.view(player).points() == 1, "Incorrect ingredient payment " + request);
            inv.setItem(6, new ItemStack(rightItem, 16));
            check("stale".equals(WeeklyTasks.act(player, WeeklyView.MATERIAL, week))
                && inv.countItem(rightItem) == 16 && WeeklyTasks.view(player).points() == 1,
                "Repeat payment accepted for " + request);
        }
        check(seen.equals(expected), "Not all ingredients reachable " + seen);
        System.out.println("[CIR test] Five weekly ingredients, exact IDs and counts passed");
    }

    private static void menu(ServerLevel level) throws Exception {
        var npc = (KatheryneEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("teyvatdelight:katheryne")).create(level);
        var first = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "menu-one"));
        var second = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "menu-two"));
        npc.setPos(first.position());
        second.setPos(first.position());
        var salt = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:" + WeeklyTasks.view(first).material()));
        var gems = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:primogem"));
        first.getInventory().setItem(0, new ItemStack(salt, 16));
        var a = new KatheryneMenu(1, first.getInventory(), first, npc);
        var b = new KatheryneMenu(2, second.getInventory(), second, npc);
        first.containerMenu = a;
        second.containerMenu = b;
        a.sendSnapshot();
        b.sendSnapshot();
        String json = (String) field(a, "lastCommissions");
        check(new Gson().fromJson(json, CommissionBook.Snapshot.class) != null, "Parent commission snapshot");
        var snapshot = WeeklyView.read(json);
        var aa = snapshot.cirWeekly();
        check(snapshot.cirLockTime() > 0 && aa.weekEndsAt() == reset(
            LocalDate.ofEpochDay(aa.week()).plusWeeks(1), ZoneId.systemDefault()),
            "Missing server clock or weekly deadline on the missions page");
        var bb = WeeklyView.read((String) field(b, "lastCommissions")).cirWeekly();
        check(aa.materialCount() == 16 && bb.materialCount() == 0, "Shared NPC leaked weekly data");
        long revision = (long) field(a, "frame");
        String week = Long.toString(aa.week());
        a.handleAction(second, WeeklyView.ACTION, WeeklyView.MATERIAL, revision, week);
        a.handleAction(first, WeeklyView.ACTION, WeeklyView.MATERIAL, revision - 1, week);
        check(first.getInventory().countItem(salt) == 16, "Bad sender or revision accepted");
        a.handleAction(first, WeeklyView.ACTION, WeeklyView.MATERIAL, (long) field(a, "frame"), week);
        a.handleAction(first, WeeklyView.ACTION, WeeklyView.MATERIAL, (long) field(a, "frame"), week);
        String readySnapshot = (String) field(a, "lastCommissions");
        var ready = WeeklyView.read(readySnapshot).cirWeekly();
        check(first.getInventory().countItem(gems) == 0 && first.getInventory().countItem(salt) == 0
            && ready.materialPaid() && !ready.rewardClaimed(WeeklyView.MATERIAL)
            && WeeklyTasks.view(second).points() == 0, "Menu submission was not single-use and private");
        // The previous server never included the mask and has already awarded this delivery.
        var oldSnapshot = JsonParser.parseString(readySnapshot).getAsJsonObject();
        oldSnapshot.getAsJsonObject("cirWeekly").remove("earnedMask");
        oldSnapshot.getAsJsonObject("cirWeekly").remove("specialtyRerolled");
        oldSnapshot.getAsJsonObject("cirWeekly").remove("weekEndsAt");
        oldSnapshot.remove("cirLockTime");
        var compat = WeeklyView.read(oldSnapshot.toString()).cirWeekly();
        check(compat.weekEndsAt() == 0 && compat.hoursLeft() == ready.hoursLeft(), "Legacy weekly timer");
        check(compat.rewardClaimed(WeeklyView.MATERIAL) && !compat.rewardClaimed(WeeklyView.SPECIALTY),
            "Wrong claim state when connected to the previous build");
        check(!compat.canRerollSpecialty() && compat.actionId().equals(ready.actionId()),
            "A legacy server snapshot exposed an unsupported reroll action or changed the submission key");
        int reward = WeeklyView.claimAction(WeeklyView.MATERIAL);
        a.handleAction(second, WeeklyView.ACTION, reward, (long) field(a, "frame"), week);
        a.handleAction(first, WeeklyView.ACTION, reward, revision, week);
        check(first.getInventory().countItem(gems) == 0 && second.getInventory().countItem(gems) == 0,
            "Menu accepted a stale or foreign claim");
        long current = (long) field(a, "frame");
        a.handleAction(first, WeeklyView.ACTION, reward, current, week);
        check(first.getInventory().countItem(gems) == 10
            && WeeklyView.read((String) field(a, "lastCommissions")).cirWeekly().rewardClaimed(WeeklyView.MATERIAL),
            "Claim did not update the weekly snapshot");
        a.handleAction(first, WeeklyView.ACTION, reward, current, week);
        a.handleAction(first, WeeklyView.ACTION, reward, (long) field(a, "frame"), week);
        check(first.getInventory().countItem(gems) == 10 && !WeeklyTasks.view(second).rewardClaimed(WeeklyView.MATERIAL),
            "Repeated menu click issued a reward twice or leaked across UUIDs");
        specialtyReroll(a, npc, first, second);
    }

    @SuppressWarnings("unchecked")
    private static void specialtyReroll(KatheryneMenu menu, KatheryneEntity npc, ServerPlayer player,
                                        ServerPlayer other) throws Exception {
        int reroll = WeeklyView.REROLL_SPECIALTY;
        int row = WeeklyView.SPECIALTY;
        var neighbor = WeeklyTasks.view(other);
        var inventory = player.getInventory();
        var original = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:" + WeeklyTasks.view(player).specialty()));
        inventory.setItem(1, new ItemStack(original, 5));
        inventory.setItem(2, new ItemStack(BlackGoldCard.SHOP_REFRESH.get()));
        inventory.setItem(3, new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:mora")), 10));
        var slots = inventory.items.stream().map(ItemStack::copy).toList();
        menu.sendSnapshot();
        var before = WeeklyView.read((String) field(menu, "lastCommissions")).cirWeekly();
        check(before.canRerollSpecialty() && before.progress(row) == 5 && !before.done(row),
            "An unsubmitted stack must not block the specialty reroll");
        long revision = (long) field(menu, "frame");
        menu.handleAction(other, WeeklyView.ACTION, reroll, revision, before.actionId());
        menu.handleAction(player, WeeklyView.ACTION, reroll, revision - 1, before.actionId());
        check(WeeklyTasks.view(player).equals(before), "Foreign or stale menu action rerolled the specialty");
        menu.handleAction(player, WeeklyView.ACTION, reroll, (long) field(menu, "frame"), before.actionId());
        var reply = WeeklyView.read((String) field(menu, "lastCommissions"));
        var after = reply.cirWeekly();
        var replacement = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:" + after.specialty()));
        check("rerolled".equals(reply.cirWeeklyNotice()) && !after.canRerollSpecialty()
                && Boolean.TRUE.equals(after.specialtyRerolled()) && after.actionId().equals(before.actionId() + "/r")
                && replacement != original && replacement.getDefaultInstance().is(TeyvatTags.Items.TEYVAT_SPECIALTIES)
                && after.progress(row) == 0 && !after.done(row), "Menu did not swap the weekly specialty exactly once");
        check(after.material().equals(before.material()) && after.prize().equals(before.prize())
                && after.rewardClaimed(WeeklyView.MATERIAL) && after.points() == before.points()
                && WeeklyTasks.view(other).equals(neighbor), "Reroll changed other progress, prize or player");
        for (int i = 0; i < slots.size(); i++) {
            check(ItemStack.matches(slots.get(i), inventory.getItem(i)), "Free reroll changed slot " + i);
        }

        var storage = player.serverLevel().getServer().overworld().getDataStorage();
        var live = ledger(player.serverLevel());
        var factory = (SavedData.Factory<WeeklyTasks>) field(null, "FACTORY");
        var saved = live.save(new CompoundTag(), player.registryAccess());
        // An existing weekly save predating the flag still has a free attempt.
        saved.getList("Players", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
            .filter(tag -> tag.getUUID("Player").equals(other.getUUID())).findFirst().orElseThrow()
            .remove("SpecialtyRerolled");
        try {
            storage.set("cir_daily_shop_weekly", factory.deserializer().apply(saved, player.registryAccess()));
            var reopened = new KatheryneMenu(3, inventory, player, npc);
            player.containerMenu = reopened;
            reopened.sendSnapshot();
            check(WeeklyView.read((String) field(reopened, "lastCommissions")).cirWeekly().equals(after)
                    && WeeklyTasks.view(other).canRerollSpecialty(), "Reload or menu reopen changed the reroll allowance");
            // Both stacks are available. A queued click for the previous target must consume neither.
            inventory.setItem(4, new ItemStack(replacement, 5));
            check("stale".equals(WeeklyTasks.act(player, reroll, before.actionId()))
                    && "stale".equals(WeeklyTasks.act(player, reroll, after.actionId()))
                    && "stale".equals(WeeklyTasks.act(player, row, before.actionId()))
                    && inventory.countItem(original) == 5 && inventory.countItem(replacement) == 5,
                "Replay rerolled twice or submitted another item");
            check(WeeklyTasks.act(player, row, after.actionId()).isEmpty()
                    && inventory.countItem(original) == 5 && inventory.countItem(replacement) == 0,
                "Updated specialty submission consumed the wrong stack");
            WeeklyRewardTests.claim(player, row);

            var requested = BuiltInRegistries.ITEM.get(ResourceLocation.parse("teyvatdelight:" + neighbor.specialty()));
            other.getInventory().setItem(0, new ItemStack(requested, 5));
            check(WeeklyTasks.act(other, row, neighbor.actionId()).isEmpty()
                    && !WeeklyTasks.view(other).canRerollSpecialty()
                    && "stale".equals(WeeklyTasks.act(other, reroll, neighbor.actionId())),
                "Submitted specialty was replaceable before reward collection");
            WeeklyRewardTests.claim(other, row);
            check("stale".equals(WeeklyTasks.act(other, reroll, neighbor.actionId())), "Claimed specialty rerolled");

            WeeklyTasks.resetWeek(player);
            var fresh = WeeklyTasks.view(player);
            check(fresh.canRerollSpecialty() && "stale".equals(WeeklyTasks.act(player, reroll, after.actionId()))
                    && "rerolled".equals(WeeklyTasks.act(player, reroll, fresh.actionId()))
                    && !WeeklyTasks.view(player).canRerollSpecialty() && WeeklyTasks.view(other).rewardClaimed(row),
                "Personal reset failed to renew a single private specialty reroll");
        } finally {
            storage.set("cir_daily_shop_weekly", live);
        }
        System.out.println("[CIR test] Weekly specialty reroll, stale packets, UUID isolation, reload and reset passed");
    }

    @SuppressWarnings("unchecked")
    private static void claimMigration(ServerLevel level) throws Exception {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-upgrade"));
        String week = Long.toString(WeeklyTasks.view(player).week());
        for (int i = 0; i < 10; i++) {
            WeeklyTasks.onPot(player);
            WeeklyTasks.dailyComplete(player);
        }
        credit(player, 7_200_000L);
        WeeklyRewardTests.claim(player, 1);
        var live = ledger(level);
        var storage = level.getServer().overworld().getDataStorage();
        var factory = (SavedData.Factory<WeeklyTasks>) field(null, "FACTORY");
        var saved = live.save(new CompoundTag(), level.registryAccess());
        var row = saved.getList("Players", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
            .filter(tag -> tag.getUUID("Player").equals(player.getUUID())).findFirst().orElseThrow();
        check(row.contains("EarnedMask", Tag.TAG_INT), "Missing per-mission claim flags in the save");
        try {
            // A current save can contain both completed-but-unclaimed and claimed rows.
            storage.set("cir_daily_shop_weekly", factory.deserializer().apply(saved.copy(), level.registryAccess()));
            var pending = WeeklyTasks.view(player);
            check(pending.points() == 7 && pending.rewardClaimed(1) && !pending.rewardClaimed(0)
                && !pending.rewardClaimed(WeeklyView.TWO_HOURS), "Pending rewards lost after reload");
            check("stale".equals(WeeklyTasks.act(player, WeeklyView.claimAction(1), week)), "Reload revived a paid reward");
            WeeklyRewardTests.claim(player, WeeklyView.TWO_HOURS);
            var paid = ledger(level).save(new CompoundTag(), level.registryAccess());
            storage.set("cir_daily_shop_weekly", factory.deserializer().apply(paid, level.registryAccess()));
            check("stale".equals(WeeklyTasks.act(player, WeeklyView.claimAction(WeeklyView.TWO_HOURS), week))
                    && player.getInventory().countItem(BlackGoldCard.SHOP_REFRESH.get()) == 1,
                "Reload revived a paid shop refresh card");

            // Both the initial unversioned builds and the later format-1 betas start fresh.
            for (int oldFormat : new int[]{0, 1}) {
                if (oldFormat == 0) saved.remove("WeeklyFormat");
                else saved.putInt("WeeklyFormat", oldFormat);
                storage.set("cir_daily_shop_weekly", factory.deserializer().apply(saved, level.registryAccess()));
                var fresh = WeeklyTasks.view(player);
                check(fresh.points() == 0 && !fresh.claimed() && fresh.minutes() == 0, "Beta ledger not reset");
                for (int i = 0; i < WeeklyView.ROWS; i++) {
                    check(!fresh.rewardClaimed(i), "Beta claim flag survived " + i);
                    check("stale".equals(WeeklyTasks.act(player, WeeklyView.claimAction(i), week)), "Beta reward survived " + i);
                }
            }
        } finally {
            storage.set("cir_daily_shop_weekly", live);
        }
        System.out.println("[CIR test] Pending rewards survived reload, unversioned and beta-3 weekly progress cleared once");
    }

    @SuppressWarnings("unchecked")
    private static void resetBoundary(ServerLevel level) throws Exception {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "weekly-reset"));
        credit(player, 7_200_000L);
        WeeklyTasks.resetWeek(player);
        var current = WeeklyTasks.view(player);
        var storage = level.getServer().overworld().getDataStorage();
        var live = ledger(level);
        var factory = (SavedData.Factory<WeeklyTasks>) field(null, "FACTORY");
        var saved = live.save(new CompoundTag(), level.registryAccess());
        var row = saved.getList("Players", Tag.TAG_COMPOUND).stream().map(CompoundTag.class::cast)
            .filter(tag -> tag.getUUID("Player").equals(player.getUUID())).findFirst().orElseThrow();
        check(row.getLong("CycleWeek") == current.cycleWeek() && row.getLong("ResetAt") > 0,
            "Missing reset boundary in weekly save");
        long start = (long) field(field(live, "period"), "start");
        long end = (long) field(field(live, "period"), "end");
        // Use an isolated copy to simulate a probe straddling a reset and the next real Monday.
        row.putLong("ResetAt", start + 180_000L);
        var isolated = factory.deserializer().apply(saved, level.registryAccess());
        try {
            storage.set("cir_daily_shop_weekly", isolated);
            check(WeeklyTasks.view(player).equals(current), "Reset target or claim id lost on reload");
            var active = WeeklyTasks.class.getDeclaredMethod("active", ServerPlayer.class, long.class, long.class, long.class);
            active.setAccessible(true);
            active.invoke(null, player, start + 270_000L, 30_000L, 120_000L);
            check(WeeklyTasks.view(player).minutes() == 1, "Counted activity from before reset");
            var refresh = WeeklyTasks.class.getDeclaredMethod("refresh", long.class);
            refresh.setAccessible(true);
            refresh.invoke(isolated, end);
            check((long) field(isolated, "week") == current.week() + 7
                && ((Map<?, ?>) field(isolated, "players")).isEmpty(), "Preview carried over into the real next week");
        } finally {
            storage.set("cir_daily_shop_weekly", live);
        }
    }

    @SuppressWarnings("unchecked")
    private static void reload(ServerLevel level) throws Exception {
        var server = level.getServer();
        var factory = (SavedData.Factory<WeeklyTasks>) field(null, "FACTORY");
        String key = "cir_daily_shop_weekly";
        var data = server.overworld().getDataStorage();
        var before = data.get(factory, key).save(new CompoundTag(), level.registryAccess());
        data.save();
        net.neoforged.neoforge.common.IOUtilities.waitUntilIOWorkerComplete();
        var folder = server.getWorldPath(LevelResource.ROOT).resolve("data");
        var disk = new DimensionDataStorage(folder.toFile(), server.getFixerUpper(), level.registryAccess());
        var loaded = disk.get(factory, key);
        check(loaded != null && ((Map<?, ?>) field(field(loaded, "sessions"), "queue")).isEmpty(), "Weekly save missing or kept sessions");
        var after = loaded.save(new CompoundTag(), level.registryAccess());
        var players = before.getList("Players", 10);
        var rows = after.getList("Players", 10);
        check(after.getLong("Week") == before.getLong("Week") && !players.isEmpty() && players.size() == rows.size()
            && rows.containsAll(players), "Weekly ledger changed on reload");
    }

    static void run(ServerLevel level) throws Exception {
        calendar();
        allSeven(level);
        ingredients(level);
        ActiveTimeTests.run(level);
        menu(level);
        claimMigration(level);
        resetBoundary(level);
        reload(level);
        System.out.println("[CIR test] Katheryne per-viewer snapshots, actions and disk reload passed");
    }
}
