package com.skyledger.ui.dashboard;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.CoinFormat;
import com.skyledger.dashboard.Dashboard;
import com.skyledger.dashboard.DashboardService;
import com.skyledger.dashboard.GoalProgress;
import com.skyledger.dashboard.MarketRow;
import com.skyledger.dashboard.Milestone;
import com.skyledger.dashboard.MilestoneItem;
import com.skyledger.dashboard.QuestProgress;
import com.skyledger.dashboard.RecentGoal;
import com.skyledger.history.HistoryService;
import com.skyledger.history.HistoryStats;
import com.skyledger.lists.ListService;
import com.skyledger.pricing.PriceState;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.recipes.RecipeService;
import com.skyledger.sidequests.SidequestService;
import com.skyledger.ui.Theme;
import com.skyledger.ui.ThemedScreen;
import com.skyledger.ui.UiText;
import com.skyledger.ui.lists.ListsScreen;
import com.skyledger.ui.sidequests.SidequestsScreen;
import com.skyledger.ui.history.HistoryScreen;
import com.skyledger.ui.lists.ListDetailScreen;
import com.skyledger.ui.sidequests.PromoteScreen;
import com.skyledger.ui.sidequests.SidequestDetailScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * The command centre: five tabs (Overview, Goals, Market, Quests, History) over one dark theme.
 *
 * <p>All numbers come from {@link DashboardService}, read when the screen opens, when a tab or page changes, or
 * after Refresh. The only live part is the price status line, which is read on every draw. Layout adapts to the
 * window size: panels shrink, text is cut with "...", and lists are paged to fit the height. Buttons are vanilla
 * widgets (that is what is verified in this Minecraft version); everything around them is drawn with the theme.
 */
public final class DashboardScreen extends ThemedScreen {

	private enum Tab {
		OVERVIEW("skyledger.dashboard.tab.overview"),
		GOALS("skyledger.dashboard.tab.goals"),
		MARKET("skyledger.dashboard.tab.market"),
		QUESTS("skyledger.dashboard.tab.sidequests"),
		HISTORY("skyledger.dashboard.tab.history");

		final String key;

		Tab(String key) {
			this.key = key;
		}
	}

	private static final int MAX_PANEL_WIDTH = 440;
	private static final int NAV_Y = 22;
	private static final int TAB_Y = 46;
	private static final int CONTENT_TOP = 76;
	private static final int FOOTER_HEIGHT = 30;
	private static final int ROW_GAP = 8;
	private static final int GOAL_ROW_HEIGHT = 34;
	private static final int MARKET_ROW_HEIGHT = 13;
	private static final int HISTORY_ROW_HEIGHT = 30;

	private final Screen parent;
	private final DashboardService dashboard;
	private final ListService lists;
	private final SidequestService sidequests;
	private final HistoryService history;
	private final ItemCatalog catalog;
	private final RecipeService recipes;

	private Tab tab = Tab.OVERVIEW;
	private int page;
	private String refreshMessage = "";

	public DashboardScreen(Screen parent, DashboardService dashboard, ListService lists, SidequestService sidequests,
			HistoryService history, ItemCatalog catalog, RecipeService recipes) {
		super(Component.translatable("skyledger.dashboard.title"));
		this.parent = parent;
		this.dashboard = dashboard;
		this.lists = lists;
		this.sidequests = sidequests;
		this.history = history;
		this.catalog = catalog;
		this.recipes = recipes;
	}

	/** A new dashboard with the same parent, so its numbers are read again. Used as the "home" other screens return to. */
	private Screen fresh() {
		return new DashboardScreen(parent, dashboard, lists, sidequests, history, catalog, recipes);
	}

	// ---- building the screen ----

