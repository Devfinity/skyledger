package com.skyledger.ui.history;

import com.skyledger.common.CoinFormat;
import com.skyledger.history.GoalRecord;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;

/** One completed goal as it was recorded: dates, days taken, total, and every line with its price at that time. */
public final class HistoryDetailScreen extends Screen {

	private static final int ROW_HEIGHT = 18;
	private static final int FIRST_ROW_Y = 76;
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
		int panelWidth = Math.min(320, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		int perPage = perPage();
		int pageCount = Math.max(1, (record.getItems().size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));
		int footerY = this.height - 28;
		int pagerY = footerY - 24;
		Button previous = Button.builder(Component.literal("<"), clicked -> changePage(-1)).bounds(x, pagerY, 20, 20).build();
		previous.active = page > 0;
		this.addRenderableWidget(previous);
		Button next = Button.builder(Component.literal(">"), clicked -> changePage(1)).bounds(x + panelWidth - 20, pagerY, 20, 20).build();
		next.active = page < pageCount - 1;
		this.addRenderableWidget(next);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(this.width / 2 - 50, footerY, 100, 20).build());
	}

	private int perPage() {
		return Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		int panelWidth = Math.min(320, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		UiText.centered(graphics, this.font, UiText.truncate(this.font, record.getName(), this.width - 20), center, 12, UiText.WHITE);
		String dates = Component.translatable("skyledger.history.dates", record.getCreatedOn().toString(),
				record.getCompletedOn().toString(), HistoryScreen.days(record.getDaysTaken())).getString();
		UiText.centered(graphics, this.font, UiText.truncate(this.font, dates, this.width - 20), center, 28, UiText.GREY);
		String total = Component.translatable("skyledger.history.total", CoinFormat.format(record.getTotalCoins()),
				record.getUnpricedItems() > 0 ? "+" : "").getString();
		UiText.centered(graphics, this.font, UiText.truncate(this.font, total, this.width - 20), center, 40, UiText.WHITE);
		if (record.getUnpricedItems() > 0) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font,
					Component.translatable("skyledger.history.unpriced.goal", record.getUnpricedItems()).getString(), this.width - 20),
					center, 52, UiText.YELLOW);
		}
		UiText.centered(graphics, this.font, Component.translatable("skyledger.history.snapshot").getString(), center, 64, UiText.GREY);

		List<GoalRecord.Line> lines = record.getItems();
		int perPage = perPage();
		int from = page * perPage;
		int to = Math.min(lines.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			GoalRecord.Line line = lines.get(i);
			String text = line.getQuantity() + "x " + line.getName();
			int color = UiText.WHITE;
			if (line.getUnitCoins() == null) {
				text += " = " + Component.translatable("skyledger.history.noprice").getString();
				color = UiText.RED;
			} else {
				text += " @ " + CoinFormat.format(line.getUnitCoins()) + " = " + CoinFormat.format(line.getLineCoins());
				if (line.getPriceMethod() != null) {
					text += " (" + line.getPriceMethod().toLowerCase(Locale.ROOT).replace('_', ' ') + ")";
				}
				if ("STALE".equals(line.getPriceState())) {
					text += " " + Component.translatable("skyledger.history.oldprice").getString();
					color = UiText.YELLOW;
				}
			}
			UiText.left(graphics, this.font, UiText.truncate(this.font, text, panelWidth), x, y + 1, color);
			y += ROW_HEIGHT;
		}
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
