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
import net.minecraft.network.chat.Component;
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

@EventBusSubscriber(modid = "teyvat_shop")
public final class WeeklyTasks extends SavedData {
    private static final Factory<WeeklyTasks> FACTORY = new Factory<>(WeeklyTasks::new, WeeklyTasks::load);
    private static final String FILE = "cir_daily_shop_weekly";
    private static final String WEEKLY = "gui.cir_daily_shop.weekly.";
    private static final LocalTime RESET = LocalTime.of(4, 0);
    private static final long SIX_HOURS = 21_600_000L;
    private static final int FORMAT = 2;
    private static final List<String> MATERIALS = List.of("salt", "pepper", "cheese", "sausage", "jam");
    // Only direct world harvests. The broader specialty tag also contains processed ingredients.
    private static final List<String> HARVESTS = List.of("starconch", "yeboshi", "shipo", "coral_pearl",
        "empty_feather_moth", "small_lamp_grass", "windwheel_aster", "calla_lily", "jueyun_chili",
        "glaze_lily", "cecilia", "wolfhook", "valberry", "fluorescent_fungus", "frostlamp_flower");

    private static final class Progress {
        int bonuses, pots, invaders, earnedMask;
        boolean materialPaid, specialtyPaid, specialtyRerolled, claimed;
        long onlineMs, cycleWeek, resetAt;
        String specialty, material;
        String prize = "";
    }

    private final Map<UUID, Progress> players = new HashMap<>();
    // Session timestamps are deliberately not saved. A restart must never credit offline time.
    private final ActivePlaytime sessions = new ActivePlaytime();
    private final ShopLockReminders lockReminders = new ShopLockReminders();
    private long week = Long.MIN_VALUE;
    private Period period;

    record Period(long day, long week, long start, long nextDay, long end) {}

    public static long weekKey() {
        return period(System.currentTimeMillis(), ZoneId.systemDefault()).week();
    }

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

