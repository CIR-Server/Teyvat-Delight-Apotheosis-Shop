package cir.test;

import cir.dailyshop.WeeklyTasks;
import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.mojang.authlib.GameProfile;
import dev.shadowsoffire.apothic_attributes.api.ALObjects;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.common.util.FakePlayer;

final class CombatCommissionTests {
    private static CommissionBook.Instance accept(ServerPlayer player, String name) throws Exception {
        String id = "cir_daily_shop:" + name;
        var data = KatheryneData.get(player.server);
        var state = data.commissionState(player);
        state.quests.clear();
        var template = CommissionConfig.settings().templates().stream().filter(t -> t.id().equals(id)).findFirst().orElseThrow();
        var accept = CommissionBook.class.getDeclaredMethod("accept", ServerPlayer.class, CommissionBook.State.class,
                CommissionConfig.Template.class, long.class);
        accept.setAccessible(true);
        accept.invoke(data.commissions, player, state, template, state.cycle);
        return state.quests.stream().filter(q -> q.template.equals(id)).findFirst().orElseThrow();
    }

    private static void expect(CommissionBook.Instance quest, int expected, String step) {
        int actual = quest.objectives.getFirst().progress;
        if (actual != expected) throw new IllegalStateException(step + ": expected " + expected + ", got " + actual);
    }

    static void run(ServerLevel level) throws Exception {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "test-combat"));
        player.getAttribute(ALObjects.Attributes.CRIT_CHANCE).setBaseValue(0);
        player.getAttribute(ALObjects.Attributes.CRIT_DAMAGE).setBaseValue(1);
        var hit = accept(player, "single_hit_100");
        var target = EntityType.CREEPER.create(level);
        target.getAttribute(Attributes.MAX_HEALTH).setBaseValue(500);
        target.setHealth(500);
        var attack = level.damageSources().playerAttack(player);
        target.hurt(attack, 60);
        target.invulnerableTime = 0;
        target.hurt(attack, 60);
        expect(hit, 0, "Separate hits do not sum");
        target.invulnerableTime = 0;
        target.hurt(level.damageSources().generic(), 100);
        expect(hit, 0, "Environmental hit");
        target.invulnerableTime = 0;
        target.getAttribute(Attributes.MAX_ABSORPTION).setBaseValue(10);
        target.setAbsorptionAmount(10);
        target.hurt(attack, 100);
        expect(hit, 0, "Absorbed damage");
        target.invulnerableTime = 0;
        target.hurt(attack, 100);
        expect(hit, 1, "Exactly 100 damage");

        var poison = accept(player, "apply_poison");
        EntityType.COW.create(level).addEffect(new MobEffectInstance(MobEffects.POISON, 200), player);
        EntityType.ZOMBIE.create(level).addEffect(new MobEffectInstance(MobEffects.POISON, 200), player);
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 200, 1));
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 100), player);
        expect(poison, 0, "Passive, immune, ownerless and rejected applications");
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 300, 2), player);
        expect(poison, 1, "Stronger accepted poison");

        var slow = accept(player, "apply_slowness");
        var arrow = EntityType.ARROW.create(level);
        arrow.setOwner(player);
        target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 100), arrow);
        expect(slow, 1, "Tipped arrow owner");
        var weak = accept(player, "apply_weakness");
        var cloud = EntityType.AREA_EFFECT_CLOUD.create(level);
        cloud.setOwner(player);
        target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100), cloud);
        expect(weak, 1, "Lingering potion owner");

        var kill = accept(player, "kill_invader");
        var ordinary = EntityType.ZOMBIE.create(level);
        ordinary.setLastHurtByPlayer(player);
        ordinary.die(attack);
        expect(kill, 0, "Ordinary zombie");
        var invader = EntityType.ZOMBIE.create(level);
        invader.moveTo(player.position());
        invader.getPersistentData().putBoolean("apoth.boss", true);
        invader.setLastHurtByPlayer(player);
        invader.die(attack);
        expect(kill, 1, "One Apotheosis invader");
        if (WeeklyTasks.view(player).invaders() != 1) throw new IllegalStateException("Daily kill changed weekly credit");
    }
}
