package com.skyledger.ui.lists;

import com.skyledger.common.CoinFormat;
import com.skyledger.lists.CostSummary;
import com.skyledger.lists.ListException;
import com.skyledger.lists.ListService;
import com.skyledger.lists.PriorityList;
import com.skyledger.ui.FormScreen;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

/** Shows all priority lists, one button each, with a combined cost summary. */
public final class ListsScreen extends Screen {

	private static final int ROW_HEIGHT = 24;
	private static final int FIRST_ROW_Y = 62;
	private static final int FOOTER_HEIGHT = 56;

	private final Screen parent;
	private final ListService lists;
	private int page;

	public ListsScreen(Screen parent, ListService lists) {
		super(Component.translatable("skyledger.lists.title"));
		this.parent = parent;
		this.lists = lists;
	}

	@Override
	protected void init() {
		int panelWidth = Math.min(300, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		List<PriorityList> all = lists.lists();

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = Math.max(1, (all.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));

		int from = page * perPage;
		int to = Math.min(all.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			PriorityList list = all.get(i);
			CostSummary summary = lists.summarize(list);
			String state = list.isCompleted() ? " [done]" : "";
			String label = list.getName() + " (" + summary.completedEntries() + "/" + summary.totalEntries() + ")" + state;
			label = UiText.truncate(this.font, label, panelWidth - 12);
			this.addRenderableWidget(Button.builder(Component.literal(label),
							clicked -> this.minecraft.gui.setScreen(new ListDetailScreen(this, lists, list.getId())))
					.bounds(x, y, panelWidth, 20)
					.build());
			y += ROW_HEIGHT;
		}

		int footerY = this.height - 28;
		Button previous = Button.builder(Component.literal("<"), clicked -> changePage(-1))
				.bounds(x, footerY - 24, 20, 20).build();
		previous.active = page > 0;
		this.addRenderableWidget(previous);
		Button next = Button.builder(Component.literal(">"), clicked -> changePage(1))
				.bounds(x + panelWidth - 20, footerY - 24, 20, 20).build();
		next.active = page < pageCount - 1;
		this.addRenderableWidget(next);

		Button create = Button.builder(Component.translatable("skyledger.lists.new"), clicked -> openCreateForm())
				.bounds(this.width / 2 - 104, footerY, 100, 20).build();
		create.active = !lists.isReadOnly();
		this.addRenderableWidget(create);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(this.width / 2 + 4, footerY, 100, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		UiText.centered(graphics, this.font, this.title.getString(), center, 12, UiText.WHITE);

		CostSummary all = lists.summarizeAll();
		String summary = Component.translatable("skyledger.lists.summary",
				all.remainingEntries(), CoinFormat.format(all.remainingCoins())).getString();
		UiText.centered(graphics, this.font, UiText.truncate(this.font, summary, this.width - 20), center, 28, UiText.WHITE);

		String notes = summaryNotes(all);
		if (!notes.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, notes, this.width - 20), center, 40, UiText.YELLOW);
		}
		if (lists.isReadOnly()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.lists.readonly").getString(), center, 50, UiText.RED);
		} else if (lists.lastSaveError().isPresent()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, lists.lastSaveError().get(), this.width - 20), center, 50, UiText.RED);
		}
		if (lists.lists().isEmpty()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.lists.none").getString(), center, FIRST_ROW_Y + 8, UiText.GREY);
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	/** Explains how trustworthy the total is: placeholder prices, stale prices, missing prices. */
	static String summaryNotes(CostSummary summary) {
		StringBuilder notes = new StringBuilder();
		if (summary.usesPlaceholderPrices()) {
			notes.append(Component.translatable("skyledger.lists.note.placeholder").getString());
		}
		if (summary.staleEntries() > 0) {
			append(notes, Component.translatable("skyledger.lists.note.stale", summary.staleEntries()).getString());
		}
		if (summary.unpricedEntries() > 0) {
			append(notes, Component.translatable("skyledger.lists.note.unpriced", summary.unpricedEntries()).getString());
		}
		return notes.toString();
	}

	private static void append(StringBuilder builder, String text) {
		if (builder.length() > 0) {
			builder.append(" | ");
		}
		builder.append(text);
	}

	private void changePage(int delta) {
		page += delta;
		this.minecraft.gui.setScreen(this);
	}

	private void openCreateForm() {
		String[] createdId = new String[1];
		Screen form = new FormScreen(
				Component.translatable("skyledger.lists.form.create"),
				List.of(new FormScreen.Field(Component.translatable("skyledger.lists.field.name"), "", ListService.MAX_LIST_NAME_LENGTH)),
				this,
				values -> {
					try {
						createdId[0] = lists.createList(values[0]).getId();
						return Optional.empty();
					} catch (ListException e) {
						return Optional.of(e.getMessage());
					}
				},
				// A new list opens straight away; Back from it returns to this screen.
				() -> new ListDetailScreen(this, lists, createdId[0]));
		this.minecraft.gui.setScreen(form);
	}
}
