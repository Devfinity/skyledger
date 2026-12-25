package com.skyledger.ui.sidequests;

import java.util.function.Supplier;
import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.CoinFormat;
import com.skyledger.lists.CostSummary;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.recipes.RecipeService;
import com.skyledger.sidequests.Sidequest;
import com.skyledger.sidequests.SidequestException;
import com.skyledger.sidequests.SidequestService;
import com.skyledger.ui.FormScreen;
import com.skyledger.ui.Theme;
import com.skyledger.ui.ThemedScreen;
import com.skyledger.ui.UiText;
import com.skyledger.ui.lists.ListsScreen;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** All open sidequests as cards (items, cost) with a combined summary. A completed sidequest lives in Goal History only. */
public final class SidequestsScreen extends ThemedScreen {

	private static final int MAX_PANEL_WIDTH = 440;
	private static final int CARD_HEIGHT = 34;
	private static final int ROW_GAP = 8;
	private static final int FIRST_ROW_Y = 72;
	private static final int FOOTER_HEIGHT = 56;

	private final Screen parent;
	private final Supplier<Screen> home;
	private final SidequestService sidequests;
	private final ItemCatalog catalog;
	private final RecipeService recipes;
	private int page;
	/** Result of the last Refresh press, shown until the screen closes. */
	private String refreshMessage = "";

	public SidequestsScreen(Screen parent, Supplier<Screen> home, SidequestService sidequests, ItemCatalog catalog, RecipeService recipes) {
		super(Component.translatable("skyledger.sidequests.title"));
		this.parent = parent;
		this.home = home;
		this.sidequests = sidequests;
		this.catalog = catalog;
		this.recipes = recipes;
	}

	private CostSummary openCost() {
		CostSummary open = CostSummary.EMPTY;
		for (Sidequest quest : sidequests.sidequests()) {
			if (quest.isActive()) {
				open = open.plus(sidequests.summarize(quest));
			}
		}
		return open;
	}

	@Override
	protected void init() {
		// Asking is cheap: the refresh gate decides whether anything is downloaded.
		sidequests.requestPriceRefresh(false);
		catalog.requestLoadIfNeeded();
		beginWideLayout();
		header(this.title.getString());
		List<Sidequest> all = sidequests.sidequests();
		CostSummary total = openCost();

		int gap = 4;
		int cardWidth = (panelWidth - 2 * gap) / 3;
		String[] labels = {"skyledger.sidequests.stat.quests", "skyledger.sidequests.stat.items", "skyledger.lists.stat.cost"};
		boolean unpriced = total.unpricedEntries() > 0;
		String[] values = {Integer.toString(all.size()), Integer.toString(total.totalEntries()),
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
			Sidequest quest = all.get(i);
			CostSummary cost = sidequests.summarize(quest);
			panel(panelX, y, panelWidth, CARD_HEIGHT, Theme.CARD, Theme.BORDER);
			fill(panelX + 1, y + 1, panelX + 3, y + CARD_HEIGHT - 1, Theme.OLIVE);
			int inner = panelWidth - 16 - 100;
			text(panelX + 8, y + 7, quest.getName(), Theme.TEXT, inner);
			String line = Component.translatable("skyledger.dashboard.quests.row", quest.getEntries().size(),
					CoinFormat.compact(cost.remainingCoins()) + (cost.unpricedEntries() > 0 ? "+" : "")).getString();
			text(panelX + 8, y + 19, line, cost.unpricedEntries() > 0 ? Theme.WARNING : Theme.MUTED, inner);
			String id = quest.getId();
			addButton(Component.translatable("skyledger.dashboard.open"), panelX + panelWidth - 96, y + 9, 42, 16, Style.NORMAL,
					() -> this.minecraft.gui.setScreen(new SidequestDetailScreen(this, home, sidequests, catalog, recipes, id)));
			Button promote = addButton(Component.translatable("skyledger.dashboard.promote"), panelX + panelWidth - 52, y + 9, 46, 16, Style.NORMAL,
					() -> this.minecraft.gui.setScreen(new PromoteScreen(this, sidequests, id, () -> this)));
			promote.active = !sidequests.isReadOnly();
			y += CARD_HEIGHT + ROW_GAP;
		}
		if (all.isEmpty()) {
			emptyState(FIRST_ROW_Y, Component.translatable("skyledger.sidequests.none").getString());
		}

		int rowA = this.height - 48;
		int rowB = this.height - 26;
		Button previous = addButton(Component.literal("<"), panelX, rowA, 20, 18, Style.NORMAL, () -> changePage(-1));
		previous.active = page > 0;
		Button next = addButton(Component.literal(">"), panelX + panelWidth - 20, rowA, 20, 18, Style.NORMAL, () -> changePage(1));
		next.active = page < pageCount - 1;
		addButton(Component.translatable("skyledger.lists.refresh"), panelX + 24, rowA, panelWidth - 48, 18, Style.NORMAL, this::refresh);

		int half = (panelWidth - gap) / 2;
		Button create = addButton(Component.translatable("skyledger.sidequests.new"), panelX, rowB, half, 18, Style.PRIMARY, this::openCreateForm);
		create.active = !sidequests.isReadOnly();
		addButton(Component.translatable("skyledger.common.back"), panelX + half + gap, rowB, panelWidth - half - gap, 18, Style.NORMAL, this::onClose);
	}

	@Override
	protected void extractLive(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		drawPriceStatus(graphics, sidequests.priceStatus());
		int y = 56;
		if (sidequests.isReadOnly()) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, Component.translatable("skyledger.sidequests.readonly").getString(), panelWidth), panelX, y, Theme.ERROR);
		} else if (sidequests.lastSaveError().isPresent()) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, sidequests.lastSaveError().get(), panelWidth), panelX, y, Theme.ERROR);
		} else if (!refreshMessage.isEmpty()) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, refreshMessage, panelWidth), panelX, y, Theme.MUTED);
		} else {
			String notes = ListsScreen.summaryNotes(openCost());
			if (!notes.isEmpty()) {
				UiText.left(graphics, this.font, UiText.truncate(this.font, notes, panelWidth), panelX, y, Theme.WARNING);
			}
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private void refresh() {
		RefreshResult result = sidequests.requestPriceRefresh(true);
		refreshMessage = Component.translatable("skyledger.refresh." + result.name().toLowerCase(Locale.ROOT)).getString();
		this.minecraft.gui.setScreen(this);
	}

	private void changePage(int delta) {
		page += delta;
		this.minecraft.gui.setScreen(this);
	}

	private void openCreateForm() {
		String[] createdId = new String[1];
		Screen form = new FormScreen(
				Component.translatable("skyledger.sidequests.form.create"),
				List.of(new FormScreen.Field(Component.translatable("skyledger.sidequests.field.name"), "", SidequestService.MAX_NAME_LENGTH)),
				this,
				values -> {
					try {
						createdId[0] = sidequests.createSidequest(values[0]).getId();
						return Optional.empty();
					} catch (SidequestException e) {
						return Optional.of(e.getMessage());
					}
				},
				// A new sidequest opens straight away; Back from it returns to this screen.
				() -> new SidequestDetailScreen(this, home, sidequests, catalog, recipes, createdId[0]));
		this.minecraft.gui.setScreen(form);
	}
}
