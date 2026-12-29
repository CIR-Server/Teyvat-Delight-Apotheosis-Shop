package cir.dailyshop.client;

import cir.dailyshop.BlackGoldCard;
import cir.dailyshop.GuildView;
import cir.dailyshop.GuildView.Threat;
import cir.dailyshop.GuildView.Trip;
import cir.dailyshop.ScoutTracking;
import cir.dailyshop.WeeklyView;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneMenu;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneNetwork;
import com.guoche.teyvatdelight.entity.katheryne.KatheryneSnapshot;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.Util;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/** A single dialogue layer over the live, server-owned Katheryne menu. */
public final class GuildDialog extends Screen {
    private enum Page {
        MAIN, ASK, COMPASS, ASCENSION, HARVEST, PLANTING, FIELDS, FOOD, ELEMENTS, BEGINNER, COMMISSIONS, SHOP_RULES,
        TRIPS, CONFIRM, SCOUT, TRACK, FAREWELL
    }

    private record Question(String id, Item icon, Page followUp) {
        Question(String id, String item) { this(id, GuildView.item(item), null); }
        Question(String id, Item icon) { this(id, icon, null); }
        Question(String id, String itemId, Item fallback) {
            this(id, BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(itemId)).orElse(fallback));
        }
    }

    private static Component faq(String id, String part) {
        return Component.translatable("gui.teyvatshop.faq." + id + "." + part);
    }

    private static Question compassGuide() {
        return new Question("compass_guide", BlackGoldCard.COMPASS.get(), Page.COMPASS);
    }

    private static List<Question> questions(Page page) {
        return switch (page) {
            case ASK -> List.of(
                new Question("specialty", GuildView.item("starconch"), Page.HARVEST),
                new Question("planting", Items.IRON_HOE, Page.PLANTING),
                compassGuide(),
                new Question("food", Items.MUSHROOM_STEW, Page.FOOD),
                new Question("elements", Items.TRIDENT, Page.ELEMENTS),
                new Question("beginner", Items.KNOWLEDGE_BOOK, Page.BEGINNER),
                new Question("commissions", Items.CLOCK, Page.COMMISSIONS),
                new Question("shop_rules", Items.EMERALD, Page.SHOP_RULES));
            case COMPASS -> List.of(
                new Question("compass", BlackGoldCard.COMPASS.get()),
                new Question("cave_compass", Items.CHEST),
                new Question("compass_upgrade", Items.EXPERIENCE_BOTTLE),
                new Question("compass_rules", Items.CLOCK),
                new Question("ascension", BlackGoldCard.ASCENDED.get(), Page.ASCENSION));
            case ASCENSION -> List.of(
                new Question("ascend_card", BlackGoldCard.CARD.get()),
                new Question("ascend_search", Items.DIAMOND_ORE),
                new Question("ascend_strike", Items.LIGHTNING_ROD),
                new Question("ascend_damage", Items.ANVIL),
                new Question("ascend_time", Items.CLOCK));
            case FOOD -> List.of(
                new Question("cooking", "farmersdelight:cooking_pot", Items.CAULDRON),
                new Question("recipes", Items.KNOWLEDGE_BOOK),
                new Question("create_bakes", "create:sweet_roll", Items.BREAD),
                new Question("builders_tea", "create:builders_tea", Items.GLASS_BOTTLE),
                new Question("deliver_food", "sweet_madame"),
                new Question("pot_progress", Items.BOWL));
            case BEGINNER -> List.of(
                new Question("reactions", Items.BLAZE_POWDER),
                new Question("recipes", Items.KNOWLEDGE_BOOK),
                new Question("recognize_specialty", "starconch"),
                compassGuide(),
                new Question("expeditions", Items.MAP));
            case COMMISSIONS -> List.of(
                new Question("objectives", Items.WRITABLE_BOOK),
                new Question("refresh", Items.CLOCK),
                new Question("refresh_blocked", Items.BARRIER),
                new Question("daily_bonus", "primogem"),
                new Question("weekly_specialty", "coral_pearl"),
                new Question("weekly_points", Items.BOOK));
            case SHOP_RULES -> List.of(
                new Question("restock", Items.CLOCK),
                new Question("lock", BlackGoldCard.SHOP_LOCK.get()),
                new Question("perfect_gem", Items.AMETHYST_SHARD),
                new Question("refresh_card", BlackGoldCard.SHOP_REFRESH.get()),
                new Question("earn_cards", Items.WRITABLE_BOOK),
                new Question("reset_card", BlackGoldCard.RESET.get()));
            case HARVEST -> List.of(
                compassGuide(),
                new Question("cooling", "jinxin_flower"),
                new Question("fuel", "jinxin_flower_bud"),
                new Question("dandelion", "dandelion_seeds"),
                new Question("windblume", "pink_windblume"),
                new Question("pearl", "coral_pearl"),
                new Question("wild", "empty_feather_moth"));
            case PLANTING -> List.of(
                new Question("seeds", "seed_dispensary"),
                new Question("jade", "xuan_ci_jade_field"),
                new Question("glebe", "ni_ci_zhi_field"),
                new Question("meadow", "chu_ci_zhu_field"),
                new Question("mineral", "xuan_ci_pu_field"),
                new Question("fields", Items.CRAFTING_TABLE, Page.FIELDS));
            case ELEMENTS -> List.of(
                new Question("cryo", Items.PACKED_ICE),
                new Question("pyro", Items.BLAZE_POWDER),
                new Question("electro", Items.TRIDENT),
                new Question("anemo", Items.WIND_CHARGE));
            case FIELDS -> List.of(
                new Question("craft_jade", "xuan_ci_jade_field"),
                new Question("craft_glebe", "ni_ci_zhi_field"),
                new Question("craft_meadow", "chu_ci_zhu_field"),
                new Question("craft_mineral", "xuan_ci_pu_field"));
            default -> List.of();
        };
    }

    private static final Component ROLE = text("role");
    private final KatheryneMenu menu;
    private final Consumer<String> openPage;
    private final List<Choice> routes = new ArrayList<>();
    private Page page = Page.MAIN;
    private Page compassParent = Page.ASK;
    private Component speech, teamStatus;
    private List<FormattedCharSequence> lines = List.of();
    private KatheryneSnapshot source;
    private GuildView view;
    private Trip selection;
    private long received, exitAt, waitingSince, lastSecond = -1;
    private int waiting, pageIndex, boxWidth, boxY, rightX, choiceWidth, y, rowStep;
    private boolean dirty;
    private long markerRevision = GuildMarker.revision(), markerSent;
    private UUID confirmTarget;
    private boolean markerPending;
    private Choice scoutChoice;
    private Button rescan;
    private String scoutPages;
    private int scoutSeconds = -1;
    private long showSpinnerUntil;
    private boolean spinnerVisible;
    private static final int[] SPIN_X = {0, 4, 6, 4, 0, -4, -6, -4};
    private static final int[] SPIN_Y = {-6, -4, 0, 4, 6, 4, 0, -4};

    public GuildDialog(KatheryneMenu menu, Consumer<String> openPage) {
        this(menu, openPage, true);
    }

    public GuildDialog(KatheryneMenu menu, Consumer<String> openPage, boolean greeting) {
        super(Component.translatable("entity.teyvatdelight.katheryne"));
        this.menu = menu;
        this.openPage = openPage;
        speech = text(greeting ? "hello" : "more");
        read();
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.cir_daily_shop.guild." + key, args);
    }

    private boolean present() {
        return minecraft.player != null && minecraft.player.containerMenu == menu && minecraft.screen == this;
    }

    private void read() {
        if (source == menu.snapshot()) return;
        source = menu.snapshot();
        var data = WeeklyView.read(source.commissions());
        if (data == null || data.cirGuild() == null) return;
        var next = data.cirGuild();
        if (next.equals(view)) return;
        var old = view;
        view = next;
        received = Util.getMillis();
        if (old == null) return;
        boolean rolled = old.nextReset() != next.nextReset();
        boolean scanDone = old.report().scanning() && !next.report().scanning();
        if (scanDone && page == Page.SCOUT) {
            pageIndex = 0;
            speech = text(next.report().total() == 0 ? "empty" : "scanned", next.report().total());
        }
        if (next.reply() != old.reply()) {
            int request = waiting;
            waiting = 0;
            if (request == GuildView.SCOUT && page == Page.SCOUT) {
                if (next.report().scanning() || next.report().total() == 0) pageIndex = 0;
                speech = text(next.notice().isEmpty() ? "stale" : next.notice(), next.report().total());
            } else if (request != 0 && page == Page.TRIPS && !next.notice().isEmpty()) {
                Component product = next.product().isEmpty() ? Component.empty() : GuildView.item(next.product()).getDescription();
                speech = text(next.notice(), product, next.quantity());
            }
        }
        if (rolled && (page == Page.CONFIRM || page == Page.TRIPS)) change(Page.TRIPS, text("new_day"));
        if (page == Page.SCOUT || page == Page.TRIPS || page == Page.MAIN && scanDone) dirty = true;
    }

    // Ignore client wall-clock settings. The server checks the deadline again on collection.
    private long now() { return view.now() + Math.max(0L, Util.getMillis() - received); }

    private void send(int kind, String key) {
        send(kind, key, 0);
    }

    private void send(int kind, String key, int index) {
        if (!present() || waiting != 0) return;
        if (source != menu.snapshot()) read();
        waiting = kind;
        waitingSince = Util.getMillis();
        KatheryneNetwork.sendAction(menu.containerId, kind, index, source.revision(), key);
        dirty = true;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (!present()) return;
        if (page == Page.FAREWELL && Util.getMillis() >= exitAt) {
            closeMenu();
            return;
        }
        read();
        if (markerRevision != GuildMarker.revision()) {
            markerRevision = GuildMarker.revision();
            String notice = GuildMarker.notice();
            if (!notice.isEmpty()) markerPending = false;
            if (page == Page.TRACK && (!GuildMarker.matches(confirmTarget) || GuildMarker.tracking())) {
                page = Page.SCOUT;
                confirmTarget = null;
            }
            if (page == Page.SCOUT) {
                if (notice.equals("track_marked") && GuildMarker.active()) {
                    speech = text("marked", GuildMarker.name(), GuildMarker.position().toShortString());
                } else if (!notice.isEmpty()) speech = text(notice);
                dirty = true;
            }
        }
        if (markerPending && Util.getMillis() - markerSent >= 5_000) {
            markerPending = false;
            if (page == Page.SCOUT) say(text("timeout"));
        }
        if (waiting != 0 && Util.getMillis() - waitingSince >= 5_000) {
            waiting = 0;
            if (page == Page.SCOUT || page == Page.TRIPS) say(text("timeout"));
        }
        if (page == Page.TRIPS && view != null && lastSecond != now() / 1000) updateTrips();
        if (page == Page.SCOUT && spinnerVisible && !loading()) dirty = true;
        if (dirty) rebuildWidgets();
        if (view != null && (scoutChoice != null || rescan != null)) updateScoutClock();
    }

    private void change(Page next, Component message) {
        if (next == Page.COMPASS && page != Page.ASCENSION) compassParent = page;
        page = next;
        pageIndex = 0;
        say(message);
    }

    private void say(Component message) {
        speech = message;
        dirty = true;
    }

    private void closeMenu() {
        if (present()) minecraft.player.closeContainer();
    }

    private void enter(String key) {
        if (!present()) return;
        if (key.equals("daily_shop") && menu.snapshot().stores().headers().stream()
                .noneMatch(h -> "daily_shop".equals(h.id()) && !h.locked())) {
            var fallback = menu.snapshot().stores().headers().stream().filter(h -> !h.locked())
                .map(h -> h.id()).findFirst();
            if (fallback.isEmpty()) {
                say(text("locked"));
                return;
            }
            key = fallback.get();
        }
        minecraft.popGuiLayer();
        openPage.accept(key);
    }

    @Override public void onClose() {
        // Do not overlap requests from two pages. The inventory key always exits the menu.
        if (waiting != 0 && (page == Page.SCOUT || page == Page.TRIPS)) return;
        switch (page) {
            case MAIN, FAREWELL -> closeMenu();
            case CONFIRM -> change(Page.TRIPS, text("dispatch_info"));
            case TRACK -> {
                confirmTarget = null;
                page = Page.SCOUT;
                dirty = true;
            }
            case HARVEST, PLANTING, FOOD, ELEMENTS, BEGINNER, COMMISSIONS, SHOP_RULES -> change(Page.ASK, text("ask_info"));
            case ASCENSION -> change(Page.COMPASS, faq("compass_guide", "a"));
            case COMPASS -> change(compassParent, switch (compassParent) {
                case HARVEST -> faq("specialty", "a");
                case BEGINNER -> faq("beginner", "a");
                default -> text("ask_info");
            });
            case FIELDS -> change(Page.PLANTING, faq("planting", "a"));
            default -> change(Page.MAIN, text("more"));
        }
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (minecraft.options.keyInventory.matches(key, scan)
                || page == Page.FAREWELL && (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_SPACE)) {
            closeMenu();
            return true;
        }
        if (dirty && key != GLFW.GLFW_KEY_ESCAPE) return true;
        return super.keyPressed(key, scan, mods);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (page == Page.FAREWELL && button == 0) {
            closeMenu();
            return true;
        }
        return dirty || super.mouseClicked(x, y, button);
    }

    @Override public Component getNarrationMessage() {
        if (page == Page.TRACK) return text("track_button").copy().append(" ").append(GuildMarker.name())
                .append(" ").append(text("track_terms"));
        return title.copy().append(" ").append(ROLE).append(" ").append(speech);
    }

    // Vanilla prefers breaking at spaces even when that separates a Chinese number from its unit.
    // Give complete sentences priority, then defer overlong lines to the active resource-pack font.
    private List<FormattedCharSequence> wrapSpeech(Component speech, int maxWidth) {
        String message = speech.getString();
        if (font.width(message) <= maxWidth || !message.matches(".*[。！？].*")) return font.split(speech, maxWidth);
        List<FormattedCharSequence> result = new ArrayList<>();
        String line = "";
        for (String sentence : message.split("(?<=[。！？])")) {
            if (!line.isEmpty() && font.width(line + sentence) > maxWidth) {
                result.addAll(font.split(Component.literal(line), maxWidth));
                line = "";
            }
            line += sentence;
        }
        if (!line.isEmpty()) result.addAll(font.split(Component.literal(line), maxWidth));
        return result;
    }

    @Override protected void init() {
        dirty = false;
        routes.clear();
        scoutChoice = null;
        rescan = null;
        scoutSeconds = -1;
        spinnerVisible = false;
        if (page == Page.TRACK) {
            initTracking();
            return;
        }
        boxWidth = Math.min(width - 16, 560);
        teamStatus = null;
        lines = wrapSpeech(speech, boxWidth - 28);
        int boxHeight = Math.max(58, 34 + lines.size() * (font.lineHeight + 1));
        boxY = height - boxHeight - 7;
        if (page == Page.FAREWELL || view == null) return;
        boolean listing = page == Page.TRIPS || page == Page.SCOUT;
        List<Question> topics = questions(page);
        choiceWidth = listing ? Mth.clamp(width * 5 / 9, 205, 278) :
            (!topics.isEmpty() ? Mth.clamp(width / 2, 195, 232) : Mth.clamp(width / 3, 153, 202));
        choiceWidth = Math.min(width - 24, choiceWidth);
        rightX = width - choiceWidth - Mth.clamp(width / 28, 9, 32);
        boolean showOtherQuestions = !topics.isEmpty() && page != Page.ASK;
        int rows = topics.isEmpty() ? 7 : topics.size() + (showOtherQuestions ? 2 : 1);
        rowStep = Math.min(24, (boxY - 6) / rows);
        y = Math.max(3, (boxY - rowStep * rows) / 2);
        if (page != Page.MAIN) {
            var back = Button.builder(text("back"), b -> onClose()).bounds(7, 7, 65, 20).build();
            back.active = waiting == 0;
            addRenderableWidget(back);
        }
        switch (page) {
            case MAIN -> {
                add(text("daily"), Items.WRITABLE_BOOK, () -> enter(""));
                add(text("weekly"), Items.BOOK, () -> enter(WeeklyView.TAB));
                add(text("dispatch"), Items.MAP, () -> {
                    change(Page.TRIPS, text("dispatch_info"));
                    send(GuildView.SYNC, "");
                });
                scoutChoice = add(text("scout"), Items.SPYGLASS, this::openScout);
                updateScoutClock();
                add(text("shop"), Items.EMERALD, () -> enter("daily_shop"));
                addQuestionMenu("ask");
                farewell();
            }
            case ASK, COMPASS, ASCENSION, HARVEST, PLANTING, FIELDS, FOOD, ELEMENTS, BEGINNER, COMMISSIONS, SHOP_RULES -> {
                for (Question topic : topics) {
                    add(faq(topic.id(), "q"), topic.icon(), () -> {
                        Component answer = faq(topic.id(), "a");
                        if (topic.followUp() == null) say(answer);
                        else change(topic.followUp(), answer);
                    });
                }
                if (showOtherQuestions) addQuestionMenu("other_questions");
                farewell();
            }
            case TRIPS -> trips();
            case CONFIRM -> {
                y = boxY / 2 - rowStep;
                add(text("send"), GuildView.item(selection.product()), () -> {
                    change(Page.TRIPS, text("sending"));
                    send(GuildView.SEND, selection.key());
                });
                add(text("cancel"), Items.BARRIER, this::onClose);
            }
            case SCOUT -> scouts();
            case TRACK, FAREWELL -> { }
        }
    }

    private void addQuestionMenu(String label) {
        add(text(label), GuildSkin::questionBubble, () -> change(Page.ASK, text("ask_info")));
    }

    private void farewell() {
        add(text("bye"), Items.OAK_DOOR, () -> {
            String name = minecraft.player.getGameProfile().getName();
            change(Page.FAREWELL, text("farewell", Component.literal(name)));
            exitAt = Util.getMillis() + 3_500;
        });
    }

    @FunctionalInterface
    private interface Icon {
        void draw(GuiGraphics graphics, int x, int y, boolean highlighted);
    }

    private Choice add(Component message, Item item, Runnable press) {
        ItemStack stack = new ItemStack(item);
        return add(message, (g, x, y, highlighted) -> g.renderItem(stack, x, y), press);
    }

    private Choice add(Component message, Icon icon, Runnable press) {
        var button = new Choice(rightX, y, choiceWidth, rowStep - 2, message, icon, press);
        addRenderableWidget(button);
        y += rowStep;
        return button;
    }

    private void select(Trip trip) {
        if (waiting != 0 || view == null || !view.trips().contains(trip)) return;
        if (trip.ready(now())) {
            send(GuildView.CLAIM, trip.key());
        } else if (trip.finish() == 0 && view.occupied() < GuildView.CAPACITY) {
            selection = trip;
            change(Page.CONFIRM, text(trip.rare() ? "rare" : "common", GuildView.item(trip.product()).getDescription()));
        }
    }

    /** Keep six daily routes and up to two older expeditions reachable on a 320x240 GUI. */
    private int paginate(int count, int step) {
        rowStep = step;
        int capacity = Math.max(1, (boxY - 31) / step);
        if (page == Page.SCOUT) {
            // Every GUI page fits in exactly one bounded network window, even after a resize.
            capacity = Math.min(capacity, GuildView.WINDOW);
            while (GuildView.WINDOW % capacity != 0) --capacity;
            if (pageIndex * capacity < view.report().start()
                    || pageIndex * capacity >= view.report().start() + GuildView.WINDOW) {
                pageIndex = view.report().start() / capacity;
            }
        }
        int pages = Math.max(1, (count + capacity - 1) / capacity);
        pageIndex = Mth.clamp(pageIndex, 0, pages - 1);
        y = 6;
        int navY = boxY - 24;
        if (pages > 1) {
            pager("<", rightX, navY, -1, capacity, pageIndex > 0);
            pager(">", rightX + choiceWidth - 30, navY, 1, capacity, pageIndex < pages - 1);
        }
        if (page == Page.TRIPS) {
            Component label = text("capacity", view.occupied(), GuildView.CAPACITY);
            if (pages > 1) label = label.copy().append("   " + (pageIndex + 1) + "/" + pages);
            teamStatus = label;
        } else {
            scoutPages = pages > 1 ? "   " + (pageIndex + 1) + "/" + pages : "";
            rescan = Button.builder(text("rescan"), b -> openScout())
                .bounds(rightX + 32, navY, choiceWidth - 64, 20).build();
            addRenderableWidget(rescan);
            updateScoutClock();
        }
        return capacity;
    }

    private void pager(String label, int x, int y, int delta, int capacity, boolean enabled) {
        var button = Button.builder(Component.literal(label), b -> {
            pageIndex += delta;
            if (page == Page.SCOUT) {
                int start = pageIndex * capacity / GuildView.WINDOW * GuildView.WINDOW;
                if (start != view.report().start()) send(GuildView.SCOUT, "", start);
            }
            dirty = true;
        }).bounds(x, y, 30, 20).build();
        button.active = enabled && waiting == 0 && !markerPending;
        addRenderableWidget(button);
    }

    private void trips() {
        int capacity = paginate(view.trips().size(), 22);
        int start = pageIndex * capacity;
        for (var trip : view.trips().subList(start, Math.min(start + capacity, view.trips().size()))) {
            var item = GuildView.item(trip.product());
            Choice button = add(item.getDescription(), item, () -> select(trip));
            button.trip = trip;
            button.setTooltip(Tooltip.create(text(trip.rare() ? "rare" : "common", item.getDescription())));
            routes.add(button);
        }
        updateTrips();
    }

    private void updateTrips() {
        long at = now();
        lastSecond = at / 1000;
        boolean space = view.occupied() < GuildView.CAPACITY;
        for (Choice row : routes) {
            Trip t = row.trip;
            row.active = waiting == 0 && (t.ready(at) || t.finish() == 0 && space);
            if (t.finish() < 0) row.status = text("collected");
            else if (t.ready(at)) row.status = text("claim");
            else if (t.finish() == 0) row.status = text(t.rare() ? "twenty" : "twelve");
            else {
                long seconds = (t.finish() - at + 999) / 1000;
                row.status = Component.literal(String.format(Locale.ROOT, "%02d:%02d:%02d",
                    seconds / 3600, seconds / 60 % 60, seconds % 60));
            }
        }
    }

    private void requestMarker(UUID id, int action) {
        if (!present() || waiting != 0 || markerPending || id == null) return;
        markerPending = true;
        markerSent = Util.getMillis();
        dirty = true;
        PacketDistributor.sendToServer(new ScoutTracking.Request(id, action));
    }

    // Keep the chosen UUID through the dialog. A removed or replaced target cannot be charged.
    private void initTracking() {
        boxWidth = Math.min(width - 24, 310);
        lines = wrapSpeech(text("track_terms"), boxWidth - 34);
        boxY = (height - (80 + lines.size() * (font.lineHeight + 1))) / 2;
        int buttonY = height - boxY - 31;
        addRenderableWidget(Button.builder(text("cancel"), b -> onClose())
            .bounds(width / 2 - 108, buttonY, 104, 20).build());
        var pay = new TrackingPaymentButton(width / 2 + 4, buttonY, b -> {
            UUID id = confirmTarget;
            onClose();
            if (GuildMarker.matches(id) && !GuildMarker.tracking()) requestMarker(id, 2);
            else say(text("track_stale"));
        });
        pay.active = !markerPending && waiting == 0 && GuildMarker.matches(confirmTarget) && !GuildMarker.tracking();
        addRenderableWidget(pay);
    }

    private static final class TrackingPaymentButton extends Button {
        private final Component label = text("track_pay_label");
        private final ItemStack mora = new ItemStack(GuildView.item("mora"));
        private final String amount = "x " + ScoutTracking.COST;

        TrackingPaymentButton(int x, int y, OnPress press) {
            // Keep the full price in the button's spoken label.
            super(x, y, 104, 20, text("track_pay", ScoutTracking.COST), press, DEFAULT_NARRATION);
        }

        @Override public void renderString(GuiGraphics g, Font font, int color) {
            int gap = 4, iconSize = 16;
            int labelWidth = font.width(label);
            int total = labelWidth + gap + iconSize + gap + font.width(amount);
            int x = getX() + (width - total) / 2;
            int iconX = x + labelWidth + gap;
            int textY = getY() + (height - 8) / 2;
            g.drawString(font, label, x, textY, color);
            g.renderItem(mora, iconX, getY() + (height - iconSize) / 2);
            g.drawString(font, amount, iconX + iconSize + gap, textY, color);
        }
    }

    private void drawTracking(GuiGraphics g) {
        int left = (width - boxWidth) / 2, center = width / 2;
        g.fill(0, 0, width, height, 0x88000000);
        GuildSkin.panel(g, left, boxY, boxWidth, height - 2 * boxY);
        g.drawCenteredString(font, text("track_button"), center, boxY + 9, GuildSkin.GOLD);
        g.drawCenteredString(font, font.plainSubstrByWidth(GuildMarker.name().getString(), boxWidth - 26),
            center, boxY + 22, GuildSkin.TEXT);
        GuildSkin.divider(g, left + 9, boxY + 34, boxWidth - 18);
        int lineY = boxY + 41;
        for (var line : lines) {
            g.drawCenteredString(font, line, center, lineY, GuildSkin.TEXT);
            lineY += font.lineHeight + 1;
        }
    }

    private long remainingTicks() {
        return Math.max(0, view.report().until() - (minecraft.level == null ? 0 : minecraft.level.getGameTime()));
    }

    private void openScout() {
        if (markerPending || waiting != 0) return;
        // A fast local response should still leave time for one turn of the spinner.
        showSpinnerUntil = remainingTicks() == 0 ? Util.getMillis() + 400 : 0;
        change(Page.SCOUT, text("searching"));
        send(GuildView.SCOUT, "");
    }

    private boolean loading() {
        return view.report().scanning() || waiting == GuildView.SCOUT || Util.getMillis() < showSpinnerUntil;
    }

    private void updateScoutClock() {
        int seconds = (int) ((remainingTicks() + 19) / 20);
        if (seconds == scoutSeconds) return;
        scoutSeconds = seconds;
        String time = seconds > 0 ? String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60) : "";
        if (scoutChoice != null) {
            scoutChoice.status = view.report().scanning() ? text("locating") : Component.literal(time);
        }
        if (rescan != null) {
            rescan.active = seconds == 0 && !markerPending && waiting == 0;
            rescan.setMessage((seconds > 0 ? text("cooldown", time) : text("rescan")).copy().append(scoutPages));
        }
    }

    private void scouts() {
        if (loading()) {
            spinnerVisible = true;
            var progress = new Button(rightX, 6, choiceWidth, 26, text("locating"), b -> {}, narration -> narration.get()) {
                @Override public void renderString(GuiGraphics g, Font font, int color) {
                    int mid = getY() + height / 2;
                    int x = getX() + (width - font.width(getMessage()) - 22) / 2;
                    int frame = (int) (Util.getMillis() / 50 % 8);
                    for (int i = 0; i < 8; i++) {
                        int j = (i + frame) % 8;
                        int left = x + 7 + SPIN_X[j], top = mid + SPIN_Y[j];
                        g.fill(left - 1, top - 1, left + 2, top + 2, (0x38 + 28 * i) << 24 | 0xffd57d);
                    }
                    g.drawString(font, getMessage(), x + 22, mid - 4, GuildSkin.TEXT);
                }
            };
            progress.active = false;
            addRenderableWidget(progress);
            return;
        }
        if (GuildMarker.active()) {
            int buttonWidth = Math.min(114, rightX - 15);
            var clear = Button.builder(text("unmark"), b -> requestMarker(GuildMarker.id(), 0))
                .bounds(7, 29, buttonWidth, 20).build();
            clear.active = waiting == 0 && !markerPending;
            addRenderableWidget(clear);
            var track = Button.builder(text(GuildMarker.tracking() ? "track_active" : "track_button"), b -> {
                if (!GuildMarker.active() || GuildMarker.tracking()) return;
                confirmTarget = GuildMarker.id();
                page = Page.TRACK;
                dirty = true;
            }).bounds(7, 51, buttonWidth, 20).build();
            track.active = clear.active && !GuildMarker.tracking();
            track.setTooltip(Tooltip.create(text("track_terms")));
            addRenderableWidget(track);
        }
        var report = view.report();
        int capacity = paginate(report.rows().isEmpty() ? 0 : report.total(), 28);
        int start = pageIndex * capacity - report.start();
        if (start < 0 || start >= report.rows().size()) return;
        for (var hit : report.rows().subList(start, Math.min(start + capacity, report.rows().size()))) {
            Component name = hit.name().isBlank()
                ? BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse(hit.type())).getDescription()
                : Component.literal(hit.name());
            boolean marked = GuildMarker.matches(hit.id());
            var pos = marked ? GuildMarker.position() : new BlockPos(hit.x(), hit.y(), hit.z());
            Component coords = Component.literal("X " + pos.getX() + "   Y " + pos.getY() + "   Z " + pos.getZ());
            Component description = text(hit.invader() ? "invader" : "boss", name);
            Choice row = add(description, hit.invader() ? Items.NETHERITE_SWORD : Items.WITHER_SKELETON_SKULL, () -> {
                if (GuildMarker.matches(hit.id())) requestMarker(hit.id(), 0);
                else {
                    GuildMarker.remember(hit.id(), name);
                    requestMarker(hit.id(), 1);
                }
            });
            row.active = waiting == 0 && !markerPending;
            long distance = marked && minecraft.player != null
                ? Math.round(minecraft.player.position().distanceTo(pos.getCenter())) : hit.distance();
            row.status = Component.literal(distance + " m");
            row.sub = coords;
            row.hit = hit;
            row.setTooltip(Tooltip.create(description.copy().append("  ").append(row.status)
                .append("\n").append(coords).append("\n").append(text("mark_tip"))));
        }
    }

    @Override public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (page == Page.TRACK) {
            drawTracking(g);
            return;
        }
        // World and live NPC remain in view. Use the same Minecraft popup and slot sprites as the guild pages.
        int left = (width - boxWidth) / 2;
        g.fillGradient(0, boxY - 40, width, height, 0, 0x90000000);
        GuildSkin.panel(g, left, boxY, boxWidth, height - boxY - 7);
        if (teamStatus != null) {
            GuildSkin.inset(g, rightX + 32, boxY - 24, choiceWidth - 64, 20);
            g.drawCenteredString(font, teamStatus, rightX + choiceWidth / 2, boxY - 18, GuildSkin.GOLD);
        }
        int center = width / 2;
        int nameWidth = font.width(title), roleWidth = font.width(ROLE);
        int start = center - (nameWidth + roleWidth + 14) / 2;
        g.drawString(font, title, start, boxY + 9, GuildSkin.GOLD);
        g.drawString(font, ROLE, start + nameWidth + 14, boxY + 9, GuildSkin.MUTED);
        GuildSkin.divider(g, left + 9, boxY + 21, boxWidth - 18);
        int top = boxY + 25 + (height - 7 - boxY - 32 - lines.size() * (font.lineHeight + 1)) / 2;
        for (var line : lines) {
            g.drawCenteredString(font, line, center, top, GuildSkin.TEXT);
            top += font.lineHeight + 1;
        }
        if (page == Page.FAREWELL) {
            int y = height - 21 + (int) ((Util.getMillis() / 350) % 2);
            for (int i = 0; i < 4; i++) g.fill(center - 3 + i, y + i, center + 4 - i, y + i + 1, GuildSkin.GOLD);
        }
    }

    /** Native button sprite, keyboard focus and narration. Only the label layout is custom. */
    private static final class Choice extends Button {
        private final Icon icon;
        private Component status = Component.empty(), sub;
        private Trip trip;
        private Threat hit;

        Choice(int x, int y, int w, int h, Component message, Icon icon, Runnable press) {
            super(x, y, w, h, message, b -> press.run(), DEFAULT_NARRATION);
            this.icon = icon;
        }

        @Override public void renderString(GuiGraphics g, Font font, int color) {
            int x = getX(), y = getY(), mid = y + height / 2;
            boolean marked = hit != null && GuildMarker.matches(hit.id());
            if (marked) g.renderOutline(x + 1, y + 1, width - 2, height - 2, GuildSkin.GOLD);
            int ix = x + 5;
            if (height >= 18) icon.draw(g, ix, mid - 8, isHoveredOrFocused());
            int left = height >= 18 ? x + 26 : x + 6;
            int right = x + width - 7;
            int rightEdge = right - font.width(status);
            int ink = marked || active && isHoveredOrFocused() ? 0xffffff80 : active ? 0xffffffff : 0xffdfdfdf;
            if (rightEdge < right) {
                g.drawString(font, status, rightEdge, mid - 4, active ? GuildSkin.GOLD : GuildSkin.TEXT);
                rightEdge -= 6;
            }
            int line = mid - (sub == null ? 4 : 10);
            if (font.width(getMessage()) <= rightEdge - left) g.drawString(font, getMessage(), left, line, ink);
            else renderScrollingString(g, font, getMessage(), left, line - 1, rightEdge, line + 10, ink);
            if (sub != null) {
                if (font.width(sub) <= rightEdge - left) g.drawString(font, sub, left, mid + 1, GuildSkin.TEXT);
                else renderScrollingString(g, font, sub, left, mid, rightEdge, mid + 11, GuildSkin.TEXT);
            }
        }
    }
}