	@Override
	protected void init() {
		beginWideLayout();
		header(Component.translatable("skyledger.dashboard.title").getString());
		int bottom = this.height - FOOTER_HEIGHT;
		Dashboard data = dashboard.snapshot();

		addNavigation();
		addTabs();
		addFooter();
		switch (tab) {
			case OVERVIEW -> buildOverview(data, CONTENT_TOP, bottom);
			case GOALS -> buildGoals(data, CONTENT_TOP, bottom);
			case MARKET -> buildMarket(data, CONTENT_TOP, bottom);
			case QUESTS -> buildQuests(data, CONTENT_TOP, bottom);
			case HISTORY -> buildHistory(data, CONTENT_TOP, bottom);
		}
	}

	/** The three places the dashboard leads to. They are only reachable from here. */
	private void addNavigation() {
		int gap = 8;
		int width = (panelWidth - 2 * gap) / 3;
		addButton(Component.translatable("skyledger.menu.lists"), panelX, NAV_Y, width, 18, Style.PRIMARY,
				() -> this.minecraft.gui.setScreen(new ListsScreen(this, this::fresh, lists, catalog, recipes)));
		addButton(Component.translatable("skyledger.menu.sidequests"), panelX + width + gap, NAV_Y, width, 18, Style.PRIMARY,
				() -> this.minecraft.gui.setScreen(new SidequestsScreen(this, this::fresh, sidequests, catalog, recipes)));
		addButton(Component.translatable("skyledger.menu.history"), panelX + 2 * (width + gap), NAV_Y, panelWidth - 2 * (width + gap), 18, Style.PRIMARY,
				() -> this.minecraft.gui.setScreen(new HistoryScreen(this, history)));
	}

	private void addTabs() {
		Tab[] tabs = Tab.values();
		int tabWidth = panelWidth / tabs.length;
		for (int i = 0; i < tabs.length; i++) {
			Tab target = tabs[i];
			int x = panelX + i * tabWidth;
			addButton(Component.translatable(target.key), x, TAB_Y, tabWidth - 2, 18, target == tab ? Style.SELECTED : Style.NORMAL, () -> {
				tab = target;
				page = 0;
				this.minecraft.gui.setScreen(this);
			});
		}
	}

	private void addFooter() {
		int y = this.height - 24;
		addButton(Component.translatable("skyledger.dashboard.refresh"), panelX, y, 100, 18, Style.NORMAL, this::refresh);
		addButton(Component.translatable("skyledger.common.close"), panelX + panelWidth - 100, y, 100, 18, Style.NORMAL, this::onClose);
	}

	private void refresh() {
		RefreshResult result = dashboard.requestPriceRefresh(true);
		refreshMessage = Component.translatable("skyledger.refresh." + result.name().toLowerCase(Locale.ROOT)).getString();
		this.minecraft.gui.setScreen(this);
	}

	// ---- overview ----

	private void buildOverview(Dashboard d, int top, int bottom) {
		int y = top;
		int columns = panelWidth >= 330 ? 4 : 2;
		int gap = panelWidth >= 560 ? 10 : 6;
		int cardWidth = (panelWidth - (columns - 1) * gap) / columns;
		int cardHeight = 32;
		boolean unpriced = d.totalUnpricedEntries() > 0;
		String[] labels = {"skyledger.dashboard.stat.remaining", "skyledger.dashboard.stat.lists",
				"skyledger.dashboard.stat.sidequests", "skyledger.dashboard.stat.completed"};
		String[] values = {CoinFormat.compact(d.totalRemainingCoins()) + (unpriced ? "+" : ""), Integer.toString(d.openLists()),
				Integer.toString(d.openSidequests()), Integer.toString(d.history().goals())};
		int[] colors = {unpriced ? Theme.WARNING : Theme.TEXT, Theme.TEXT, Theme.TEXT, Theme.ACCENT};
		for (int i = 0; i < 4; i++) {
			int x = panelX + (i % columns) * (cardWidth + gap);
			int cy = y + (i / columns) * (cardHeight + gap);
			panel(x, cy, cardWidth, cardHeight, Theme.CARD, Theme.BORDER);
			text(x + 8, cy + 6, Component.translatable(labels[i]).getString(), Theme.MUTED, cardWidth - 16);
			text(x + 8, cy + 18, values[i], colors[i], cardWidth - 16);
		}
		y += ((4 + columns - 1) / columns) * (cardHeight + gap);

		if (d.totalEntries() > 0) {
			String progress = Component.translatable("skyledger.dashboard.progress", d.doneEntries(), d.totalEntries(),
					(int) Math.floor(d.overallFraction() * 100)).getString();
			text(panelX, y, progress, Theme.MUTED, panelWidth);
			bar(panelX, y + 11, panelWidth, 4, d.overallFraction(), Theme.ACCENT);
			y += 28;
		}

		y = milestoneCard(d, y, bottom);
		recentRows(d, y + 12, bottom);
	}

