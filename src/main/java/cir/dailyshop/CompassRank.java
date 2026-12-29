package cir.dailyshop;

/** One completed survey counts at most once, regardless of how many targets were found. */
public enum CompassRank {
    I(1, 600), II(2, 300), ASCENDED(3, 150);

    public static final int REQUIRED = 5;
    private final int level;
    private final int seconds;

    CompassRank(int level, int seconds) {
        this.level = level;
        this.seconds = seconds;
    }

    public int level() { return level; }
    public int cooldownTicks() { return seconds * 20; }

    public static CompassRank forSearches(int searches) {
        return searches >= REQUIRED ? II : I;
    }

    static int afterSearch(int searches, boolean found) {
        return Math.clamp(searches + (found ? 1 : 0), 0, REQUIRED);
    }
}
