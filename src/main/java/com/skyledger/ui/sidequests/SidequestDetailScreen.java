package com.skyledger.ui.sidequests;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.CoinFormat;
import com.skyledger.common.ItemInfo;
import com.skyledger.lists.CostSummary;
import com.skyledger.lists.ListService;
import com.skyledger.sidequests.Sidequest;
import com.skyledger.sidequests.SidequestEntry;
import com.skyledger.sidequests.SidequestException;
import com.skyledger.sidequests.SidequestService;
import com.skyledger.ui.ConfirmDialogScreen;
import com.skyledger.ui.FormScreen;
import com.skyledger.recipes.RecipeService;
import com.skyledger.ui.recipes.RecipeBreakdownScreen;
import com.skyledger.ui.ItemFormScreen;
import com.skyledger.ui.ItemIcons;
import com.skyledger.ui.UiText;
import com.skyledger.ui.lists.ListsScreen;
import com.skyledger.ui.lists.PriceText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * One sidequest: its items with price lines and the actions Add, Rename, Complete, Promote and Delete.
 *
 * <p>The sidequest is looked up by id every time the screen is built, so the screen always shows the current state.
 * A completed sidequest is shown locked.
 */
public final class SidequestDetailScreen extends Screen {

	private static final int ROW_HEIGHT = 24;
	private static final int FIRST_ROW_Y = 66;
	private static final int FOOTER_HEIGHT = 106;

	/** A message shown under the title. */
	private record Notice(String text, int color) {
	}

	/** What is drawn next to a row's buttons. The price line is worked out every frame so it follows live price updates. */
	private record RowText(SidequestEntry entry, String name, int textWidth, int y, int textX, int tableX, Button table) {
	}

	private final Screen parent;
	private final SidequestService sidequests;
	private final ItemCatalog catalog;
	private final RecipeService recipes;
	private final String questId;
	private final Notice notice;
	private final List<RowText> rowTexts = new ArrayList<>();
	private int page;

	public SidequestDetailScreen(Screen parent, SidequestService sidequests, ItemCatalog catalog, RecipeService recipes, String questId) {
		this(parent, sidequests, catalog, recipes, questId, 0, null);
	}

	private SidequestDetailScreen(Screen parent, SidequestService sidequests, ItemCatalog catalog, RecipeService recipes, String questId,
			int page, Notice notice) {
		super(Component.translatable("skyledger.sidequests.detail.title"));
		this.parent = parent;
		this.sidequests = sidequests;
		this.catalog = catalog;
		this.recipes = recipes;
		this.questId = questId;
		this.page = page;
		this.notice = notice;
	}

	@Override
	protected void init() {
		rowTexts.clear();
		recipes.requestRecipeLoad();
		sidequests.requestPriceRefresh(false);
		Optional<Sidequest> found = sidequests.find(questId);
		if (found.isEmpty()) {
			this.minecraft.gui.setScreen(parent);
			return;
		}
		Sidequest quest = found.get();
		boolean locked = !quest.isActive() || sidequests.isReadOnly();

		int panelWidth = Math.min(360, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		List<SidequestEntry> entries = quest.getEntries();

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = Math.max(1, (entries.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));

		int from = page * perPage;
		int to = Math.min(entries.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			addEntryRow(quest, entries.get(i), x, panelWidth, y, locked);
			y += ROW_HEIGHT;
		}

		int pagerY = this.height - 100;
		Button previous = Button.builder(Component.literal("<"), clicked -> goToPage(page - 1))
				.bounds(x, pagerY, 20, 20).build();
		previous.active = page > 0;
		this.addRenderableWidget(previous);
		Button next = Button.builder(Component.literal(">"), clicked -> goToPage(page + 1))
				.bounds(x + panelWidth - 20, pagerY, 20, 20).build();
		next.active = page < pageCount - 1;
		this.addRenderableWidget(next);

		int half = Math.min(150, (panelWidth - 4) / 2);
		int left = this.width / 2 - half - 2;
		int right = this.width / 2 + 2;
		int row1 = this.height - 76;
		int row2 = this.height - 52;
		int row3 = this.height - 28;
		boolean hasItems = !entries.isEmpty();

		Button add = Button.builder(Component.translatable("skyledger.lists.add"), clicked -> openAddForm())
				.bounds(left, row1, half, 20).build();
		add.active = !locked;
		this.addRenderableWidget(add);
		Button rename = Button.builder(Component.translatable("skyledger.lists.rename"), clicked -> openRenameForm(quest))
				.bounds(right, row1, half, 20).build();
		rename.active = !locked;
		this.addRenderableWidget(rename);

		Button complete = Button.builder(Component.translatable("skyledger.sidequests.complete"), clicked -> confirmComplete())
				.bounds(left, row2, half, 20).build();
		complete.active = !locked && hasItems;
		this.addRenderableWidget(complete);
		Button promote = Button.builder(Component.translatable("skyledger.sidequests.promote"), clicked -> openPromote())
				.bounds(right, row2, half, 20).build();
		promote.active = !locked && hasItems;
		this.addRenderableWidget(promote);

		Button delete = Button.builder(Component.translatable("skyledger.sidequests.delete"), clicked -> confirmDelete(quest))
				.bounds(left, row3, half, 20).build();
		delete.active = !sidequests.isReadOnly();
		this.addRenderableWidget(delete);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(right, row3, half, 20).build());
	}

