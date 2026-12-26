package cir.dailyshop;

import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.saveddata.SavedData;

/** One board per player across dimensions and guild branches. Independent of the two shop cards. */
public final class Expeditions extends SavedData {
    private static final Factory<Expeditions> FACTORY = new Factory<>(Expeditions::new, Expeditions::load);
    private static final long HOUR = 3_600_000L;
    // Teyvat Delight groups mint, Noctilucous Jade and local specialties under the same tag.
    private static final List<String> COMMON = List.of(
        "sweet_flower", "mint", "yeboshi", "snapdragon", "raspberry", "sumeru_rose",
        "grainfruit", "horsetail", "sunsettia", "pinecone");
    private static final List<String> SPECIAL = List.of(
        "small_lamp_grass", "windwheel_aster", "calla_lily", "jueyun_chili", "glaze_lily",
        "mufeng_mushroom", "jinxin_flower", "fluorescent_fungus", "sea_ganoderma", "dendrobium",
        "frostlamp_flower", "yunyan_lieye", "windblume", "pink_windblume", "yellow_windblume",
        "purple_windblume", "wolfhook", "valberry", "dandelion_seeds", "cecilia", "shipo",
        "jinghuagusui", "starconch", "coral_pearl", "empty_feather_moth");

    private final Map<UUID, Board> boards = new HashMap<>();
    private record Assignment(GuildView.Trip trip, int reward) {}

    private static final class Board {
        private long day = Long.MIN_VALUE;
        private final List<Assignment> rows = new ArrayList<>(8);

        void draw(List<String> pool, boolean rare, RandomSource random) {
            var available = new ArrayList<>(pool);
            available.removeIf(path -> GuildView.item(path) == Items.AIR);
            for (var row : rows) available.remove(row.trip.product());
            for (int n = 0; n < 3 && !available.isEmpty(); n++) {
                String path = available.remove(random.nextInt(available.size()));
                rows.add(new Assignment(new GuildView.Trip(day, path, rare, 0), 0));
            }
        }

        int find(String key) {
            for (int i = 0; i < rows.size(); i++) if (rows.get(i).trip.key().equals(key)) return i;
            return -1;
        }
    }

    public static Expeditions get(ServerPlayer player) {
        return player.server.overworld().getDataStorage().computeIfAbsent(FACTORY, "teyvatshop_expeditions");
    }

    /** Called on the server thread. Time and the previous response come exclusively from the server. */
    public GuildView apply(ServerPlayer player, long now, int action, String key, GuildView previous) {
        var period = WeeklyTasks.period(now, ZoneId.systemDefault());
        Board board = boards.computeIfAbsent(player.getUUID(), id -> new Board());
        if (board.day < period.day()) {
            board.day = period.day();
            board.rows.removeIf(row -> !row.trip.reserved());
            board.draw(COMMON, false, player.getRandom());
            board.draw(SPECIAL, true, player.getRandom());
            setDirty();
        }

        long reply = previous == null ? 0 : previous.reply();
        var report = previous == null ? GuildScout.status(player) : previous.report();
        int amount = 0;
        String product = "";
        String notice = action == 0 || action == GuildView.SYNC ? "" : "stale";
        int index = board.find(key);
        if (index >= 0) {
            Assignment row = board.rows.get(index);
            var trip = row.trip;
            product = trip.product();
            if (action == GuildView.SEND && trip.finish() == 0 && trip.day() == board.day) {
                if (board.rows.stream().filter(r -> r.trip.reserved()).count() >= GuildView.CAPACITY) {
                    notice = "busy";
                } else {
                    RandomSource random = player.getRandom();
                    int reward = trip.rare() ? (random.nextInt(4) == 0 ? 0 : 1 + random.nextInt(4))
                        : 3 + random.nextInt(6);
                    long due = now + (trip.rare() ? 20 : 12) * HOUR;
                    board.rows.set(index, new Assignment(new GuildView.Trip(board.day, product, trip.rare(), due), reward));
                    notice = "started";
                    setDirty();
                }
            } else if (action == GuildView.CLAIM && trip.reserved()) {
                if (!trip.ready(now)) {
                    notice = "early";
                } else if (row.reward > 0 && !pay(player, product, row.reward)) {
                    notice = "full";
                } else {
                    amount = row.reward;
                    notice = amount == 0 ? "failed" : "reward";
                    if (trip.day() < board.day) board.rows.remove(index);
                    else board.rows.set(index, new Assignment(new GuildView.Trip(board.day, product, trip.rare(), -1), 0));
                    setDirty();
                }
            }
        }
        return new GuildView(now, period.nextDay(), board.rows.stream().map(Assignment::trip).toList(),
            report, action == 0 ? reply : reply + 1, notice, product, amount);
    }

    private static boolean pay(ServerPlayer player, String product, int count) {
        var inventory = player.getInventory();
        var slots = new ArrayList<>(inventory.items.stream().map(ItemStack::copy).toList());
        if (!WeeklyTasks.pack(slots, GuildView.item(product), count)) return false;
        for (int i = 0; i < slots.size(); ++i) {
            if (!ItemStack.matches(inventory.items.get(i), slots.get(i))) inventory.setItem(i, slots.get(i));
        }
        inventory.setChanged();
        return true;
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag players = new ListTag();
        boards.forEach((id, board) -> {
            CompoundTag owner = new CompoundTag();
            owner.putUUID("UUID", id);
            owner.putLong("Day", board.day);
            ListTag rows = new ListTag();
            for (var a : board.rows) {
                CompoundTag row = new CompoundTag();
                row.putString("Product", a.trip.product());
                row.putLong("Day", a.trip.day());
                row.putLong("Finish", a.trip.finish());
                row.putInt("Count", a.reward);
                rows.add(row);
            }
            owner.put("Trips", rows);
            players.add(owner);
        });
        tag.put("Players", players);
        return tag;
    }

    public static Expeditions load(CompoundTag tag, HolderLookup.Provider registries) {
        var data = new Expeditions();
        for (var entry : tag.getList("Players", Tag.TAG_COMPOUND)) {
            CompoundTag owner = (CompoundTag) entry;
            if (!owner.hasUUID("UUID")) continue;
            Board board = new Board();
            board.day = owner.getLong("Day");
            for (var value : owner.getList("Trips", Tag.TAG_COMPOUND)) {
                CompoundTag row = (CompoundTag) value;
                String path = row.getString("Product");
                boolean rare = SPECIAL.contains(path);
                if (!rare && !COMMON.contains(path)) continue;
                var trip = new GuildView.Trip(row.getLong("Day"), path, rare, row.getLong("Finish"));
                int count = row.getInt("Count");
                if (board.find(trip.key()) >= 0 || count < 0 || count > (rare ? 4 : 8)) continue;
                board.rows.add(new Assignment(trip, count));
            }
            data.boards.put(owner.getUUID("UUID"), board);
        }
        return data;
    }
}
