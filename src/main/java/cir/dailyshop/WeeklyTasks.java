package cir.dailyshop;

import com.guoche.teyvatdelight.api.TeyvatTags;
import com.guoche.teyvatdelight.entity.katheryne.CommissionConfig;
import com.guoche.teyvatdelight.entity.katheryne.ShopDefinitions;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

@EventBusSubscriber(modid = "cir_daily_shop")
public final class WeeklyTasks extends SavedData {
    private static final Factory<WeeklyTasks> FACTORY = new Factory<>(WeeklyTasks::new, WeeklyTasks::load);
    private static final String FILE = "cir_daily_shop_weekly";
    private static final LocalTime RESET = LocalTime.of(4, 0);
    private static final long SIX_HOURS = 21_600_000L;
    private static final int FORMAT = 1;
    private static final List<String> MATERIALS = List.of("salt", "pepper", "cheese", "sausage", "jam");
    // Only direct world harvests. The broader specialty tag also contains processed ingredients.
    private static final List<String> HARVESTS = List.of("starconch", "yeboshi", "shipo", "coral_pearl",
        "empty_feather_moth", "small_lamp_grass", "windwheel_aster", "calla_lily", "jueyun_chili",
        "glaze_lily", "cecilia", "wolfhook", "valberry", "fluorescent_fungus", "frostlamp_flower");

    private static final class Progress {
        int bonuses, pots, invaders, earnedMask;
        boolean materialPaid, specialtyPaid, claimed;
        long onlineMs;
        String specialty, material;
        String prize = "";
    }

    private final Map<UUID, Progress> players = new HashMap<>();
    // Session timestamps are deliberately not saved. A restart must never credit offline time.
    private final ActivePlaytime sessions = new ActivePlaytime();
    private long week = Long.MIN_VALUE;
    private Period period;

    record Period(long day, long week, long start, long nextDay, long end) {}

    static Period period(long now, ZoneId zone) {
        var local = Instant.ofEpochMilli(now).atZone(zone);
        LocalDate day = local.toLocalDate();
        if (local.toLocalTime().isBefore(RESET)) day = day.minusDays(1);
        LocalDate monday = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        return new Period(day.toEpochDay(), monday.toEpochDay(), atReset(monday, zone),
            atReset(day.plusDays(1), zone), atReset(monday.plusWeeks(1), zone));
    }

    private static long atReset(LocalDate date, ZoneId zone) {
        return date.atTime(RESET).atZone(zone).toInstant().toEpochMilli();
    }

    private static WeeklyTasks data(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(FACTORY, FILE);
    }

    private void refresh(long now) {
        if (period != null && now >= period.start() && now < period.nextDay()) return;
        period = period(now, ZoneId.systemDefault());
        if (week != period.week()) {
            players.clear();
            week = period.week();
            setDirty();
        }
    }

