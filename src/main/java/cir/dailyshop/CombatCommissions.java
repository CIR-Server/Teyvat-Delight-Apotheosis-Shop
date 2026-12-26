package cir.dailyshop;

import com.guoche.teyvatdelight.api.KatheryneApi;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.AreaEffectCloud;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.Projectile;

public final class CombatCommissions {
    private CombatCommissions() {}

    private static void progress(ServerPlayer player, String event) {
        if (!player.isSpectator() && !KatheryneData.get(player.server).commissions.activeEventToken(player, event).isEmpty()) {
            KatheryneApi.progress(player, event, 1);
        }
    }

    // One resolved hit, never the sum of an attack and its secondary/elemental hits.
    static void hit(ServerPlayer owner, LivingEntity victim, float damage) {
        if (damage >= 100F && owner != null && owner != victim && !owner.isAlliedTo(victim)) {
            progress(owner, "cir_daily_shop:single_hit_100");
        }
    }

    static void invader(ServerPlayer player) {
        progress(player, "cir_daily_shop:kill_invader");
    }

    public static void applied(LivingEntity target, MobEffectInstance effect, Entity source) {
        if (target.level().isClientSide) return;
        String task;
        if (effect.is(MobEffects.POISON)) task = "cir_daily_shop:apply_poison";
        else if (effect.is(MobEffects.MOVEMENT_SLOWDOWN)) task = "cir_daily_shop:apply_slowness";
        else if (effect.is(MobEffects.WEAKNESS)) task = "cir_daily_shop:apply_weakness";
        else return;

        if (source instanceof Projectile projectile) source = projectile.getOwner();
        else if (source instanceof AreaEffectCloud cloud) source = cloud.getOwner();
        if (!(source instanceof ServerPlayer owner) || owner.isAlliedTo(target)) return;
        if (target instanceof Enemy || (target instanceof Mob mob && mob.getTarget() == owner)) progress(owner, task);
    }
}
