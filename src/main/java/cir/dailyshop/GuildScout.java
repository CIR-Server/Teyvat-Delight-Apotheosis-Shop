package cir.dailyshop;

import cir.dailyshop.mixin.ScoutEntityAccess;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.apotheosis.mobs.registries.InvaderRegistry;
import dev.shadowsoffire.apotheosis.mobs.types.Invader;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** On-demand scouting. Each dimension shares only the work, never the viewer's result or cooldown. */
@EventBusSubscriber(modid = "teyvat_shop")
public final class GuildScout {
    public static final int COOLDOWN = 5 * 60 * 20;
    private static final int BATCH = 192;
    private static final Pattern UNSAFE = Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Cs}\\p{Zl}\\p{Zp}§]");
    private static final Map<ServerLevel, GuildScout> LEVELS = new HashMap<>();
    private final Map<UUID, Result> reports = new HashMap<>();
    private final Map<UUID, Vec3> waiting = new LinkedHashMap<>();
    private Survey survey;

    private static final ClassValue<Boolean> HAS_BOSS_BAR = new ClassValue<>() {
        @Override protected Boolean computeValue(Class<?> type) {
            for (Class<?> c = type; c != null && c != Mob.class && c != LivingEntity.class; c = c.getSuperclass()) {
                try {
                    for (var field : c.getDeclaredFields()) {
                        if (!Modifier.isStatic(field.getModifiers()) && ServerBossEvent.class.isAssignableFrom(field.getType()))
                            return true;
                    }
                } catch (LinkageError | SecurityException ignored) {
                    // Optional integration unavailable. Check the superclass.
                }
            }
            return false;
        }
    };

    private GuildScout() {}

    private record Result(long until, List<GuildView.Threat> rows) {
        GuildView.Report page(int start) {
            if (start < 0 || start >= rows.size()) start = 0;
            int end = Math.min(rows.size(), start + GuildView.WINDOW);
            return new GuildView.Report(false, until, rows.size(), start, rows.subList(start, end));
        }
    }

    /** Opening the guild itself only needs the countdown, never a scan or a list of targets. */
    public static GuildView.Report status(ServerPlayer player) {
        var state = LEVELS.get(player.serverLevel());
        if (state == null) return GuildView.Report.IDLE;
        if (state.waiting.containsKey(player.getUUID())) return GuildView.Report.BUSY;
        var result = state.reports.get(player.getUUID());
        return result == null || player.level().getGameTime() >= result.until ? GuildView.Report.IDLE
            : new GuildView.Report(false, result.until, result.rows.size(), 0, List.of());
    }

    public static GuildView.Report request(ServerPlayer player, int start) {
        return request(player, start, player.level().getGameTime());
    }

    private static GuildView.Report request(ServerPlayer player, int start, long now) {
        var state = LEVELS.computeIfAbsent(player.serverLevel(), ignored -> new GuildScout());
        var result = state.reports.get(player.getUUID());
        if (result != null && now < result.until) return result.page(start);
        if (result != null) state.reports.remove(player.getUUID());
        state.waiting.putIfAbsent(player.getUUID(), player.position());
        return GuildView.Report.BUSY;
    }

    public static GuildView.Report completed(ServerPlayer player) {
        var state = LEVELS.get(player.serverLevel());
        if (state == null || state.waiting.containsKey(player.getUUID())) return null;
        var result = state.reports.get(player.getUUID());
        return result == null ? null : result.page(0);
    }

    @SubscribeEvent
    public static void tick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level) advance(level);
    }

    private static void advance(ServerLevel level) {
        GuildScout state = LEVELS.get(level);
        if (state == null) return;
        long now = level.getGameTime();
        if (now % 100 == 0) state.reports.values().removeIf(report -> now >= report.until);
        if (state.waiting.isEmpty()) {
            if (state.reports.isEmpty()) LEVELS.remove(level);
            return;
        }
        if (state.survey == null) {
            state.survey = new Survey(level);
            return;
        }
        if (!state.survey.collect(level)) return;
        // Finish at most one viewer per tick. Keep snapshots immutable during cooldown.
        var viewers = state.waiting.entrySet().iterator();
        var viewer = viewers.next();
        var rows = state.survey.forViewer(level, viewer.getValue());
        state.reports.put(viewer.getKey(), new Result(now + COOLDOWN, rows));
        viewers.remove();
        if (state.waiting.isEmpty()) state.survey = null;
    }

    @SubscribeEvent
    public static void unload(LevelEvent.Unload event) {
        if (event.getLevel() instanceof ServerLevel level) LEVELS.remove(level);
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        LEVELS.clear();
    }

    private static boolean isBoss(LivingEntity entity) {
        var type = entity.getType();
        return type.is(Tags.EntityTypes.BOSSES) || type == EntityType.WITHER || type == EntityType.ENDER_DRAGON
            || (!BuiltInRegistries.ENTITY_TYPE.getKey(type).getNamespace().equals("minecraft")
                && HAS_BOSS_BAR.get(entity.getClass()));
    }

    private static boolean invader(LivingEntity entity) {
        // NeoForge's public getter allocates an empty compound even on an ordinary mob.
        var data = ((ScoutEntityAccess) entity).cir$scoutData();
        return entity instanceof Mob && data != null && data.getBoolean(Invader.BOSS_KEY);
    }

    static int beamColor(LivingEntity target) {
        if (!invader(target)) return 0xffff0000;
        var id = ResourceLocation.tryParse(target.getPersistentData().getString(Invader.RARITY_KEY));
        var rarity = id == null ? null : RarityRegistry.INSTANCE.getValue(id);
        if (rarity == null) rarity = RarityRegistry.INSTANCE.getValue(ResourceLocation.parse("apotheosis:common"));
        return rarity == null ? 0xffffffff : 0xff000000 | rarity.color().getValue();
    }

    private static final class Survey {
        private final IntArrayList candidates = new IntArrayList();
        private final IntArrayList targets = new IntArrayList();
        private int cursor;

        Survey(ServerLevel level) {
            Set<EntityType<?>> allowed = new HashSet<>();
            for (var def : InvaderRegistry.INSTANCE.getValues()) allowed.add(def.entity());
            // The live level iterator cannot cross ticks. Keep only candidate IDs. No chunk queries.
            Set<EntityType<?>> ignored = new HashSet<>();
            for (var entity : level.getAllEntities()) {
                if (!(entity instanceof LivingEntity living) || living instanceof Player) continue;
                var type = living.getType();
                if (!allowed.contains(type)) {
                    if (ignored.contains(type)) continue;
                    if (!isBoss(living)) {
                        ignored.add(type);
                        continue;
                    }
                    allowed.add(type);
                }
                candidates.add(living.getId());
            }
        }

        boolean collect(ServerLevel level) {
            int end = Math.min(candidates.size(), cursor + BATCH);
            for (; cursor < end; ++cursor) {
                int id = candidates.getInt(cursor);
                if (level.getEntity(id) instanceof LivingEntity living && living.isAlive()
                        && (invader(living) || isBoss(living))) targets.add(id);
            }
            return cursor == candidates.size();
        }

        List<GuildView.Threat> forViewer(ServerLevel level, Vec3 origin) {
            List<GuildView.Threat> rows = new ArrayList<>(targets.size());
            for (int i = 0; i < targets.size(); i++) {
                if (!(level.getEntity(targets.getInt(i)) instanceof LivingEntity entity)
                        || !entity.isAlive() || entity.isDeadOrDying() || entity.isRemoved()) continue;
                boolean marked = invader(entity);
                if (!marked && !isBoss(entity)) continue;
                var pos = entity.blockPosition();
                var custom = entity.getCustomName();
                String name = custom == null ? "" : UNSAFE.matcher(ChatFormatting.stripFormatting(custom.getString(96)))
                    .replaceAll(" ").strip();
                rows.add(new GuildView.Threat(BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString(),
                    name, (int) Math.round(entity.position().distanceTo(origin)), marked,
                    pos.getX(), pos.getY(), pos.getZ(), entity.getUUID()));
            }
            rows.sort(Comparator.comparingInt(GuildView.Threat::distance).thenComparing(GuildView.Threat::id));
            return List.copyOf(rows);
        }
    }
}