	private int milestoneCard(Dashboard d, int y, int bottom) {
		int available = bottom - y;
		if (d.nextMilestone().isEmpty()) {
			int height = Math.min(available, 46);
			if (height < 30) {
				return y;
			}
			panel(panelX, y, panelWidth, height, Theme.ELEVATED, Theme.ACCENT);
			text(panelX + 8, y + 6, Component.translatable("skyledger.dashboard.milestone").getString(), Theme.ACCENT, panelWidth - 16);
			text(panelX + 8, y + 20, Component.translatable("skyledger.dashboard.milestone.none").getString(), Theme.MUTED, panelWidth - 16);
			return y + height;
		}
		Milestone milestone = d.nextMilestone().get();
		GoalProgress goal = milestone.goal();
		int fixed = 6 + 11 + 11 + 10 + 4;
		int itemRows = Math.max(0, Math.min(milestone.items().size(), (available - fixed) / 10));
		boolean more = milestone.moreItems() > 0 || itemRows < milestone.items().size();
		int hidden = milestone.moreItems() + (milestone.items().size() - itemRows);
		int height = Math.min(available, fixed + itemRows * 10 + (more && itemRows > 0 ? 10 : 0));
		if (height < 36) {
			return y;
		}
		panel(panelX, y, panelWidth, height, Theme.ELEVATED, Theme.ACCENT);
		int inner = panelWidth - 16;
		text(panelX + 8, y + 6, Component.translatable("skyledger.dashboard.milestone").getString() + ": " + goal.name(), Theme.TEXT, inner - 70);
		addButton(Button.builder(Component.translatable("skyledger.dashboard.open"), clicked -> openList(goal.id()))
				.bounds(panelX + panelWidth - 66, y + 3, 60, 14).build(), Style.NORMAL);
		String line = Component.translatable("skyledger.dashboard.milestone.line", goal.percentDone(), goal.doneEntries(),
				goal.totalEntries(), CoinFormat.compact(goal.remainingCoins()) + (goal.unpricedEntries() > 0 ? "+" : "")).getString();
		text(panelX + 8, y + 19, line, goal.unpricedEntries() > 0 ? Theme.WARNING : Theme.MUTED, inner);
		bar(panelX + 8, y + 30, inner, 4, goal.fractionDone(), Theme.ACCENT);
		int iy = y + 39;
		for (int i = 0; i < itemRows; i++) {
			MilestoneItem item = milestone.items().get(i);
			String left = Component.translatable("skyledger.dashboard.milestone.item", item.quantity(), item.name()).getString();
			String right = item.lineCoins() == null ? Component.translatable("skyledger.dashboard.market.noprice").getString()
					: CoinFormat.compact(item.lineCoins()) + (item.stale() ? " *" : "");
			int rightColor = item.lineCoins() == null || item.stale() ? Theme.WARNING : Theme.MUTED;
			int rightWidth = this.font.width(right);
			text(panelX + 8, iy, left, Theme.TEXT, inner - rightWidth - 8);
			textRight(panelX + panelWidth - 8, iy, right, rightColor);
			iy += 10;
		}
		if (more && itemRows > 0) {
			text(panelX + 8, iy, Component.translatable("skyledger.dashboard.milestone.more", hidden).getString(), Theme.MUTED, inner);
		}
		return y + height;
	}

