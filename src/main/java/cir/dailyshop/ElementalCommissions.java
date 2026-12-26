package cir.dailyshop;

import com.guoche.teyvatdelight.api.KatheryneApi;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneData;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.BooleanSupplier;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ThrownTrident;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

@EventBusSubscriber(modid = "teyvat_shop")
public final class ElementalCommissions {
    private static final String ICE = "cir_daily_shop:ice_damage";
    private static final String FIRE = "cir_daily_shop:fire_damage";
    private static final String ELECTRO = "cir_daily_shop:electro_damage";
    private static final ResourceKey<DamageType> LIGHTNING = damage("cataclysm:lightning");
    private static final ResourceKey<DamageType> COLD = damage("apothic_attributes:cold_damage");
    private static final ResourceKey<DamageType> HEAT = damage("apothic_attributes:fire_damage");
    private static final ResourceKey<DamageType> FROZEN = damage("twilightforest:frozen");
    private static final ResourceKey<DamageType> BURN = damage("cataclysm:abyssal_burn");
    private static final ResourceKey<DamageType> FLAME = damage("cataclysm:flame_strike");
    private static final ResourceLocation FROSTED = ResourceLocation.parse("twilightforest:frosted");
    private static final ResourceLocation ABYSSAL = ResourceLocation.parse("cataclysm:abyssal_burn");

    // Server thread only. Weak keys let unloaded victims disappear without scanning the world.
    private static final Map<LivingEntity, UUID> IGNITIONS = new WeakHashMap<>();
    private static final Map<LivingEntity, EffectOwner> FROST = new WeakHashMap<>();
    private static final Map<LivingEntity, EffectOwner> ABYSS = new WeakHashMap<>();

    private ElementalCommissions() {}