    static ShopLockReminders lockReminders(MinecraftServer server) {
        return data(server).lockReminders;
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

    private static long seed(ServerPlayer player, long cycleWeek) {
        UUID id = player.getUUID();
        return player.server.overworld().getSeed() ^ id.getLeastSignificantBits()
            ^ Long.rotateLeft(id.getMostSignificantBits(), 23) ^ cycleWeek;
    }

    private static String draw(List<String> candidates, long seed, String previous) {
        var random = RandomSource.create(seed);
        int index = random.nextInt(candidates.size());
        if (candidates.size() > 1 && candidates.get(index).equals(previous)) {
            index = (index + 1 + random.nextInt(candidates.size() - 1)) % candidates.size();
        }
        return candidates.get(index);
    }

    private static String prize(ServerPlayer player, String fallback, String previous) {
        var shop = ShopDefinitions.get("daily_shop");
        List<String> selectors = shop == null ? List.of() : shop.offers().stream()
            .filter(offer -> offer.id().equals("specialty_sale"))
            .map(offer -> offer.goods().pool()).findFirst().orElse(List.of());
        var choices = CommissionConfig.itemChoices(selectors);
        if (choices.isEmpty()) choices = CommissionConfig.itemChoices(List.of("#teyvatdelight:teyvat_specialties"));
        if (choices.isEmpty()) return "teyvatdelight:" + fallback;
        if (!previous.isEmpty()) {
            var others = choices.stream().filter(choice -> !previous.equals(choice.id())).toList();
            if (!others.isEmpty()) choices = others;
        }
        return CommissionConfig.drawChoices(player, choices, 1, false).getFirst();
    }

    private static List<String> harvests() {
        return HARVESTS.stream().filter(id -> item(id) != Items.AIR
            && item(id).getDefaultInstance().is(TeyvatTags.Items.TEYVAT_SPECIALTIES)).toList();
    }

    private static Progress newCycle(ServerPlayer player, long cycleWeek, Progress previous) {
        Progress fresh = new Progress();
        fresh.cycleWeek = cycleWeek;
        long seed = seed(player, cycleWeek);
        List<String> candidates = harvests();
        fresh.specialty = candidates.isEmpty() ? "starconch"
            : draw(candidates, seed, previous == null ? "" : previous.specialty);
        // Separate streams so the ingredient and the requested wild specialty are independent.
        fresh.material = draw(MATERIALS, seed ^ 0x7480dac96b3e2a11L, previous == null ? "" : previous.material);
        if (previous != null) fresh.prize = prize(player, fresh.specialty, previous.prize);
        return fresh;
    }

    private Progress progress(ServerPlayer player, long now) {
        refresh(now);
        return players.computeIfAbsent(player.getUUID(), unused -> {
            setDirty();
            return newCycle(player, week, null);
        });
    }

    /** Advance only this player's missions. The next real Monday still clears the weekly ledger. */
    public static void resetWeek(ServerPlayer player) {
        long now = System.currentTimeMillis();
        WeeklyTasks tasks = data(player.server);
        Progress previous = tasks.progress(player, now);
        Progress fresh = newCycle(player, previous.cycleWeek + 7, previous);
        fresh.resetAt = now;
        tasks.players.put(player.getUUID(), fresh);
        tasks.setDirty();
    }

    static void active(ServerPlayer player, long wall, long endedAgo, long duration) {
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, wall);
        if (p.onlineMs >= SIX_HOURS) return;
        // An activity probe may span the reset. Lifetime stats still count its entire interval.
        long credit = Math.min(duration, wall - Math.max(tasks.period.start(), p.resetAt) - endedAgo);
        if (credit <= 0) return;
        p.onlineMs = Math.min(SIX_HOURS, p.onlineMs + credit);
        tasks.setDirty();
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            WeeklyTasks tasks = data(player.server);
            tasks.sessions.login(player);
            if (ActivePlaytime.human(player)) tasks.lockReminders.login(player.getUUID(), System.currentTimeMillis());
        }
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
        if (event.getEntity() instanceof ServerPlayer player) {
            WeeklyTasks tasks = data(player.server);
            tasks.sessions.logout(player);
            if (ActivePlaytime.human(player)) tasks.lockReminders.logout(player.getUUID());
        }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        WeeklyTasks tasks = data(event.getServer());
        tasks.sessions.advance();
        tasks.lockReminders.tick(event.getServer(), System.currentTimeMillis());
    }

    // Like CommissionBook.notify, show either the new counter or the ready message, never both.
    // Only committed mission changes come here. Inventory previews and active time stay silent.
    private static void notifyProgress(ServerPlayer player, String task, int current, int target, Object... args) {
        Component title = Component.translatable(WEEKLY + task, args);
        player.displayClientMessage(current >= target
            ? Component.translatable(WEEKLY + "ready_named_message", title)
            : Component.translatable(WEEKLY + "progress_message", title, current, target), true);
    }

    public static void dailyComplete(ServerPlayer player) {
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, System.currentTimeMillis());
        int target = 5;
        if (p.bonuses < target) {
            p.bonuses++;
            tasks.setDirty();
            notifyProgress(player, "bonus", p.bonuses, target);
        }
    }

    public static void onPot(ServerPlayer player) {
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, System.currentTimeMillis());
        int target = 10;
        if (p.pots < target) {
            p.pots++;
            tasks.setDirty();
            notifyProgress(player, "pots", p.pots, target);
        }
    }

    public static void onInvader(ServerPlayer player) {
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, System.currentTimeMillis());
        int target = 5;
        if (p.invaders < target) {
            p.invaders++;
            tasks.setDirty();
            notifyProgress(player, "invaders", p.invaders, target);
        }
    }

    public static WeeklyView view(ServerPlayer player) {
        long now = System.currentTimeMillis();
        WeeklyTasks tasks = data(player.server);
        Progress p = tasks.progress(player, now);
        if (p.prize.isEmpty()) {
            p.prize = prize(player, p.specialty, "");
            tasks.setDirty();
        }
        Inventory inventory = player.getInventory();
        return new WeeklyView(tasks.week, p.bonuses, p.pots, p.materialPaid, p.specialtyPaid, p.invaders,
            (int) (p.onlineMs / 60000), p.specialty, p.material, count(inventory, item(p.material), 16),
            count(inventory, item(p.specialty), 5), p.claimed, (int) ((tasks.period.end() - now + 3599999) / 3600000),
            p.prize, p.earnedMask, p.cycleWeek, p.specialtyRerolled, tasks.period.end());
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
    static boolean pack(List<ItemStack> slots, Item item, int count) {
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
        if (!shown.actionId().equals(shownWeek) || player.isSpectator()) return "stale";
        Progress p = tasks.players.get(player.getUUID());
        if (action == WeeklyView.REROLL_SPECIALTY) {
            if (!shown.canRerollSpecialty()) return "stale";
            var alternatives = harvests().stream().filter(id -> !id.equals(p.specialty)).toList();
            if (alternatives.isEmpty()) return "no_alternative";
            p.specialty = alternatives.get(player.getRandom().nextInt(alternatives.size()));
            p.specialtyRerolled = true;
            tasks.setDirty();
            return "rerolled";
        }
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
                        || !pack(copy, BuiltInRegistries.ITEM.get(ResourceLocation.parse(p.prize)), WeeklyView.WEEKLY_SPECIALTIES)
                        || !pack(copy, BlackGoldCard.CARD.get(), WeeklyView.WEEKLY_CARDS)) return "full";
                p.claimed = true;
            } else {
                if (row == WeeklyView.INVADERS && !pack(copy, BlackGoldCard.RESET.get(), 1)) return "full";
                int cards = WeeklyView.shopRefreshCards(row);
                if (cards > 0 && !pack(copy, BlackGoldCard.SHOP_REFRESH.get(), cards)) return "full";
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
        if (bundle || individual) return "success";
        boolean material = action == WeeklyView.MATERIAL;
        int target = shown.target(action);
        notifyProgress(player, material ? "materials" : "specialty", target, target,
            Component.translatable(WEEKLY + "item." + (material ? p.material : p.specialty)));
        return "";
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
            if (p.cycleWeek != week) {
                row.putLong("CycleWeek", p.cycleWeek);
                row.putLong("ResetAt", p.resetAt);
            }
            row.putString("Specialty", p.specialty);
            row.putString("Prize", p.prize);
            row.putString("Material", p.material);
            row.putBoolean("MaterialPaid", p.materialPaid);
            row.putBoolean("SpecialtyPaid", p.specialtyPaid);
            row.putBoolean("SpecialtyRerolled", p.specialtyRerolled);
            row.putBoolean("Claimed", p.claimed);
            row.putInt("EarnedMask", p.earnedMask);
            rows.add(row);
        });
        tag.put("Players", rows);
        return tag;
    }

    private static WeeklyTasks load(CompoundTag tag, HolderLookup.Provider registries) {
        var tasks = new WeeklyTasks();
        // Earlier betas used automatic payouts or weekly format 1. Reset both once on upgrade.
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
            p.cycleWeek = row.contains("CycleWeek", Tag.TAG_LONG) ? row.getLong("CycleWeek") : tasks.week;
            p.resetAt = row.getLong("ResetAt");
            p.specialty = row.getString("Specialty");
            ResourceLocation prize = ResourceLocation.tryParse(row.getString("Prize"));
            if (prize != null && BuiltInRegistries.ITEM.get(prize) != Items.AIR) p.prize = prize.toString();
            String material = row.getString("Material");
            p.material = MATERIALS.contains(material) ? material : "salt";
            p.materialPaid = row.getBoolean("MaterialPaid");
            p.specialtyPaid = row.getBoolean("SpecialtyPaid");
            p.specialtyRerolled = row.getBoolean("SpecialtyRerolled");
            p.claimed = row.getBoolean("Claimed");
            p.earnedMask = row.getInt("EarnedMask");
            tasks.players.put(row.getUUID("Player"), p);
        }
        return tasks;
    }
}