	private void recentRows(Dashboard d, int y, int bottom) {
		if (bottom - y < 24) {
			return;
		}
		text(panelX, y, Component.translatable("skyledger.dashboard.recent").getString(), Theme.SAGE, panelWidth);
		y += 12;
		if (d.recent().isEmpty()) {
			text(panelX, y, Component.translatable("skyledger.dashboard.recent.none").getString(), Theme.MUTED, panelWidth);
			return;
		}
		for (RecentGoal goal : d.recent()) {
			if (y + 10 > bottom) {
				return;
			}
			String right = daysText(goal.daysTaken()) + " | " + CoinFormat.compact(goal.totalCoins()) + (goal.unpricedItems() > 0 ? "+" : "");
			int rightWidth = this.font.width(right);
			text(panelX, y, goal.name(), Theme.TEXT, panelWidth - rightWidth - 8);
			textRight(panelX + panelWidth, y, right, Theme.MUTED);
			y += 10;
		}
	}

	// ---- goals ----

	private void buildGoals(Dashboard d, int top, int bottom) {
		if (d.goals().isEmpty()) {
			emptyStateAt(top, "skyledger.dashboard.goals.none");
			return;
		}
		int perPage = Math.max(1, (bottom - top - 20) / (GOAL_ROW_HEIGHT + ROW_GAP));
		int pageCount = pageCount(d.goals().size(), perPage);
		int from = page * perPage;
		int to = Math.min(d.goals().size(), from + perPage);
		int y = top;
		for (int i = from; i < to; i++) {
			GoalProgress goal = d.goals().get(i);
			panel(panelX, y, panelWidth, GOAL_ROW_HEIGHT, Theme.CARD, Theme.BORDER);
			fill(panelX + 1, y + 1, panelX + 3, y + GOAL_ROW_HEIGHT - 1, Theme.ACCENT);
			int inner = panelWidth - 16 - 50;
			text(panelX + 8, y + 5, goal.name(), Theme.TEXT, inner - 30);
			textRight(panelX + panelWidth - 56, y + 5, goal.percentDone() + "%", Theme.ACCENT);
			bar(panelX + 8, y + 16, inner, 4, goal.fractionDone(), Theme.ACCENT);
			String line = Component.translatable("skyledger.dashboard.goals.row", goal.doneEntries(), goal.totalEntries(),
					CoinFormat.compact(goal.remainingCoins()) + (goal.unpricedEntries() > 0 ? "+" : "")).getString();
			text(panelX + 8, y + 23, line, goal.unpricedEntries() > 0 ? Theme.WARNING : Theme.MUTED, inner);
			String id = goal.id();
			addButton(Button.builder(Component.translatable("skyledger.dashboard.open"), clicked -> openList(id))
					.bounds(panelX + panelWidth - 52, y + 9, 46, 16).build(), Style.NORMAL);
			y += GOAL_ROW_HEIGHT + ROW_GAP;
		}
		pager(bottom, pageCount);
	}

	// ---- market ----

