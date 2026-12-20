package com.skyledger.ui.history;

import com.skyledger.common.CoinFormat;
import com.skyledger.common.GoalType;
import com.skyledger.history.GoalRecord;
import com.skyledger.history.HistoryService;
import com.skyledger.history.HistoryStats;
import com.skyledger.ui.ConfirmDialogScreen;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** Completed goals, newest first, with a few totals. Records cannot be edited; the only change is Clear history. */
public final class HistoryScreen extends Screen {

	private static final int ROW_HEIGHT = 24;
	private static final int FIRST_ROW_Y = 64;
	private static final int FOOTER_HEIGHT = 60;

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
		int panelWidth = Math.min(320, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		List<GoalRecord> all = history.records();

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = Math.max(1, (all.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));

		int from = page * perPage;
		int to = Math.min(all.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			GoalRecord record = all.get(i);
			String kind = Component.translatable(record.getType() == GoalType.SIDEQUEST
					? "skyledger.history.kind.sidequest" : "skyledger.history.kind.list").getString();
			String label = record.getName() + " | " + kind + " | " + days(record.getDaysTaken()) + " | "
					+ CoinFormat.format(record.getTotalCoins()) + (record.getUnpricedItems() > 0 ? "+" : "");
			label = UiText.truncate(this.font, label, panelWidth - 12);
			this.addRenderableWidget(Button.builder(Component.literal(label),
							clicked -> this.minecraft.gui.setScreen(new HistoryDetailScreen(this, record)))
					.bounds(x, y, panelWidth, 20).build());
			y += ROW_HEIGHT;
		}

		int footerY = this.height - 28;
		int pagerY = footerY - 24;
		Button previous = Button.builder(Component.literal("<"), clicked -> changePage(-1)).bounds(x, pagerY, 20, 20).build();
		previous.active = page > 0;
		this.addRenderableWidget(previous);
		Button next = Button.builder(Component.literal(">"), clicked -> changePage(1)).bounds(x + panelWidth - 20, pagerY, 20, 20).build();
		next.active = page < pageCount - 1;
		this.addRenderableWidget(next);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(this.width / 2 - 104, footerY, 100, 20).build());
		Button clear = Button.builder(Component.translatable("skyledger.history.clear"), clicked -> confirmClear())
				.bounds(this.width / 2 + 4, footerY, 100, 20).build();
		clear.active = !all.isEmpty() && !history.isReadOnly();
		this.addRenderableWidget(clear);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		UiText.centered(graphics, this.font, this.title.getString(), center, 12, UiText.WHITE);
		HistoryStats stats = history.stats();
		if (stats.goals() == 0) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.history.none").getString(), center, FIRST_ROW_Y + 8, UiText.GREY);
		} else {
			String line1 = Component.translatable("skyledger.history.summary", stats.goals(), CoinFormat.format(stats.totalCoins())).getString();
			UiText.centered(graphics, this.font, UiText.truncate(this.font, line1, this.width - 20), center, 28, UiText.WHITE);
			String line2 = Component.translatable("skyledger.history.days", String.format(Locale.US, "%.1f", stats.averageDays()),
					stats.fastestDays(), stats.slowestDays()).getString();
			UiText.centered(graphics, this.font, UiText.truncate(this.font, line2, this.width - 20), center, 40, UiText.GREY);
			if (stats.goalsWithUnpriced() > 0) {
				UiText.centered(graphics, this.font, UiText.truncate(this.font,
						Component.translatable("skyledger.history.unpriced", stats.goalsWithUnpriced()).getString(), this.width - 20),
						center, 52, UiText.YELLOW);
			}
		}
		if (history.isReadOnly()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.history.readonly").getString(), center, this.height - 52, UiText.RED);
		} else if (history.lastSaveError().isPresent()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, history.lastSaveError().get(), this.width - 20), center, this.height - 52, UiText.RED);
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