    private static ResourceKey<DamageType> damage(String id) {
        return ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse(id));
    }

    private static ServerPlayer player(Entity source) {
        if (source instanceof Projectile projectile) source = projectile.getOwner();
        return source instanceof ServerPlayer p ? p : null;
    }

    // Vanilla uses a shared, ownerless damage source even for Channeling. Limit the cause to
    // the exact hurt call, so a later natural bolt cannot inherit a player's previous hit.
    private record Strike(Entity target, DamageSource source, LightningBolt bolt) {}
    private static final ThreadLocal<Strike> STRIKE = new ThreadLocal<>();
    private static final Map<LightningBolt, Set<UUID>> CREDITED = new WeakHashMap<>();

    public static boolean withStrike(Entity target, DamageSource source, LightningBolt bolt, BooleanSupplier hurt) {
        Strike previous = STRIKE.get();
        STRIKE.set(new Strike(target, source, bolt));
        try {
            return hurt.getAsBoolean();
        } finally {
            if (previous == null) STRIKE.remove();
            else STRIKE.set(previous);
        }
    }

    // The trident hits first (normally 8), so its own bolt (normally 5) often hits
    // the damage cooldown and never produces a Post event. Only that precise rejection
    // can earn the bolt's attempted damage. This does not change combat or invulnerability.
    public static void strikeDamage(LivingEntity victim, DamageSource source, float amount, boolean cooldown) {
        Strike strike = STRIKE.get();
        if (strike == null || strike.target() != victim || strike.source() != source
                || !(amount > 0) || !Float.isFinite(amount)) return;
        ServerPlayer owner = strike.bolt().getCause();
        if (owner == null || owner == victim || owner.isAlliedTo(victim)) return;
        if (cooldown) {
            DamageSource prior = victim.getLastDamageSource();
            if (prior == null || prior.getEntity() != owner || !prior.is(DamageTypes.TRIDENT)
                    || !(prior.getDirectEntity() instanceof ThrownTrident trident)
                    || trident.getWeaponItem().getEnchantmentLevel(victim.registryAccess()
                        .registryOrThrow(Registries.ENCHANTMENT).getHolderOrThrow(Enchantments.CHANNELING)) <= 0) return;
        }
        if (!cooldown) CombatCommissions.hit(owner, victim, amount);
        // All flashes share one bolt. Do not count a later real hit again after cooldown credit.
        if (CREDITED.computeIfAbsent(strike.bolt(), ignored -> new HashSet<>()).add(victim.getUUID())) {
            credit(owner, ELECTRO, amount);
        }
    }

    private static ServerPlayer online(LivingEntity victim, UUID id) {
        return id == null ? null : victim.getServer().getPlayerList().getPlayer(id);
    }

    // Attributed effects in Apotheosis and Cataclysm sometimes call addEffect without a source
    // immediately after a successful hit. An older attacker must not inherit environmental damage.
    private static ServerPlayer sameTickAttacker(LivingEntity victim) {
        return victim.getLastHurtByMobTimestamp() == victim.tickCount ? player(victim.getLastHurtByMob()) : null;
    }

    private record EffectOwner(UUID player, Holder<MobEffect> type) {}

    // Twilight Forest's aura is applied to the attacker. The wearer owns the frost damage.
    private record Aura(LivingEntity target, Entity wearer) {}
    private static final ThreadLocal<Aura> AURA = new ThreadLocal<>();

    public static void withAura(LivingEntity target, Entity wearer, Runnable apply) {
        Aura prior = AURA.get();
        AURA.set(new Aura(target, wearer));
        try {
            apply.run();
        } finally {
            if (prior == null) AURA.remove();
            else AURA.set(prior);
        }
    }

    @SubscribeEvent
    public static void effectAdded(MobEffectEvent.Added event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide) return;
        var effect = event.getEffectInstance();
        var type = effect.getEffect();
        var owners = type.is(FROSTED) ? FROST : type.is(ABYSSAL) ? ABYSS : null;
        if (owners == null) return;
        var old = event.getOldEffectInstance();
        if (old != null && (old.getAmplifier() > effect.getAmplifier()
                || (old.getAmplifier() == effect.getAmplifier() && (old.isInfiniteDuration()
                    || (!effect.isInfiniteDuration() && old.getDuration() >= effect.getDuration()))))) return;
        Entity source = event.getEffectSource();
        Aura aura = owners == FROST ? AURA.get() : null;
        ServerPlayer owner = source != null ? player(source)
                : aura != null && aura.target() == victim ? player(aura.wearer()) : sameTickAttacker(victim);
        if (owner == null) owners.remove(victim);
        else owners.put(victim, new EffectOwner(owner.getUUID(), type));
    }

    private static ServerPlayer fromEffect(Map<LivingEntity, EffectOwner> owners, LivingEntity victim) {
        EffectOwner mark = owners.get(victim);
        if (mark == null) return null;
        if (victim.hasEffect(mark.type())) return online(victim, mark.player());
        owners.remove(victim);
        return null;
    }

    public static ServerPlayer fireOwner(Entity victim) {
        return victim instanceof LivingEntity living && !living.level().isClientSide
                ? online(living, IGNITIONS.get(living)) : null;
    }

    public static void markFire(Entity victim, Entity source) {
        if (!(victim instanceof LivingEntity living) || victim.level().isClientSide || !victim.isOnFire()) return;
        ServerPlayer owner = player(source);
        if (owner == null) IGNITIONS.remove(living);
        else IGNITIONS.put(living, owner.getUUID());
    }

    public static void fireChanged(LivingEntity victim, int next) {
        IGNITIONS.remove(victim);
        if (next <= 0) return;
        // Apothic Attributes extends the fire timer only after its separate fire hit succeeds.
        // Cataclysm's weapons and projectiles can also set fire after dealing non-fire damage.
        ServerPlayer owner = sameTickAttacker(victim);
        if (owner == null) return;
        DamageSource last = victim.getLastDamageSource();
        if (last == null || last.getEntity() != owner) return;
        Entity direct = last.getDirectEntity();
        if (last.is(HEAT) || last.typeHolder().unwrapKey().map(k -> k.location().getNamespace().equals("cataclysm")).orElse(false)
                || (direct != null && BuiltInRegistries.ENTITY_TYPE.getKey(direct.getType()).getNamespace().equals("cataclysm"))
                || BuiltInRegistries.ITEM.getKey(owner.getMainHandItem().getItem()).getNamespace().equals("cataclysm")) {
            IGNITIONS.put(victim, owner.getUUID());
        }
    }

    @SubscribeEvent
    public static void damaged(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        float amount = event.getNewDamage();
        if (victim.level().isClientSide || !(amount > 0) || !Float.isFinite(amount)) return;
        DamageSource source = event.getSource();
        ServerPlayer owner = player(source.getEntity());

        // Both Apotheosis elemental hits carry the magic tag. Match only the distinct damage
        // instances, never the base sword/arrow damage or a generic hit on an afflicted mob.
        String task;
        if (source.is(COLD) || source.is(FROZEN) || source.is(DamageTypes.FREEZE)) {
            task = ICE;
            if (source.is(DamageTypes.FREEZE) && source.getEntity() == null) owner = fromEffect(FROST, victim);
        } else if (source.is(HEAT) || source.is(FLAME) || source.is(BURN) || source.is(DamageTypes.ON_FIRE)) {
            task = FIRE;
            if (source.getEntity() == null) {
                if (source.is(BURN)) owner = fromEffect(ABYSS, victim);
                if (source.is(DamageTypes.ON_FIRE) && victim.isOnFire()) owner = fireOwner(victim);
            }
        } else if (source.is(DamageTypes.LIGHTNING_BOLT) || source.is(LIGHTNING)
                || source.is(DamageTypeTags.IS_LIGHTNING)) {
            // Thunderstruck tags only its secondary hits. Cataclysm tags its lightning damage
            // too. One branch and one Post event per hit, regardless of how many checks match.
            task = ELECTRO;
            if (source.getEntity() == null && source.is(DamageTypes.LIGHTNING_BOLT)) {
                strikeDamage(victim, source, amount, false);
                return;
            }
        } else task = null;
        CombatCommissions.hit(owner, victim, amount);
        if (task != null && owner != null && owner != victim && !owner.isAlliedTo(victim)) credit(owner, task, amount);
    }

    private static void credit(ServerPlayer player, String event, float damage) {
        String token = KatheryneData.get(player.server).commissions.activeEventToken(player, event);
        if (token.isEmpty()) return;
        // Katheryne accepts integer increments. Retain fractions across hits, never across quests.
        CompoundTag root = player.getPersistentData();
        CompoundTag data = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag counter = data.getCompound(event);
        double total = damage + (token.equals(counter.getString("quest")) ? counter.getDouble("fraction") : 0);
        int whole = (int) total;
        counter.putString("quest", token);
        counter.putDouble("fraction", total - Math.floor(total));
        data.put(event, counter);
        root.put(Player.PERSISTED_NBT_TAG, data);
        if (whole > 0) KatheryneApi.progress(player, event, whole);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        IGNITIONS.clear();
        FROST.clear();
        ABYSS.clear();
        CREDITED.clear();
    }
}
