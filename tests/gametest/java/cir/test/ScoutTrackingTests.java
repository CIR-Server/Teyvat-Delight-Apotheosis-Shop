package cir.test;

import cir.dailyshop.GuildScout;
import cir.dailyshop.GuildView;
import cir.dailyshop.WeeklyView;
import cir.dailyshop.ScoutTracking;
import cir.dailyshop.ScoutTracking.Request;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneEntity;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.mobs.types.Invader;
import java.util.ArrayList;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.MobDespawnEvent;

public final class ScoutTrackingTests {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    // Read the same serialized snapshot as GuildDialog, including the interim loading state.
    private static GuildView.Report report(KatheryneMenu menu) throws Exception {
        var data = KatheryneMenu.class.getDeclaredField("lastCommissions");
        data.setAccessible(true);
        return WeeklyView.read((String) data.get(menu)).cirGuild().report();
    }

    private static GuildView.Report scout(ServerPlayer p, KatheryneEntity npc, GuildView.Report cached) throws Exception {
        var menu = new KatheryneMenu(1, p.getInventory(), p, npc);
        p.containerMenu = menu;
        menu.sendSnapshot();
        var status = report(menu);
        check(!status.scanning() && status.rows().isEmpty()
            && status.until() == (cached == null ? 0 : cached.until()), "Guild opening lost cooldown or started a scan");
        var frame = KatheryneMenu.class.getDeclaredField("frame");
        frame.setAccessible(true);
        menu.handleAction(p, GuildView.SCOUT, 0, frame.getLong(menu), "");
        var result = report(menu);
        if (cached != null) {
            check(result.equals(cached), "Reopening during cooldown rescanned or changed the original snapshot");
            return result;
        }
        check(result.scanning() && result.until() == 0 && result.rows().isEmpty(), "Missing in-progress snapshot");
        var advance = GuildScout.class.getDeclaredMethod("advance", ServerLevel.class);
        advance.setAccessible(true);
        for (int i = 0; i < 128 && result.scanning(); ++i) {
            advance.invoke(null, p.serverLevel());
            menu.broadcastChanges();
            result = report(menu);
        }
        var json = KatheryneMenu.class.getDeclaredField("lastCommissions");
        json.setAccessible(true);
        check("scanned".equals(WeeklyView.read((String) json.get(menu)).cirGuild().notice()),
            "Completed snapshot retained the loading notice");
        check(!result.scanning() && result.until() == p.level().getGameTime() + 6000,
            "Missing completed scan or incorrect five-minute cooldown");
        return result;
    }

    private static int expectedColor(Mob mob) {
        if (mob.getType() == EntityType.WITHER) return 0xffff0000;
        var id = ResourceLocation.parse(mob.getPersistentData().getString(Invader.RARITY_KEY));
        var rarity = RarityRegistry.INSTANCE.getValue(id);
        check(rarity != null, "Test rarity missing: " + id);
        return 0xff000000 | rarity.color().getValue();
    }

    private static void mark(ServerPlayer p, Mob mob, long now) {
        var update = ScoutTracking.request(p, new Request(mob.getUUID(), 1), now);
        check(update.state() == 1 && update.pos().equals(mob.blockPosition()) && update.color() == expectedColor(mob)
            && update.id().equals(mob.getUUID()) && update.dimension().equals(p.level().dimension().location()),
            "Scout marker did not match a loaded target: " + update);
    }

    private static int balance(ServerPlayer p) {
        return p.getInventory().countItem(GuildView.item("mora"));
    }

    private static void upgrade(ServerPlayer p, Mob mob, long now) {
        int before = balance(p);
        var update = ScoutTracking.request(p, new Request(mob.getUUID(), 2), now);
        check(update.state() == 2 && balance(p) == before - 5 && update.color() == expectedColor(mob)
            && update.pos().equals(mob.blockPosition()), "Tracking price, state, location or beam color: " + update);
    }

