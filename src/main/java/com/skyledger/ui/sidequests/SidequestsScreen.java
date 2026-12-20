package com.skyledger.ui.sidequests;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.CoinFormat;
import com.skyledger.lists.CostSummary;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.recipes.RecipeService;
import com.skyledger.sidequests.Sidequest;
import com.skyledger.sidequests.SidequestException;
import com.skyledger.sidequests.SidequestService;
import com.skyledger.ui.FormScreen;
import com.skyledger.ui.UiText;
import com.skyledger.ui.lists.ListsScreen;
import com.skyledger.ui.lists.PriceText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/** Shows all sidequests, one button each, with a combined cost summary of the open ones. */
public final class SidequestsScreen extends Screen {

	private static final int ROW_HEIGHT = 24;
	private static final int FIRST_ROW_Y = 72;
	private static final int FOOTER_HEIGHT = 84;

	private final Screen parent;
	private final SidequestService sidequests;
	private final ItemCatalog catalog;
	private final RecipeService recipes;
	private int page;
	/** Result of the last Refresh press, shown until the screen closes. */
	private String refreshMessage = "";

	public SidequestsScreen(Screen parent, SidequestService sidequests, ItemCatalog catalog, RecipeService recipes) {
		super(Component.translatable("skyledger.sidequests.title"));
		this.parent = parent;
		this.sidequests = sidequests;
		this.catalog = catalog;
		this.recipes = recipes;
	}

	@Override
	protected void init() {
		// Asking is cheap: the refresh gate decides whether anything is downloaded.
		sidequests.requestPriceRefresh(false);
		catalog.requestLoadIfNeeded();
		int panelWidth = Math.min(300, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		List<Sidequest> all = sidequests.sidequests();

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = Math.max(1, (all.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));

		int from = page * perPage;
		int to = Math.min(all.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			Sidequest quest = all.get(i);
			String state = quest.isCompleted() ? " [done]" : "";
			String label = quest.getName() + " (" + quest.getEntries().size() + ")" + state;
			label = UiText.truncate(this.font, label, panelWidth - 12);
			this.addRenderableWidget(Button.builder(Component.literal(label),
							clicked -> this.minecraft.gui.setScreen(new SidequestDetailScreen(this, sidequests, catalog, recipes, quest.getId())))
					.bounds(x, y, panelWidth, 20)
					.build());
			y += ROW_HEIGHT;
		}

		int footerY = this.height - 28;
		int settingsY = footerY - 24;
		Button previous = Button.builder(Component.literal("<"), clicked -> changePage(-1))
				.bounds(x, settingsY, 20, 20).build();
		previous.active = page > 0;
		this.addRenderableWidget(previous);
		Button next = Button.builder(Component.literal(">"), clicked -> changePage(1))
				.bounds(x + panelWidth - 20, settingsY, 20, 20).build();
		next.active = page < pageCount - 1;
		this.addRenderableWidget(next);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.lists.refresh"), clicked -> refresh())
				.bounds(x + 24, settingsY, panelWidth - 48, 20).build());

		Button create = Button.builder(Component.translatable("skyledger.sidequests.new"), clicked -> openCreateForm())
				.bounds(this.width / 2 - 104, footerY, 100, 20).build();
		create.active = !sidequests.isReadOnly();
		this.addRenderableWidget(create);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(this.width / 2 + 4, footerY, 100, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		UiText.centered(graphics, this.font, this.title.getString(), center, 12, UiText.WHITE);

		CostSummary open = CostSummary.EMPTY;
		int openCount = 0;
		for (Sidequest quest : sidequests.sidequests()) {
			if (quest.isActive()) {
				open = open.plus(sidequests.summarize(quest));
				openCount++;
			}
		}
		String summary = Component.translatable("skyledger.sidequests.summary", openCount, CoinFormat.format(open.remainingCoins())).getString();
		UiText.centered(graphics, this.font, UiText.truncate(this.font, summary, this.width - 20), center, 28, UiText.WHITE);
		String notes = ListsScreen.summaryNotes(open);
		if (!notes.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, notes, this.width - 20), center, 38, UiText.YELLOW);
		}
		PriceText.Line status = PriceText.status(sidequests.priceStatus(), Instant.now());
		UiText.centered(graphics, this.font, UiText.truncate(this.font, status.text(), this.width - 20), center, 48, status.color());
		if (sidequests.isReadOnly()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.sidequests.readonly").getString(), center, 58, UiText.RED);
		} else if (sidequests.lastSaveError().isPresent()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, sidequests.lastSaveError().get(), this.width - 20), center, 58, UiText.RED);
		} else if (!refreshMessage.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, refreshMessage, this.width - 20), center, 58, UiText.WHITE);
		}
		if (sidequests.sidequests().isEmpty()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.sidequests.none").getString(), center, FIRST_ROW_Y + 8, UiText.GREY);
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private void refresh() {
		RefreshResult result = sidequests.requestPriceRefresh(true);
		refreshMessage = Component.translatable("skyledger.refresh." + result.name().toLowerCase(Locale.ROOT)).getString();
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
				() -> new SidequestDetailScreen(this, sidequests, catalog, recipes, createdId[0]));
		this.minecraft.gui.setScreen(form);
	}
}
