package com.skyledger.ui.lists;

import java.util.function.Supplier;
import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.CoinFormat;
import com.skyledger.lists.CostSummary;
import com.skyledger.lists.ListException;
import com.skyledger.lists.ListService;
import com.skyledger.lists.PriorityList;
import com.skyledger.pricing.BazaarMode;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.recipes.RecipeService;
import com.skyledger.ui.FormScreen;
import com.skyledger.ui.Theme;
import com.skyledger.ui.ThemedScreen;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;

/** All open priority lists as cards (progress, items, cost) with a combined summary. A completed list lives in Goal History only. */
public final class ListsScreen extends ThemedScreen {

	private static final int MAX_PANEL_WIDTH = 440;
	private static final int CARD_HEIGHT = 34;
	private static final int ROW_GAP = 8;
	private static final int FIRST_ROW_Y = 72;
	private static final int FOOTER_HEIGHT = 56;

	private final Screen parent;
	private final Supplier<Screen> home;
	private final ListService lists;
	private final ItemCatalog catalog;
	private final RecipeService recipes;
	private int page;
	/** Result of the last Refresh press, shown until the screen closes. */
	private String refreshMessage = "";

	public ListsScreen(Screen parent, Supplier<Screen> home, ListService lists, ItemCatalog catalog, RecipeService recipes) {
		super(Component.translatable("skyledger.lists.title"));
		this.parent = parent;
		this.home = home;
		this.lists = lists;
		this.catalog = catalog;
		this.recipes = recipes;
	}

