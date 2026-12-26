package cir.dailyshop;

import com.guoche.teyvatdelight.api.KatheryneApi;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.windcharge.WindCharge;
import net.minecraft.world.level.Explosion;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.ExplosionKnockbackEvent;

/** Count enemies moved by the gust itself. No damage, fall or per-tick victim tracking. */
@EventBusSubscriber(modid = "teyvat_shop")
public final class WindBurstCommissions {
    private static final String EVENT = "cir_daily_shop:anemo_knockback";
    private static final ThreadLocal<Burst> CURRENT = new ThreadLocal<>();

    private WindBurstCommissions() {}

    private static final class Burst {
        final ServerPlayer owner;
        Explosion gust;
        Burst(ServerPlayer owner) { this.owner = owner; }
    }

    public static void withBurst(ServerPlayer player, Runnable apply) {
        Burst prior = CURRENT.get();
        CURRENT.set(new Burst(player));
        try {
            apply.run();
        } finally {
            if (prior == null) CURRENT.remove();
            else CURRENT.set(prior);
        }
    }

    @SubscribeEvent
    public static void start(ExplosionEvent.Start event) {
        Burst burst = CURRENT.get();
        Explosion explosion = event.getExplosion();
        if (burst != null && burst.gust == null && event.getLevel() == burst.owner.level()
                && explosion.getDirectSourceEntity() == null
                && explosion.getExplosionSound().value() == SoundEvents.WIND_CHARGE_BURST.value()) {
            burst.gust = explosion;
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void pushed(ExplosionKnockbackEvent event) {
        if (!(event.getAffectedEntity() instanceof Mob mob) || mob.level().isClientSide || !mob.isAlive()
                || !(event.getKnockbackVelocity().lengthSqr() > 1.0E-8)) return;
        Explosion explosion = event.getExplosion();
        ServerPlayer owner;
        if (explosion.getDirectSourceEntity() instanceof WindCharge charge
                && charge.getOwner() instanceof ServerPlayer shooter) {
            owner = shooter;
        } else {
            Burst burst = CURRENT.get();
            if (burst == null || burst.gust != explosion) return;
            owner = burst.owner;
        }
        if (owner.isSpectator() || owner.level() != mob.level() || owner.isAlliedTo(mob)
                || (!(mob instanceof Enemy) && mob.getTarget() != owner)) return;

        // Persist the distinct targets with this quest, so reconnecting cannot double-count them.
        String token = KatheryneData.get(owner.server).commissions.activeEventToken(owner, EVENT);
        if (token.isEmpty()) return;
        CompoundTag root = owner.getPersistentData();
        CompoundTag data = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag seen = data.getCompound(EVENT);
        if (!token.equals(seen.getString("quest"))) {
            seen = new CompoundTag();
            seen.putString("quest", token);
        }
        String id = mob.getStringUUID();
        if (seen.contains(id)) return;
        seen.putBoolean(id, true);
        data.put(EVENT, seen);
        root.put(Player.PERSISTED_NBT_TAG, data);
        KatheryneApi.progress(owner, EVENT, 1);
    }
}
