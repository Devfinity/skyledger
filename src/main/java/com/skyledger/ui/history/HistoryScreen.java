package com.skyledger.ui.history;

import com.skyledger.common.CoinFormat;
import com.skyledger.common.GoalType;
import com.skyledger.history.GoalRecord;
import com.skyledger.history.HistoryService;
import com.skyledger.history.HistoryStats;
import com.skyledger.ui.ConfirmDialogScreen;
import com.skyledger.ui.Theme;
import com.skyledger.ui.ThemedScreen;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** Completed goals, newest first, as cards with a few totals. Records cannot be edited; the only change is Clear history. */
public final class HistoryScreen extends ThemedScreen {

	private static final int MAX_PANEL_WIDTH = 440;
	private static final int CARD_HEIGHT = 34;
	private static final int ROW_GAP = 8;
	private static final int FIRST_ROW_Y = 72;
	private static final int FOOTER_HEIGHT = 56;

	private final Screen parent;
	private final HistoryService history;
	private int page;

	public HistoryScreen(Screen parent, HistoryService history) {
		super(Component.translatable("skyledger.history.title"));
		this.parent = parent;
		this.history = history;
	}

	@Override
	protected void init() {
		beginWideLayout();
		header(this.title.getString());
		List<GoalRecord> all = history.records();
		HistoryStats stats = history.stats();

		int gap = 4;
		int cardWidth = (panelWidth - 2 * gap) / 3;
		String[] labels = {"skyledger.history.stat.goals", "skyledger.history.stat.coins", "skyledger.history.stat.average"};
		String[] values = {Integer.toString(stats.goals()), CoinFormat.compact(stats.totalCoins()) + (stats.goalsWithUnpriced() > 0 ? "+" : ""),
				stats.goals() == 0 ? "-" : String.format(Locale.US, "%.1f", stats.averageDays())};
		for (int i = 0; i < 3; i++) {
			int x = panelX + i * (cardWidth + gap);
			panel(x, 24, cardWidth, 28, Theme.CARD, Theme.BORDER);
			text(x + 6, 29, Component.translatable(labels[i]).getString(), Theme.MUTED, cardWidth - 12);
			text(x + 6, 40, values[i], i == 0 ? Theme.ACCENT : Theme.TEXT, cardWidth - 12);
		}
		if (stats.goals() > 0) {
			String range = Component.translatable("skyledger.history.range", stats.fastestDays(), stats.slowestDays()).getString();
			if (stats.goalsWithUnpriced() > 0) {
				range += " | " + Component.translatable("skyledger.history.unpriced", stats.goalsWithUnpriced()).getString();
			}
			text(panelX, 56, range, stats.goalsWithUnpriced() > 0 ? Theme.WARNING : Theme.MUTED, panelWidth);
		}

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / (CARD_HEIGHT + ROW_GAP));
		int pageCount = pageCount(all.size(), perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));
		int from = page * perPage;
		int to = Math.min(all.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			GoalRecord record = all.get(i);
			String kind = Component.translatable(record.getType() == GoalType.SIDEQUEST
					? "skyledger.history.kind.sidequest" : "skyledger.history.kind.list").getString();
			panel(panelX, y, panelWidth, CARD_HEIGHT, Theme.CARD, Theme.BORDER);
			fill(panelX + 1, y + 1, panelX + 3, y + CARD_HEIGHT - 1, record.getType() == GoalType.SIDEQUEST ? Theme.OLIVE : Theme.SAGE);
			String coins = CoinFormat.compact(record.getTotalCoins()) + (record.getUnpricedItems() > 0 ? "+" : "");
			int inner = panelWidth - 16 - 50;
			text(panelX + 8, y + 5, record.getName(), Theme.TEXT, inner - this.font.width(coins) - 8);
			textRight(panelX + 8 + inner, y + 5, coins, record.getUnpricedItems() > 0 ? Theme.WARNING : Theme.TEXT);
			String line = kind + " | " + Component.translatable("skyledger.history.completed.on", record.getCompletedOn().toString()).getString()
					+ " | " + days(record.getDaysTaken());
			text(panelX + 8, y + 19, line, Theme.MUTED, inner);
			addButton(Component.translatable("skyledger.dashboard.open"), panelX + panelWidth - 52, y + 9, 46, 16, Style.NORMAL,
					() -> this.minecraft.gui.setScreen(new HistoryDetailScreen(this, record)));
			y += CARD_HEIGHT + ROW_GAP;
		}
		if (all.isEmpty()) {
			emptyState(FIRST_ROW_Y, Component.translatable("skyledger.history.none").getString());
		}

		int rowA = this.height - 48;
		int rowB = this.height - 26;
		Button previous = addButton(Component.literal("<"), panelX, rowA, 20, 18, Style.NORMAL, () -> changePage(-1));
		previous.active = page > 0;
		Button next = addButton(Component.literal(">"), panelX + panelWidth - 20, rowA, 20, 18, Style.NORMAL, () -> changePage(1));
		next.active = page < pageCount - 1;
		String pageLabel = (page + 1) + " / " + pageCount;
		textRight(panelX + panelWidth / 2 + this.font.width(pageLabel) / 2, rowA + 5, pageLabel, Theme.MUTED);

		int half = (panelWidth - gap) / 2;
		addButton(Component.translatable("skyledger.common.back"), panelX, rowB, half, 18, Style.NORMAL, this::onClose);
		Button clear = addButton(Component.translatable("skyledger.history.clear"), panelX + half + gap, rowB, panelWidth - half - gap, 18, Style.DANGER, this::confirmClear);
		clear.active = !all.isEmpty() && !history.isReadOnly();
	}

	@Override
	protected void extractLive(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (history.isReadOnly()) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, Component.translatable("skyledger.history.readonly").getString(), panelWidth), panelX, this.height - 60, Theme.ERROR);
		} else if (history.lastSaveError().isPresent()) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, history.lastSaveError().get(), panelWidth), panelX, this.height - 60, Theme.ERROR);
		}
	}

	static String days(long days) {
		return Component.translatable(days == 1 ? "skyledger.history.day" : "skyledger.history.days.count", days).getString();
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private void confirmClear() {
		this.minecraft.gui.setScreen(new ConfirmDialogScreen(
				Component.translatable("skyledger.history.confirm.title"),
				List.of(Component.translatable("skyledger.history.confirm.line1").getString(),
						Component.translatable("skyledger.history.confirm.line2").getString()),
				Component.translatable("skyledger.history.clear"),
				Style.DANGER,
				this,
				() -> {
					try {
						history.clear();
					} catch (RuntimeException e) {
						// Read-only history: the button is disabled in that case, so this is only a safety net.
					}
					page = 0;
					return this;
				}));
	}

	private void changePage(int delta) {
		page += delta;
		this.minecraft.gui.setScreen(this);
	}
}