	@Override
	protected void init() {
		// Asking is cheap: the refresh gate decides whether anything is downloaded.
		lists.requestPriceRefresh(false);
		catalog.requestLoadIfNeeded();
		beginWideLayout();
		header(this.title.getString());
		List<PriorityList> all = lists.lists();
		CostSummary total = lists.summarizeAll();

		// Three stat cards.
		int gap = 4;
		int cardWidth = (panelWidth - 2 * gap) / 3;
		String[] labels = {"skyledger.lists.stat.lists", "skyledger.lists.stat.items", "skyledger.lists.stat.cost"};
		boolean unpriced = total.unpricedEntries() > 0;
		String[] values = {Integer.toString(all.size()), Integer.toString(total.remainingEntries()),
				CoinFormat.compact(total.remainingCoins()) + (unpriced ? "+" : "")};
		for (int i = 0; i < 3; i++) {
			int x = panelX + i * (cardWidth + gap);
			panel(x, 24, cardWidth, 28, Theme.CARD, Theme.BORDER);
			text(x + 6, 29, Component.translatable(labels[i]).getString(), Theme.MUTED, cardWidth - 12);
			text(x + 6, 40, values[i], i == 2 && unpriced ? Theme.WARNING : Theme.TEXT, cardWidth - 12);
		}

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / (CARD_HEIGHT + ROW_GAP));
		int pageCount = pageCount(all.size(), perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));
		int from = page * perPage;
		int to = Math.min(all.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			PriorityList list = all.get(i);
			CostSummary summary = lists.summarize(list);
			panel(panelX, y, panelWidth, CARD_HEIGHT, Theme.CARD, Theme.BORDER);
			fill(panelX + 1, y + 1, panelX + 3, y + CARD_HEIGHT - 1, Theme.ACCENT);
			int inner = panelWidth - 16 - 50;
			double fraction = summary.totalEntries() == 0 ? 0 : (double) summary.completedEntries() / summary.totalEntries();
			text(panelX + 8, y + 5, list.getName(), Theme.TEXT, inner - 30);
			textRight(panelX + panelWidth - 56, y + 5, (int) Math.floor(fraction * 100) + "%", Theme.ACCENT);
			bar(panelX + 8, y + 16, inner, 4, fraction, Theme.ACCENT);
			String line = Component.translatable("skyledger.dashboard.goals.row", summary.completedEntries(), summary.totalEntries(),
					CoinFormat.compact(summary.remainingCoins()) + (summary.unpricedEntries() > 0 ? "+" : "")).getString();
			text(panelX + 8, y + 23, line, summary.unpricedEntries() > 0 ? Theme.WARNING : Theme.MUTED, inner);
			String id = list.getId();
			addButton(Component.translatable("skyledger.dashboard.open"), panelX + panelWidth - 52, y + 9, 46, 16, Style.NORMAL,
					() -> this.minecraft.gui.setScreen(new ListDetailScreen(this, home, lists, catalog, recipes, id)));
			y += CARD_HEIGHT + ROW_GAP;
		}
		if (all.isEmpty()) {
			emptyState(FIRST_ROW_Y, Component.translatable("skyledger.lists.none").getString());
		}

		int rowA = this.height - 48;
		int rowB = this.height - 26;
		Button previous = addButton(Component.literal("<"), panelX, rowA, 20, 18, Style.NORMAL, () -> changePage(-1));
		previous.active = page > 0;
		Button next = addButton(Component.literal(">"), panelX + panelWidth - 20, rowA, 20, 18, Style.NORMAL, () -> changePage(1));
		next.active = page < pageCount - 1;
		int middle = (panelWidth - 48 - gap) / 2;
		addButton(Component.translatable("skyledger.lists.refresh"), panelX + 24, rowA, middle, 18, Style.NORMAL, this::refresh);
		Component modeLabel = Component.translatable(lists.bazaarMode() == BazaarMode.INSTANT_BUY
				? "skyledger.lists.mode.instant_buy" : "skyledger.lists.mode.buy_order");
		addButton(modeLabel, panelX + 24 + middle + gap, rowA, middle, 18, Style.NORMAL, this::switchMode);

		int half = (panelWidth - gap) / 2;
		Button create = addButton(Component.translatable("skyledger.lists.new"), panelX, rowB, half, 18, Style.PRIMARY, this::openCreateForm);
		create.active = !lists.isReadOnly();
		addButton(Component.translatable("skyledger.common.back"), panelX + half + gap, rowB, panelWidth - half - gap, 18, Style.NORMAL, this::onClose);
	}

	@Override
	protected void extractLive(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		drawPriceStatus(graphics, lists.priceStatus());
		int y = 56;
		int width = panelWidth;
		if (lists.isReadOnly()) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, Component.translatable("skyledger.lists.readonly").getString(), width), panelX, y, Theme.ERROR);
		} else if (lists.lastSaveError().isPresent()) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, lists.lastSaveError().get(), width), panelX, y, Theme.ERROR);
		} else if (!refreshMessage.isEmpty()) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, refreshMessage, width), panelX, y, Theme.MUTED);
		} else {
			String notes = summaryNotes(lists.summarizeAll());
			if (!notes.isEmpty()) {
				UiText.left(graphics, this.font, UiText.truncate(this.font, notes, width), panelX, y, Theme.WARNING);
			}
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	/** Explains how trustworthy the total is: placeholder prices, stale prices, missing prices. */
	public static String summaryNotes(CostSummary summary) {
		StringBuilder notes = new StringBuilder();
		if (summary.unlinkedEntries() > 0) {
			append(notes, Component.translatable("skyledger.lists.note.unlinked", summary.unlinkedEntries()).getString());
		}
		if (summary.staleEntries() > 0) {
			append(notes, Component.translatable("skyledger.lists.note.stale", summary.staleEntries()).getString());
		}
		int otherUnpriced = summary.unpricedEntries() - summary.unlinkedEntries();
		if (otherUnpriced > 0) {
			append(notes, Component.translatable("skyledger.lists.note.unpriced", otherUnpriced).getString());
		}
		return notes.toString();
	}

	private static void append(StringBuilder builder, String text) {
		if (builder.length() > 0) {
			builder.append(" | ");
		}
		builder.append(text);
	}

	private void refresh() {
		RefreshResult result = lists.requestPriceRefresh(true);
		refreshMessage = Component.translatable("skyledger.refresh." + result.name().toLowerCase(java.util.Locale.ROOT)).getString();
		this.minecraft.gui.setScreen(this);
	}

	private void switchMode() {
		lists.setBazaarMode(lists.bazaarMode().other());
		this.minecraft.gui.setScreen(this);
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
				() -> new ListDetailScreen(this, home, lists, catalog, recipes, createdId[0]));
		this.minecraft.gui.setScreen(form);
	}
}
