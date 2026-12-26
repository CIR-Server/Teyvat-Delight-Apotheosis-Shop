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
        // While the dialogue is on top, an old shop reply must never change the visible destination.
        for (int i = 0; i < 1000; i++) {
            nav.reset();
            check(daily.equals(nav.select(daily, "", 17)), "First shop request missing");
            nav.leavePage();
            check(nav.destination() == null && !nav.weekly(), "Departure left a pending view");
            if ((i & 1) == 0) {
                nav.openWeekly();
                check(nav.receive(daily, 18, false) == null && nav.weekly(), "Late reply replaced weekly tasks");
                nav.leavePage();
                check(nav.select(daily, daily, 18) == null && !nav.weekly(), "Shop still blocked");
            } else {
                check(nav.select("", "", 17) == null && "".equals(nav.destination()), "Lost new destination");
                check("".equals(nav.receive(daily, 18, false)), "Late shop reply superseded commissions");
                check(nav.receive("", 19, false) == null && nav.destination() == null, "Commission switch stuck");
            }
        }
        System.out.println("[CIR test] 100 tab changes and 1000 dialogue returns with delayed replies passed");
    }
}