	private void buildMarket(Dashboard d, int top, int bottom) {
		if (d.market().isEmpty()) {
			emptyStateAt(top, "skyledger.dashboard.market.none");
			return;
		}
		String summary = Component.translatable("skyledger.dashboard.market.summary", d.trackedItems(), d.staleItems(), d.unavailableItems()).getString();
		boolean warn = d.staleItems() > 0 || d.unavailableItems() > 0;
		text(panelX, top, summary, warn ? Theme.WARNING : Theme.MUTED, panelWidth);

		int nameWidth = (int) (panelWidth * 0.34);
		int colWidth = (panelWidth - nameWidth) / 3;
		int headY = top + 14;
		panel(panelX, headY, panelWidth, 13, Theme.SECONDARY, Theme.BORDER);
		text(panelX + 4, headY + 3, Component.translatable("skyledger.dashboard.market.head.item").getString(), Theme.TEAL, nameWidth - 8);
		String[] heads = {"skyledger.dashboard.market.head.buy", "skyledger.dashboard.market.head.sell", "skyledger.dashboard.market.head.bin"};
		for (int c = 0; c < 3; c++) {
			textRight(panelX + nameWidth + (c + 1) * colWidth - 4, headY + 3, Component.translatable(heads[c]).getString(), Theme.TEAL);
		}

		int rowsTop = headY + 15;
		int perPage = Math.max(1, (bottom - rowsTop - 34) / MARKET_ROW_HEIGHT);
		int pageCount = pageCount(d.market().size(), perPage);
		int from = page * perPage;
		int to = Math.min(d.market().size(), from + perPage);
		int y = rowsTop;
		for (int i = from; i < to; i++) {
			MarketRow row = d.market().get(i);
			if (i % 2 == 0) {
				fill(panelX, y - 1, panelX + panelWidth, y + MARKET_ROW_HEIGHT - 1, Theme.CARD);
			}
			String name = row.name() + " x" + row.quantity();
			int nameColor = row.state() == PriceState.UNAVAILABLE ? Theme.WARNING : Theme.TEXT;
			text(panelX + 4, y + 1, name, nameColor, nameWidth - 8);
			if (row.state() == PriceState.UNAVAILABLE) {
				textRight(panelX + panelWidth - 4, y + 1, Component.translatable("skyledger.dashboard.market.noprice").getString(), Theme.WARNING);
			} else {
				Double[] values = {row.instantBuy(), row.instantSell(), row.lowestBin()};
				for (int c = 0; c < 3; c++) {
					String shown = values[c] == null ? "-" : CoinFormat.compact(values[c]) + (row.state() == PriceState.STALE ? " *" : "");
					int color = values[c] == null ? Theme.MUTED : row.state() == PriceState.STALE ? Theme.WARNING : Theme.TEAL;
					textRight(panelX + nameWidth + (c + 1) * colWidth - 4, y + 1, shown, color);
				}
			}
			y += MARKET_ROW_HEIGHT;
		}
		text(panelX, bottom - 28, Component.translatable("skyledger.dashboard.market.note").getString(), Theme.MUTED, panelWidth);
		pager(bottom, pageCount);
	}

	// ---- sidequests ----

	private void buildQuests(Dashboard d, int top, int bottom) {
		if (d.sidequests().isEmpty()) {
			emptyStateAt(top, "skyledger.dashboard.quests.none");
			return;
		}
		int perPage = Math.max(1, (bottom - top - 20) / (GOAL_ROW_HEIGHT + ROW_GAP));
		int pageCount = pageCount(d.sidequests().size(), perPage);
		int from = page * perPage;
		int to = Math.min(d.sidequests().size(), from + perPage);
		int y = top;
		for (int i = from; i < to; i++) {
			QuestProgress quest = d.sidequests().get(i);
			panel(panelX, y, panelWidth, GOAL_ROW_HEIGHT, Theme.CARD, Theme.BORDER);
			fill(panelX + 1, y + 1, panelX + 3, y + GOAL_ROW_HEIGHT - 1, Theme.OLIVE);
			int inner = panelWidth - 16 - 100;
			text(panelX + 8, y + 7, quest.name(), Theme.TEXT, inner);
			String line = Component.translatable("skyledger.dashboard.quests.row", quest.itemCount(),
					CoinFormat.compact(quest.remainingCoins()) + (quest.unpricedEntries() > 0 ? "+" : "")).getString();
			text(panelX + 8, y + 19, line, quest.unpricedEntries() > 0 ? Theme.WARNING : Theme.MUTED, inner);
			String id = quest.id();
			addButton(Button.builder(Component.translatable("skyledger.dashboard.open"), clicked -> openQuest(id))
					.bounds(panelX + panelWidth - 96, y + 9, 42, 16).build(), Style.NORMAL);
			addButton(Button.builder(Component.translatable("skyledger.dashboard.promote"), clicked -> promote(id))
					.bounds(panelX + panelWidth - 52, y + 9, 46, 16).build(), Style.NORMAL);
			y += GOAL_ROW_HEIGHT + ROW_GAP;
		}
		pager(bottom, pageCount);
	}

