package cir.test;

import cir.dailyshop.client.ShopNavigation;

final class ShopNavigationTests {
    private static void check(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    static void run() {
        var nav = new ShopNavigation();
        String daily = "daily_shop";
        for (int i = 0; i < 100; i++) {
            nav.openWeekly();
            check(nav.weekly(), "Weekly page did not open");
            check(nav.select(daily, daily, 1) == null && !nav.weekly(), "Local return blocked");
        }
        nav.openWeekly();
        check(daily.equals(nav.select(daily, "", 2)), "Daily request missing");
        check(nav.receive("", 3, false) == null && nav.weekly(), "Inventory update completed navigation");
        check(daily.equals(nav.receive("", 4, true)), "Stale navigation not retried");
        check(nav.receive(daily, 5, false) == null && !nav.weekly(), "Daily reply ignored");
        nav.openWeekly();
        check("shop".equals(nav.select("shop", daily, 5)), "Regular shop request missing");
        check(nav.select(daily, daily, 5) == null, "Concurrent request");
        check(daily.equals(nav.receive("shop", 6, false)), "Did not honor last click");
        check(nav.receive(daily, 7, false) == null && !nav.weekly(), "Last click stayed blocked");
        nav.openWeekly();
        check("".equals(nav.select("", daily, 7)), "Missing switch to commissions");
        check("".equals(nav.receive(daily, 8, true)), "Expected one retry");
        check(nav.receive(daily, 9, true) == null, "Repeated stale loop");
        check("shop".equals(nav.select("shop", daily, 9)), "Rejection blocked future clicks");
        for (int i = 0; i < 40; i++) nav.tick();
        check(nav.select(daily, daily, 9) == null && !nav.weekly(), "Missing response locked tabs");
        System.out.println("[CIR test] 100 weekly/daily round trips, inventory changes, stale replies, rapid clicks and timeout passed");
    }
}
