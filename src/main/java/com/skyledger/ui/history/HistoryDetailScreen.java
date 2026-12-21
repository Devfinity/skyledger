package com.skyledger.ui.history;

import com.skyledger.common.CoinFormat;
import com.skyledger.history.GoalRecord;
import com.skyledger.ui.Theme;
import com.skyledger.ui.ThemedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** One completed goal as it was recorded: dates, days taken, total, and every line with its price at that time. */
public final class HistoryDetailScreen extends ThemedScreen {

	private static final int MAX_PANEL_WIDTH = 440;
	private static final int ROW_HEIGHT = 22;
	private static final int FIRST_ROW_Y = 88;
	private static final int FOOTER_HEIGHT = 56;

	private final Screen parent;
	private final GoalRecord record;
	private int page;

	public HistoryDetailScreen(Screen parent, GoalRecord record) {
		super(Component.literal(record.getName()));
		this.parent = parent;
		this.record = record;
	}

	@Override
	protected void init() {
		beginWideLayout();
		header(record.getName());
		int gap = 4;
		int cardWidth = (panelWidth - 2 * gap) / 3;
		boolean unpriced = record.getUnpricedItems() > 0;
		String[] labels = {"skyledger.history.detail.completed", "skyledger.history.detail.days", "skyledger.history.detail.total"};
		String[] values = {record.getCompletedOn().toString(), Long.toString(record.getDaysTaken()),
				CoinFormat.compact(record.getTotalCoins()) + (unpriced ? "+" : "")};
		for (int i = 0; i < 3; i++) {
			int x = panelX + i * (cardWidth + gap);
			panel(x, 24, cardWidth, 28, Theme.CARD, Theme.BORDER);
			text(x + 6, 29, Component.translatable(labels[i]).getString(), Theme.MUTED, cardWidth - 12);
			text(x + 6, 40, values[i], i == 2 && unpriced ? Theme.WARNING : Theme.TEXT, cardWidth - 12);
		}
		String started = Component.translatable("skyledger.history.detail.started", record.getCreatedOn().toString()).getString();
		text(panelX, 58, started, Theme.MUTED, panelWidth);
		if (unpriced) {
			text(panelX, 70, Component.translatable("skyledger.history.unpriced.goal", record.getUnpricedItems()).getString(), Theme.WARNING, panelWidth);
		} else {
			text(panelX, 70, Component.translatable("skyledger.history.snapshot").getString(), Theme.MUTED, panelWidth);
		}

		List<GoalRecord.Line> lines = record.getItems();
		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = pageCount(lines.size(), perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));
		int from = page * perPage;
		int to = Math.min(lines.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			GoalRecord.Line line = lines.get(i);
			if (i % 2 == 0) {
				fill(panelX, y - 1, panelX + panelWidth, y + ROW_HEIGHT - 1, Theme.CARD);
			}
			String left = line.getQuantity() + "x " + line.getName();
			String right;
			String second;
			int rightColor = Theme.TEXT;
			if (line.getUnitCoins() == null) {
				right = Component.translatable("skyledger.history.noprice").getString();
				second = "";
				rightColor = Theme.WARNING;
			} else {
				boolean old = "STALE".equals(line.getPriceState());
				right = CoinFormat.compact(line.getLineCoins()) + (old ? " *" : "");
				second = Component.translatable("skyledger.history.each", CoinFormat.compact(line.getUnitCoins())).getString();
				if (line.getPriceMethod() != null) {
					second += " | " + line.getPriceMethod().toLowerCase(Locale.ROOT).replace('_', ' ');
				}
				if (old) {
					second += " | " + Component.translatable("skyledger.history.oldprice").getString();
					rightColor = Theme.WARNING;
				}
			}
			text(panelX + 6, y + 1, left, Theme.TEXT, panelWidth - 24 - this.font.width(right));
			textRight(panelX + panelWidth - 6, y + 1, right, rightColor);
			if (!second.isEmpty()) {
				text(panelX + 6, y + 11, second, Theme.MUTED, panelWidth - 12);
			}
			y += ROW_HEIGHT;
		}

		int rowA = this.height - 48;
		pager(rowA, page, pageCount, this::changePage);
		addButton(Component.translatable("skyledger.common.back"), panelX, this.height - 26, panelWidth, 18, Style.NORMAL, this::onClose);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private void changePage(int delta) {
		page += delta;
		this.minecraft.gui.setScreen(this);
	}
}
