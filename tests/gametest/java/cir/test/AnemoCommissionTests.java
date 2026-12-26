package cir.test;

import com.guoche.teyvatdelight.entity.katheryne.CommissionBook;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

final class AnemoCommissionTests {
    private static final String ID = "cir_daily_shop:anemo";

    private static void expect(CommissionBook.Instance quest, int expected, String step) {
        int actual = quest.objectives.getFirst().progress;
        if (actual != expected) throw new IllegalStateException(step + ": expected " + expected + ", got " + actual);
    }

    private static void fire(ServerPlayer owner, Vec3 pos) {
        new WindCharge(owner, owner.level(), pos.x, pos.y, pos.z) {
            void burst() { explode(pos); }
        }.burst();
    }

    static void run(ServerLevel level) throws Exception {
        var player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "test-anemo"));
        var data = KatheryneData.get(level.getServer());
        var state = data.commissionState(player);
        state.quests.clear();
        var template = CommissionConfig.settings().templates().stream().filter(t -> t.id().equals(ID)).findFirst().orElseThrow();
        var accept = CommissionBook.class.getDeclaredMethod("accept", ServerPlayer.class, CommissionBook.State.class,
                CommissionConfig.Template.class, long.class);
        accept.setAccessible(true);
        accept.invoke(data.commissions, player, state, template, state.cycle);
        var quest = state.quests.stream().filter(q -> q.template.equals(ID)).findFirst().orElseThrow();

        Vec3 pos = level.getSharedSpawnPos().atY(level.getMaxBuildHeight() - 80).getCenter();
        player.setPos(pos);
        var mace = new ItemStack(Items.MACE);
        player.setItemSlot(EquipmentSlot.MAINHAND, mace);
        var cow = EntityType.COW.create(level);
        var enemies = new java.util.ArrayList<net.minecraft.world.entity.Mob>();
        var hit = level.damageSources().playerAttack(player);
        try {
            cow.setPos(pos.add(1, 0, 0));
            if (!level.addFreshEntity(cow)) throw new IllegalStateException("Cannot spawn passive test mob");
            fire(player, pos);
            expect(quest, 0, "passive mob");
            var target = EntityType.ZOMBIE.create(level);
            target.setPos(pos.add(1, 0, 0));
            enemies.add(target);
            if (!level.addFreshEntity(target)) throw new IllegalStateException("Cannot spawn wind test enemy");
            player.fallDistance = 4;
            target.hurt(hit, 1);
            mace.hurtEnemy(target, player);
            EnchantmentHelper.doPostAttackEffects(level, target, hit);
            expect(quest, 0, "unenchanted mace hit and knockback");
            mace.enchant(level.registryAccess().registryOrThrow(Registries.ENCHANTMENT)
                    .getHolderOrThrow(Enchantments.WIND_BURST), 3);
            player.fallDistance = 0;
            EnchantmentHelper.doPostAttackEffects(level, target, hit);
            expect(quest, 0, "no smash, no Wind Burst");
            player.fallDistance = 4;
            target.setDeltaMovement(Vec3.ZERO);
            EnchantmentHelper.doPostAttackEffects(level, target, hit);
            if (target.getDeltaMovement().lengthSqr() < 1.0E-8)
                throw new IllegalStateException("Wind Burst failed to push the target");
            expect(quest, 1, "Wind Burst");
            fire(player, pos);
            expect(quest, 1, "same enemy hit with two methods");
            for (int i = 0; i < 5; i++) {
                var extra = EntityType.ZOMBIE.create(level);
                enemies.add(extra);
                extra.setPos(pos.add(1, 0, 0));
                if (!level.addFreshEntity(extra)) throw new IllegalStateException("Cannot spawn additional enemies");
                if (i == 1) {
                    fire(new FakePlayer(level, new GameProfile(UUID.randomUUID(), "other-anemo")), pos);
                    expect(quest, 1, "someone else's wind charge");
                    fire(player, pos);
                    expect(quest, 3, "two new enemies in one wind charge");
                }
            }
            fire(player, pos);
            expect(quest, 5, "Anemo objective cap");
            if (!quest.ready()) throw new IllegalStateException("Anemo commission should be ready");
            System.out.println("[CIR test] Wind Burst and player Wind Charge, distinct enemies and cap passed");
        } finally {
            cow.discard();
            enemies.forEach(net.minecraft.world.entity.Entity::discard);
        }
    }
}
