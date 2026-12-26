package cir.dailyshop.client;

/** The weekly tab is local. Only a change to the underlying Katheryne page needs a packet. */
public final class ShopNavigation {
    private boolean weekly;
    private String desired;
    private String requested;
    private long revision;
    private int waiting;
    private boolean retried;

    public boolean weekly() {
        return weekly;
    }

    // Null also covers abandoned requests that are draining behind the dialogue or weekly tab.
    public String destination() {
        return desired;
    }

    // Escape cannot unsend an in-flight tab change. Match its reply before the next selection.
    public void leavePage() {
        weekly = false;
        desired = null;
    }

    public void openWeekly() {
        weekly = true;
        desired = null;
    }

    public String select(String key, String active, long frame) {
        desired = key;
        retried = false;
        // Coalesce rapid clicks and apply the last choice to the next acknowledged frame.
        if (requested != null) return null;
        return next(active, frame);
    }

    public String receive(String active, long frame, boolean stale) {
        if (requested == null || frame <= revision) return null;
        // Backpacks and missions can update the frame before the store reply arrives.
        if (!requested.equals(active) && !stale) return null;
        requested = null;
        if (desired == null) return null;
        if (stale && retried) {
            desired = null;
            return null;
        }
        retried = stale;
        return next(active, frame);
    }

    private String next(String active, long frame) {
        if (desired.equals(active)) {
            weekly = false;
            desired = null;
            return null;
        }
        revision = frame;
        waiting = 40;
        requested = desired;
        return requested;
    }

    public void tick() {
        if (requested != null && --waiting == 0) requested = desired = null;
    }

    public void reset() {
        weekly = false;
        requested = desired = null;
    }
}