	// ---- history ----

	private void buildHistory(Dashboard d, int top, int bottom) {
		HistoryStats h = d.history();
		if (h.goals() == 0) {
			emptyStateAt(top, "skyledger.dashboard.recent.none");
			return;
		}
		String summary = Component.translatable("skyledger.dashboard.history.summary", h.goals(), CoinFormat.compact(h.totalCoins()),
				String.format(Locale.US, "%.1f", h.averageDays())).getString();
		text(panelX, top + 4, summary, Theme.SAGE, panelWidth - 90);
		addButton(Button.builder(Component.translatable("skyledger.dashboard.history.full"),
				clicked -> this.minecraft.gui.setScreen(new HistoryScreen(this, history))).bounds(panelX + panelWidth - 84, top, 84, 16).build(), Style.NORMAL);

		int rowsTop = top + 22;
		int perPage = Math.max(1, (bottom - rowsTop - 20) / (HISTORY_ROW_HEIGHT + ROW_GAP));
		int pageCount = pageCount(d.recent().size(), perPage);
		int from = page * perPage;
		int to = Math.min(d.recent().size(), from + perPage);
		int y = rowsTop;
		for (int i = from; i < to; i++) {
			RecentGoal goal = d.recent().get(i);
			panel(panelX, y, panelWidth, HISTORY_ROW_HEIGHT, Theme.CARD, Theme.BORDER);
			fill(panelX + 1, y + 1, panelX + 3, y + HISTORY_ROW_HEIGHT - 1, Theme.SAGE);
			String coins = CoinFormat.compact(goal.totalCoins()) + (goal.unpricedItems() > 0 ? "+" : "");
			int coinWidth = this.font.width(coins);
			text(panelX + 8, y + 5, goal.name(), Theme.TEXT, panelWidth - 24 - coinWidth);
			textRight(panelX + panelWidth - 8, y + 5, coins, goal.unpricedItems() > 0 ? Theme.WARNING : Theme.TEXT);
			String line = Component.translatable("skyledger.dashboard.history.row", goal.completedOn().toString(), daysText(goal.daysTaken()),
					goal.itemCount()).getString();
			text(panelX + 8, y + 17, line, Theme.MUTED, panelWidth - 16);
			y += HISTORY_ROW_HEIGHT + ROW_GAP;
		}
		pager(bottom, pageCount);
	}

	// ---- navigation and actions ----

	private void openList(String listId) {
		this.minecraft.gui.setScreen(new ListDetailScreen(this, this::fresh, lists, catalog, recipes, listId));
	}

	private void openQuest(String questId) {
		this.minecraft.gui.setScreen(new SidequestDetailScreen(this, this::fresh, sidequests, catalog, recipes, questId));
	}

	private void promote(String questId) {
		this.minecraft.gui.setScreen(new PromoteScreen(this, sidequests, questId, () -> this));
	}

	private void changePage(int delta) {
		page += delta;
		this.minecraft.gui.setScreen(this);
	}

	private void pager(int bottom, int pageCount) {
		page = Math.max(0, Math.min(page, pageCount - 1));
		pager(bottom - 18, page, pageCount, this::changePage);
	}

	private void emptyStateAt(int top, String messageKey) {
		emptyState(top, Component.translatable(messageKey).getString());
	}

	private static String daysText(long days) {
		return Component.translatable(days == 1 ? "skyledger.history.day" : "skyledger.history.days.count", days).getString();
	}

	@Override
	protected void extractLive(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		drawPriceStatus(graphics, lists.priceStatus());
		if (!refreshMessage.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, refreshMessage, panelWidth - 220), this.width / 2, this.height - 20, Theme.MUTED);
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}
}