	private void addEntryRow(Sidequest quest, SidequestEntry entry, int x, int panelWidth, int y, boolean locked) {
		int removeX = x + panelWidth - 20;
		int editX = removeX - 40;
		int leftmostButton = editX;
		int slotX = editX - 24;
		int tableX = -1;
		Button table = null;
		if (entry.isLinked()) {
			table = Button.builder(Component.empty(), clicked -> openRecipe(entry))
					.bounds(slotX, y, 20, 20).build();
			this.addRenderableWidget(table);
			tableX = slotX + 2;
			leftmostButton = slotX;
		}
		Button edit = Button.builder(Component.translatable("skyledger.lists.edit"), clicked -> openEditForm(entry))
				.bounds(editX, y, 38, 20).build();
		edit.active = !locked;
		this.addRenderableWidget(edit);
		Button remove = Button.builder(Component.literal("X"), clicked -> onRemove(entry))
				.bounds(removeX, y, 20, 20).build();
		remove.active = !locked;
		this.addRenderableWidget(remove);

		int textX = x + 4 + ItemIcons.SIZE + 4;
		int textWidth = leftmostButton - textX - 4;
		String name = UiText.truncate(this.font, entry.getQuantity() + " x " + entry.getName(), textWidth);
		rowTexts.add(new RowText(entry, name, textWidth, y, textX, tableX, table));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		Optional<Sidequest> found = sidequests.find(questId);
		if (found.isEmpty()) {
			return;
		}
		Sidequest quest = found.get();
		int panelWidth = Math.min(360, this.width - 20);
		int x = (this.width - panelWidth) / 2;

		UiText.centered(graphics, this.font, UiText.truncate(this.font, quest.getName(), this.width - 20), center, 10, UiText.WHITE);

		CostSummary summary = sidequests.summarize(quest);
		String line;
		int lineColor = UiText.WHITE;
		if (quest.isCompleted()) {
			line = Component.translatable("skyledger.sidequests.completed", String.valueOf(quest.getCompletedOn())).getString();
			lineColor = UiText.GREEN;
		} else {
			line = Component.translatable("skyledger.sidequests.detail.summary",
					summary.totalEntries(), CoinFormat.format(summary.remainingCoins())).getString();
		}
		UiText.centered(graphics, this.font, UiText.truncate(this.font, line, this.width - 20), center, 24, lineColor);

		String notes = ListsScreen.summaryNotes(summary);
		if (!notes.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, notes, this.width - 20), center, 36, UiText.YELLOW);
		}
		if (!quest.isActive()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.sidequests.locked").getString(), center, 48, UiText.GREY);
		}
		Notice shown = currentNotice();
		if (shown != null) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, shown.text(), this.width - 20), center, quest.isActive() ? 48 : 57, shown.color());
		}

		Instant now = Instant.now();
		for (RowText row : rowTexts) {
			String material = row.entry().isLinked()
					? catalog.find(row.entry().getItemId()).map(ItemInfo::material).orElse(null)
					: null;
			ItemIcons.draw(graphics, material, x + 4, row.y() + 2);
			if (row.table() != null) {
				// Only items that can be crafted, forged or bought from an NPC get the button.
				boolean craftable = recipes.isLoaded() && recipes.isObtainable(row.entry().getItemId());
				row.table().visible = craftable;
				row.table().active = craftable;
				if (craftable) {
					ItemIcons.drawCraftingTable(graphics, row.tableX(), row.y() + 2);
				}
			}
			UiText.left(graphics, this.font, row.name(), row.textX(), row.y() + 1, UiText.WHITE);
			PriceText.Line price = PriceText.entry(sidequests.priceOf(row.entry()), row.entry().getQuantity(), now);
			UiText.left(graphics, this.font, UiText.truncate(this.font, price.text(), row.textWidth()), row.textX(), row.y() + 11, price.color());
		}
		if (quest.getEntries().isEmpty()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.sidequests.detail.empty").getString(), center, FIRST_ROW_Y + 8, UiText.GREY);
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private Notice currentNotice() {
		if (notice != null) {
			return notice;
		}
		if (sidequests.isReadOnly()) {
			return new Notice(Component.translatable("skyledger.sidequests.readonly").getString(), UiText.RED);
		}
		return sidequests.lastSaveError().map(text -> new Notice(text, UiText.RED)).orElse(null);
	}

	// ---- actions ----

	private void goToPage(int newPage) {
		this.minecraft.gui.setScreen(refreshed(newPage, null));
	}

	private Screen refreshed(int atPage, Notice withNotice) {
		return new SidequestDetailScreen(parent, sidequests, catalog, recipes, questId, atPage, withNotice);
	}

	/** Runs a change, then returns this sidequest again, with a message about the result. */
	private Screen run(Runnable change, String successText) {
		try {
			change.run();
		} catch (SidequestException e) {
			return refreshed(page, new Notice(e.getMessage(), UiText.RED));
		}
		if (sidequests.find(questId).isEmpty()) {
			// The sidequest was completed: it now lives only in Goal History, so go back to the sidequests.
			return parent;
		}
		return refreshed(page, successText == null ? null : new Notice(successText, UiText.GREEN));
	}

	private void onRemove(SidequestEntry entry) {
		this.minecraft.gui.setScreen(run(() -> sidequests.removeEntry(questId, entry.getId()), null));
	}

	private void confirmComplete() {
		this.minecraft.gui.setScreen(new ConfirmDialogScreen(
				Component.translatable("skyledger.sidequests.confirm.complete.title"),
				List.of(Component.translatable("skyledger.sidequests.confirm.complete.line1").getString(),
						Component.translatable("skyledger.sidequests.confirm.complete.line2").getString()),
				Component.translatable("skyledger.sidequests.complete"),
				refreshed(page, null),
				() -> run(() -> sidequests.complete(questId), Component.translatable("skyledger.sidequests.just_completed").getString())));
	}

	private void confirmDelete(Sidequest quest) {
		this.minecraft.gui.setScreen(new ConfirmDialogScreen(
				Component.translatable("skyledger.sidequests.confirm.delete.title"),
				List.of(quest.getName(), Component.translatable("skyledger.sidequests.confirm.delete.line").getString()),
				Component.translatable("skyledger.sidequests.delete"),
				refreshed(page, null),
				() -> {
					try {
						sidequests.deleteSidequest(questId);
						return parent;
					} catch (SidequestException e) {
						return refreshed(page, new Notice(e.getMessage(), UiText.RED));
					}
				}));
	}

	private void openPromote() {
		// After a successful promotion the sidequest no longer exists, so the player goes back to the overview.
		this.minecraft.gui.setScreen(new PromoteScreen(refreshed(page, null), sidequests, questId, () -> parent));
	}

	private void openAddForm() {
		this.minecraft.gui.setScreen(new ItemFormScreen(
				Component.translatable("skyledger.lists.form.add"), catalog, "", null, "1",
				ListService.MAX_ITEM_NAME_LENGTH, refreshed(page, null),
				(name, quantity, chosen) -> {
					try {
						int amount = ListService.parseQuantity(quantity);
						SidequestEntry created = sidequests.addEntry(questId, name, amount);
						// The item picked while typing is linked at once, so the entry has a real price straight away.
						if (chosen != null) {
							sidequests.linkEntry(questId, created.getId(), chosen.id(), chosen.name());
						}
						return Optional.empty();
					} catch (SidequestException | com.skyledger.lists.ListException e) {
						return Optional.of(e.getMessage());
					}
				},
				() -> refreshed(Integer.MAX_VALUE / 2, null)));
	}

	private void openEditForm(SidequestEntry entry) {
		ItemInfo current = entry.isLinked()
				? catalog.find(entry.getItemId()).orElse(new ItemInfo(entry.getItemId(), entry.getName()))
				: null;
		// The link only counts while the shown name is the item's name; the form clears it when the name is changed.
		ItemInfo initial = current != null && current.name().equals(entry.getName()) ? current : null;
		this.minecraft.gui.setScreen(new ItemFormScreen(
				Component.translatable("skyledger.lists.form.edit"), catalog, entry.getName(), initial,
				Integer.toString(entry.getQuantity()), ListService.MAX_ITEM_NAME_LENGTH, refreshed(page, null),
				(name, quantity, chosen) -> {
					try {
						int amount = ListService.parseQuantity(quantity);
						sidequests.editEntry(questId, entry.getId(), name, amount);
						if (chosen != null && !chosen.id().equals(entry.getItemId())) {
							sidequests.linkEntry(questId, entry.getId(), chosen.id(), chosen.name());
						}
						return Optional.empty();
					} catch (SidequestException | com.skyledger.lists.ListException e) {
						return Optional.of(e.getMessage());
					}
				},
				() -> refreshed(page, null)));
	}

	private void openRecipe(SidequestEntry entry) {
		this.minecraft.gui.setScreen(new RecipeBreakdownScreen(refreshed(page, null), recipes, entry.getItemId(), entry.getQuantity()));
	}

	private void openRenameForm(Sidequest quest) {
		this.minecraft.gui.setScreen(new FormScreen(
				Component.translatable("skyledger.sidequests.form.rename"),
				List.of(new FormScreen.Field(Component.translatable("skyledger.sidequests.field.name"), quest.getName(), SidequestService.MAX_NAME_LENGTH)),
				refreshed(page, null),
				values -> {
					try {
						sidequests.renameSidequest(questId, values[0]);
						return Optional.empty();
					} catch (SidequestException e) {
						return Optional.of(e.getMessage());
					}
				},
				() -> refreshed(page, null)));
	}
}
