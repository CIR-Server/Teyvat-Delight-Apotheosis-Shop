package cir.dailyshop;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;

/** Per-viewer extension of the existing menu snapshot. Outcomes never leave the server before collection. */
public record GuildView(long now, long nextReset, List<Trip> trips, Report report,
                        long reply, String notice, String product, int quantity) {
    public static final int SEND = 218, CLAIM = 219, SCOUT = 220, SYNC = 221;
    public static final int CAPACITY = 2, WINDOW = 24;

    /** One bounded window of a private server-side report. Deadlines are server game ticks. */
    public record Report(boolean scanning, long until, int total, int start, List<Threat> rows) {
        public static final Report IDLE = new Report(false, 0, 0, 0, List.of());
        public static final Report BUSY = new Report(true, 0, 0, 0, List.of());
    }

    public GuildView completed(Report next) {
        // The first busy snapshot and completion can arrive in the same client tick.
        String state = "searching".equals(notice) ? (next.total() == 0 ? "empty" : "scanned") : notice;
        return new GuildView(System.currentTimeMillis(), nextReset, trips, next, reply, state, product, quantity);
    }

    public GuildView withReport(Report next) {
        String state = next.scanning() ? "searching" : next.total() == 0 ? "empty" : "scanned";
        return new GuildView(System.currentTimeMillis(), nextReset, trips, next, reply + 1, state, "", 0);
    }

    public record Threat(String type, String name, int distance, boolean invader, int x, int y, int z, UUID id) {
        public Threat(String type, String name, int distance, boolean invader, int x, int y, int z) {
            this(type, name, distance, invader, x, y, z, new UUID(0, 0));
        }
    }

    /** Zero means available, a positive timestamp reserves a slot until collection, -1 means collected. */
    public record Trip(long day, String product, boolean rare, long finish) {
        public String key() { return day + "/" + product; }
        public boolean reserved() { return finish > 0; }
        public boolean ready(long at) { return reserved() && at >= finish; }
    }

    public static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("teyvatdelight", path));
    }

    public long occupied() {
        return trips.stream().filter(Trip::reserved).count();
    }
}