    public static void run(ServerLevel level) throws Exception {
        var p = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "scout-tracker"));
        var other = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "scout-viewer"));
        var npc = (KatheryneEntity) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("teyvatdelight:katheryne")).create(level);
        var origin = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 60).getCenter();
        p.setPos(origin);
        other.setPos(origin);
        npc.setPos(origin);
        var mobs = new ArrayList<Mob>();
        long now = level.getGameTime();
        var mora = GuildView.item("mora");
        try {
            String[] rarities = {"mythic", "epic", "rare", "uncommon", "common"};
            for (int i = 0; i < rarities.length; ++i) {
                var mob = EntityType.ZOMBIE.create(level);
                // Vertical offsets exercise the old radius limit without loading another chunk.
                mob.moveTo(origin.add(0, i == 0 ? -160 : 4 + i * 3, 0));
                mob.setNoAi(true);
                mobs.add(mob);
                check(level.addFreshEntity(mob), "Could not spawn scout target");
                mob.getPersistentData().putBoolean(Invader.BOSS_KEY, true);
                mob.getPersistentData().putString(Invader.RARITY_KEY, "apotheosis:" + rarities[i]);
            }
            var boss = EntityType.WITHER.create(level);
            boss.moveTo(origin.add(0, -180, 0));
            boss.setNoAi(true);
            mobs.add(boss);
            check(level.addFreshEntity(boss), "Could not spawn distant Wither");
            var target = mobs.getFirst();
            var start = new Request(target.getUUID(), 1);
            var pay = new Request(target.getUUID(), 2);
            check(ScoutTracking.request(p, start, now).state() == -1, "Marker allowed outside the guild");
            var first = scout(p, npc, null);
            check(first.rows().stream().anyMatch(row -> row.id().equals(target.getUUID()) && row.invader()
                && row.distance() == 160), "Missing long-range invader in the guild snapshot");
            check(first.rows().stream().anyMatch(row -> row.id().equals(boss.getUUID()) && !row.invader()
                && row.distance() == 180), "Missing long-range boss in the guild snapshot");
            check(ScoutTracking.request(other, start, now).state() == -1, "Another player used this scan");
            scout(other, npc, null);
            check(ScoutTracking.request(p, new Request(npc.getUUID(), 1), now).state() == -1,
                "Unscanned entity accepted");
            check(ScoutTracking.request(p, pay, now).state() == -1, "Paid without a normal marker");
            mark(p, target, now);
            p.getInventory().setItem(2, new ItemStack(mora, 2));
            check("track_funds".equals(ScoutTracking.request(p, pay, now).notice()) && balance(p) == 2,
                "Insufficient funds should leave the marker and inventory intact");
            target.moveTo(origin.add(0, -155, 0));
            p.containerMenu = p.inventoryMenu;
            scout(p, npc, first);
            check(ScoutTracking.poll(p, now + 100) == null, "Free marker followed the target");
            p.getInventory().setItem(40, new ItemStack(mora, 3));
            // A reopened guild or another page need not contain the marked row to authorize its upgrade.
            var savedMenu = p.containerMenu;
            var freshMenu = new KatheryneMenu(2, p.getInventory(), p, npc);
            p.containerMenu = freshMenu;
            freshMenu.sendSnapshot();
            check(report(freshMenu).rows().isEmpty(), "Fresh menu should carry only the cooldown");
            check(ScoutTracking.request(p, new Request(boss.getUUID(), 1), now + 200).state() == -1,
                "Fresh page allowed a new unscouted target");
            upgrade(p, target, now + 200);
            p.containerMenu = savedMenu;
            p.getInventory().setItem(0, new ItemStack(mora, 30));
            check(ScoutTracking.request(p, pay, now + 201).state() == -1
                && ScoutTracking.request(p, start, now + 202).state() == -1 && balance(p) == 30,
                "A replay reset tracking or charged a second time");
            var open = p.containerMenu;
            p.containerMenu = p.inventoryMenu;
            target.moveTo(origin.add(0, -150, 0));
            check(ScoutTracking.poll(p, now + 299) == null, "Premature location update");
            var update = ScoutTracking.poll(p, now + 300);
            check(update != null && update.state() == 2 && update.pos().equals(target.blockPosition())
                && update.color() == expectedColor(target) && update.notice().isEmpty()
                && ScoutTracking.poll(other, now + 300) == null, "Wrong tracking cadence, beam color or viewer");
            check("track_expired".equals(ScoutTracking.poll(p, now + 6000).notice()) && balance(p) == 30,
                "Upgrade extended the original five minutes or refunded a timeout");
            p.containerMenu = open;
            now += 6001;

            mark(p, target, now);
            upgrade(p, target, now);
            mark(other, target, now);
            Consumer<MobDespawnEvent> allow = event -> {
                if (event.getEntity() == target) event.setResult(MobDespawnEvent.Result.ALLOW);
            };
            NeoForge.EVENT_BUS.addListener(MobDespawnEvent.class, allow);
            try {
                target.checkDespawn();
            } finally {
                NeoForge.EVENT_BUS.unregister(allow);
            }
            check(target.isRemoved() && "track_refund".equals(ScoutTracking.poll(p, now + 1).notice())
                && balance(p) == 30 && ScoutTracking.poll(p, now + 2) == null, "Natural despawn refund not exactly once");
            check(ScoutTracking.poll(other, now + 1).state() == 0 && balance(other) == 0, "Free marker got a refund");

            for (int i = 1; i <= 3; ++i) {
                var mob = mobs.get(i);
                mark(p, mob, now);
                upgrade(p, mob, now);
                if (i == 1) mob.discard();
                else if (i == 2) mob.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                else mob.setHealth(0);
                check(ScoutTracking.poll(p, now + 1).state() == 0 && balance(p) == 30 - 5 * i,
                    "Discard, unload or death refunded the fee");
            }
            mark(other, boss, now);
            other.getInventory().setItem(0, new ItemStack(mora, 5));
            upgrade(other, boss, now);
            boss.moveTo(origin.add(0, -175, 0));
            var bossUpdate = ScoutTracking.poll(other, now + 100);
            check(bossUpdate != null && bossUpdate.color() == 0xffff0000 && bossUpdate.pos().equals(boss.blockPosition()),
                "Distant boss lost its red beam on movement");
            check(ScoutTracking.request(other, new Request(boss.getUUID(), 0), now + 101).state() == 0
                && balance(other) == 0, "Unexpected boss cancellation refund");

            var last = mobs.get(rarities.length - 1);
            mark(p, last, now);
            upgrade(p, last, now);
            check(ScoutTracking.request(p, new Request(target.getUUID(), 0), now).state() == -1,
                "Old cancellation removed a different marker");
            p.containerMenu = p.inventoryMenu;
            check(ScoutTracking.request(p, new Request(last.getUUID(), 0), now).state() == 0
                && balance(p) == 10 && ScoutTracking.poll(p, now + 1) == null, "Cancellation refunded the fee");
            System.out.println("[CIR test] Scout tracking payment, lifetime, private updates and natural despawn refund passed");
            System.out.println("[CIR test] Distant targets, loading and cached menu snapshots, five invader colors and red boss beam passed");
        } finally {
            p.containerMenu = p.inventoryMenu;
            other.containerMenu = other.inventoryMenu;
            mobs.forEach(Mob::discard);
            npc.discard();
            ScoutTracking.poll(p, now + 6100);
            ScoutTracking.poll(other, now + 6100);
        }
    }
}