    private static Item item(String name) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("teyvatdelight", name));
    }

    private long seed(ServerPlayer player) {
        UUID id = player.getUUID();
        return player.server.overworld().getSeed() ^ id.getLeastSignificantBits()
            ^ Long.rotateLeft(id.getMostSignificantBits(), 23) ^ week;
    }

    private String draw(ServerPlayer player) {
        List<String> candidates = HARVESTS.stream().filter(id -> item(id) != Items.AIR
            && item(id).getDefaultInstance().is(TeyvatTags.Items.TEYVAT_SPECIALTIES)).toList();
        if (candidates.isEmpty()) return "starconch";
        return candidates.get(RandomSource.create(seed(player)).nextInt(candidates.size()));
    }

    private static String prize(ServerPlayer player, String fallback) {
        var shop = ShopDefinitions.get("daily_shop");
        List<String> selectors = shop == null ? List.of() : shop.offers().stream()
            .filter(offer -> offer.id().equals("specialty_sale"))
            .map(offer -> offer.goods().pool()).findFirst().orElse(List.of());
        var choices = CommissionConfig.itemChoices(selectors);
        if (choices.isEmpty()) choices = CommissionConfig.itemChoices(List.of("#teyvatdelight:teyvat_specialties"));
        if (choices.isEmpty()) return "teyvatdelight:" + fallback;
        return CommissionConfig.drawChoices(player, choices, 1, false).getFirst();
    }

    private Progress progress(ServerPlayer player, long now) {
        refresh(now);
        return players.computeIfAbsent(player.getUUID(), unused -> {
            Progress fresh = new Progress();
            fresh.specialty = draw(player);
            // Separate streams so the ingredient and the requested wild specialty are independent.
            var random = RandomSource.create(seed(player) ^ 0x7480dac96b3e2a11L);
            fresh.material = MATERIALS.get(random.nextInt(MATERIALS.size()));
            setDirty();
            return fresh;
        });
    }

    static void active(ServerPlayer player, long wall, long endedAgo, long duration) {
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, wall);
        if (p.onlineMs >= SIX_HOURS) return;
        long credit = Math.min(duration, wall - tasks.period.start() - endedAgo);
        if (credit <= 0) return;
        p.onlineMs = Math.min(SIX_HOURS, p.onlineMs + credit);
        tasks.setDirty();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) data(player.server).sessions.login(player);
    }

    @SubscribeEvent
    public static void respawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) data(player.server).sessions.respawn(player);
    }

    public static void modeChanged(ServerPlayer player) {
        data(player.server).sessions.changedMode(player);
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) data(player.server).sessions.logout(player);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        WeeklyTasks tasks = data(event.getServer());
        tasks.sessions.advance();
    }

    public static void dailyComplete(ServerPlayer player) {
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, System.currentTimeMillis());
        if (p.bonuses < 5) {
            p.bonuses++;
            tasks.setDirty();
        }
    }

    public static void onPot(ServerPlayer player) {
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, System.currentTimeMillis());
        if (p.pots < 10) {
            p.pots++;
            tasks.setDirty();
        }
    }

    public static void onInvader(ServerPlayer player) {
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, System.currentTimeMillis());
        if (p.invaders < 5) {
            p.invaders++;
            tasks.setDirty();
        }
    }

    public static WeeklyView view(ServerPlayer player) {
        long now = System.currentTimeMillis();
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, now);
        if (p.prize.isEmpty()) {
            p.prize = prize(player, p.specialty);
            tasks.setDirty();
        }
        Inventory inventory = player.getInventory();
        return new WeeklyView(tasks.week, p.bonuses, p.pots, p.materialPaid, p.specialtyPaid, p.invaders,
            (int) (p.onlineMs / 60000), p.specialty, p.material, count(inventory, item(p.material), 16),
            count(inventory, item(p.specialty), 5), p.claimed, (int) ((tasks.period.end() - now + 3599999) / 3600000), p.prize, p.earnedMask);
    }

    private static int count(Inventory inventory, Item wanted, int target) {
        if (wanted == Items.AIR) return 0;
        int found = 0;
        for (ItemStack stack : inventory.items) {
            if (stack.is(wanted)) found += stack.getCount();
            if (found >= target) return target;
        }
        return found;
    }

    private static boolean pay(Inventory inventory, Item wanted, int amount) {
        if (count(inventory, wanted, amount) < amount) return false;
        for (int i = 0; i < inventory.items.size() && amount > 0; i++) {
            ItemStack stack = inventory.items.get(i);
            if (stack.is(wanted)) amount -= inventory.removeItem(i, Math.min(stack.getCount(), amount)).getCount();
        }
        return amount == 0;
    }

    // Prepare all rewards on copies. Full inventory must never produce a partial payout.
    private static boolean pack(List<ItemStack> slots, Item item, int count) {
        if (item == Items.AIR) return false;
        ItemStack reward = new ItemStack(item);
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < slots.size(); i++) {
                ItemStack stack = slots.get(i);
                if (pass == 0 && !stack.isEmpty() && ItemStack.isSameItemSameComponents(stack, reward)) {
                    int add = Math.min(count, stack.getMaxStackSize() - stack.getCount());
                    if (add > 0) {
                        stack.grow(add);
                        count -= add;
                    }
                } else if (pass == 1 && stack.isEmpty()) {
                    int add = Math.min(count, reward.getMaxStackSize());
                    slots.set(i, reward.copyWithCount(add));
                    count -= add;
                }
                if (count == 0) return true;
            }
        }
        return false;
    }

    public static String act(ServerPlayer player, int action, String shownWeek) {
        WeeklyTasks tasks = data(player.server);
        WeeklyView shown = view(player);
        if (!Long.toString(shown.week()).equals(shownWeek) || player.isSpectator()) return "stale";
        Progress p = tasks.players.get(player.getUUID());
        Inventory inventory = player.getInventory();
        boolean bundle = action == WeeklyView.CLAIM;
        boolean individual = action >= WeeklyView.FIRST_ROW_CLAIM
                && action < WeeklyView.FIRST_ROW_CLAIM + WeeklyView.ROWS;
        if (bundle || individual) {
            int row = action - WeeklyView.FIRST_ROW_CLAIM;
            if (bundle) {
                if (p.claimed || shown.points() < WeeklyView.REQUIRED) return "stale";
            } else if (!shown.done(row) || shown.rewardClaimed(row)) {
                return "stale";
            }
            // Check the whole payout before changing either the inventory or claim flags.
            var copy = new java.util.ArrayList<>(inventory.items.stream().map(ItemStack::copy).toList());
            int gems = bundle ? WeeklyView.WEEKLY_GEMS : WeeklyView.award(row) * WeeklyView.GEMS_PER_POINT;
            if (!pack(copy, item("primogem"), gems)) return "full";
            if (bundle) {
                if (!pack(copy, item("mora"), WeeklyView.WEEKLY_MORA)
                        || !pack(copy, BuiltInRegistries.ITEM.get(ResourceLocation.parse(p.prize)), WeeklyView.WEEKLY_SPECIALTIES)) return "full";
                p.claimed = true;
            } else {
                p.earnedMask |= 1 << row;
            }
            for (int i = 0; i < copy.size(); i++) {
                if (!ItemStack.matches(inventory.getItem(i), copy.get(i))) inventory.setItem(i, copy.get(i));
            }
        } else if (action == WeeklyView.MATERIAL && !p.materialPaid) {
            if (!pay(inventory, item(p.material), shown.target(action))) return "missing";
            p.materialPaid = true;
        } else if (action == WeeklyView.SPECIALTY && !p.specialtyPaid) {
            if (!pay(inventory, item(p.specialty), shown.target(action))) return "missing";
            p.specialtyPaid = true;
        } else return "stale";
        inventory.setChanged();
        tasks.setDirty();
        return bundle || individual ? "success" : "";
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("WeeklyFormat", FORMAT);
        tag.putLong("Week", week);
        ListTag rows = new ListTag();
        players.forEach((id, p) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("Player", id);
            row.putInt("Bonuses", p.bonuses);
            row.putInt("Pots", p.pots);
            row.putInt("Invaders", p.invaders);
            row.putLong("OnlineMs", p.onlineMs);
            row.putString("Specialty", p.specialty);
            row.putString("Prize", p.prize);
            row.putString("Material", p.material);
            row.putBoolean("MaterialPaid", p.materialPaid);
            row.putBoolean("SpecialtyPaid", p.specialtyPaid);
            row.putBoolean("Claimed", p.claimed);
            row.putInt("EarnedMask", p.earnedMask);
            rows.add(row);
        });
        tag.put("Players", rows);
        return tag;
    }

    private static WeeklyTasks load(CompoundTag tag, HolderLookup.Provider registries) {
        var tasks = new WeeklyTasks();
        // Test builds auto-paid rewards. Start the release with a fresh weekly ledger.
        if (tag.getInt("WeeklyFormat") < FORMAT) {
            tasks.setDirty();
            return tasks;
        }
        tasks.week = tag.getLong("Week");
        for (Tag saved : tag.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag row = (CompoundTag) saved;
            if (!row.hasUUID("Player") || !HARVESTS.contains(row.getString("Specialty"))) continue;
            Progress p = new Progress();
            p.bonuses = row.getInt("Bonuses");
            p.pots = row.getInt("Pots");
            p.invaders = row.getInt("Invaders");
            p.onlineMs = row.getLong("OnlineMs");
            p.specialty = row.getString("Specialty");
            ResourceLocation prize = ResourceLocation.tryParse(row.getString("Prize"));
            if (prize != null && BuiltInRegistries.ITEM.get(prize) != Items.AIR) p.prize = prize.toString();
            String material = row.getString("Material");
            p.material = MATERIALS.contains(material) ? material : "salt";
            p.materialPaid = row.getBoolean("MaterialPaid");
            p.specialtyPaid = row.getBoolean("SpecialtyPaid");
            p.claimed = row.getBoolean("Claimed");
            p.earnedMask = row.getInt("EarnedMask");
            tasks.players.put(row.getUUID("Player"), p);
        }
        return tasks;
    }
}
