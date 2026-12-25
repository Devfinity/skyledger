package com.skyledger.ui.sidequests;

import java.util.function.Supplier;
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
import com.skyledger.ui.Theme;
import com.skyledger.ui.ThemedScreen;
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
public final class SidequestDetailScreen extends ThemedScreen {

	private static final int ROW_HEIGHT = 30;
	private static final int FIRST_ROW_Y = 72;
	private static final int FOOTER_HEIGHT = 106;

	/** A message shown under the title. */
	private record Notice(String text, int color) {
	}

	/** What is drawn next to a row's buttons. The price line is worked out every frame so it follows live price updates. */
	private record RowText(SidequestEntry entry, String name, int textWidth, int y, int textX, int iconX, int tableX, Button table) {
	}

	private final Screen parent;
	private final Supplier<Screen> home;
	private final SidequestService sidequests;
	private final ItemCatalog catalog;
	private final RecipeService recipes;
	private final String questId;
	private final Notice notice;
	private final List<RowText> rowTexts = new ArrayList<>();
	private int page;

	public SidequestDetailScreen(Screen parent, Supplier<Screen> home, SidequestService sidequests, ItemCatalog catalog, RecipeService recipes, String questId) {
		this(parent, home, sidequests, catalog, recipes, questId, 0, null);
	}

	private SidequestDetailScreen(Screen parent, Supplier<Screen> home, SidequestService sidequests, ItemCatalog catalog, RecipeService recipes, String questId,
			int page, Notice notice) {
		super(Component.translatable("skyledger.sidequests.detail.title"));
		this.parent = parent;
		this.home = home;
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

		beginWideLayout();
		header(quest.getName());
		int x = panelX;
		List<SidequestEntry> entries = quest.getEntries();

		CostSummary summary = sidequests.summarize(quest);
		String line;
		int lineColor = Theme.TEXT;
		if (quest.isCompleted()) {
			line = Component.translatable("skyledger.sidequests.completed", String.valueOf(quest.getCompletedOn())).getString();
			lineColor = Theme.SUCCESS;
		} else {
			line = Component.translatable("skyledger.sidequests.detail.summary",
					summary.totalEntries(), CoinFormat.format(summary.remainingCoins())).getString();
		}
		text(x, 22, line, lineColor, panelWidth);
		fill(x, 33, x + panelWidth, 35, Theme.OLIVE);
		String notes = ListsScreen.summaryNotes(summary);
		if (!notes.isEmpty()) {
			text(x, 40, notes, Theme.WARNING, panelWidth);
		}
		if (!quest.isActive()) {
			text(x, 49, Component.translatable("skyledger.sidequests.locked").getString(), Theme.MUTED, panelWidth);
		}

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = Math.max(1, (entries.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));

		int from = page * perPage;
		int to = Math.min(entries.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			panel(x, y - 2, panelWidth, 28, Theme.CARD, Theme.BORDER);
			addEntryRow(quest, entries.get(i), x, panelWidth, y, locked);
			y += ROW_HEIGHT;
		}
		if (entries.isEmpty()) {
			emptyState(FIRST_ROW_Y, Component.translatable("skyledger.sidequests.detail.empty").getString());
		}

		pager(this.height - 94, page, pageCount, this::changePage);

		int half = Math.min(150, (panelWidth - 6) / 2);
		int left = this.width / 2 - half - 3;
		int right = this.width / 2 + 3;
		int row1 = this.height - 70;
		int row2 = this.height - 48;
		int row3 = this.height - 26;
		boolean hasItems = !entries.isEmpty();

		Button add = addButton(Component.translatable("skyledger.lists.add"), left, row1, half, 18, Style.PRIMARY, this::openAddForm);
		add.active = !locked;
		Button rename = addButton(Component.translatable("skyledger.lists.rename"), right, row1, half, 18, Style.NORMAL, () -> openRenameForm(quest));
		rename.active = !locked;
		Button complete = addButton(Component.translatable("skyledger.sidequests.complete"), left, row2, half, 18, Style.PRIMARY, this::confirmComplete);
		complete.active = !locked && hasItems;
		Button promote = addButton(Component.translatable("skyledger.sidequests.promote"), right, row2, half, 18, Style.NORMAL, this::openPromote);
		promote.active = !locked && hasItems;
		Button delete = addButton(Component.translatable("skyledger.sidequests.delete"), left, row3, half, 18, Style.DANGER, () -> confirmDelete(quest));
		delete.active = !sidequests.isReadOnly();
		addButton(Component.translatable("skyledger.common.back"), right, row3, half, 18, Style.NORMAL, this::onClose);
	}

	private void addEntryRow(Sidequest quest, SidequestEntry entry, int x, int panelWidth, int y, boolean locked) {
		boolean roomy = panelWidth >= 560;
		int editWidth = roomy ? 54 : 38;
		int removeWidth = roomy ? 24 : 20;
		int removeX = x + panelWidth - removeWidth - 3;
		int editX = removeX - editWidth - 2;
		int leftmostButton = editX;
		int slotX = editX - 26;
		int tableX = -1;
		Button table = null;
		if (entry.isLinked()) {
			table = addButton(Component.empty(), slotX, y + 2, 20, 20, Style.NORMAL, () -> openRecipe(entry));
			tableX = slotX + 2;
			leftmostButton = slotX;
		}
		Button edit = addButton(Component.translatable("skyledger.lists.edit"), editX, y + 2, editWidth, 20, Style.NORMAL, () -> openEditForm(entry));
		edit.active = !locked;
		Button remove = addButton(Component.literal("X"), removeX, y + 2, removeWidth, 20, Style.DANGER_SOFT, () -> onRemove(entry));
		remove.active = !locked;

		int iconX = x + 6;
		int textX = iconX + ItemIcons.SIZE + 4;
		int textWidth = leftmostButton - textX - 4;
		String name = UiText.truncate(this.font, entry.getQuantity() + " x " + entry.getName(), textWidth);
		rowTexts.add(new RowText(entry, name, textWidth, y, textX, iconX, tableX, table));
	}

	@Override
	protected void extractLive(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		Notice shown = currentNotice();
		if (shown != null) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, shown.text(), panelWidth), panelX, 55, shown.color());
		}
		Instant now = Instant.now();
		for (RowText row : rowTexts) {
			String material = row.entry().isLinked()
					? catalog.find(row.entry().getItemId()).map(ItemInfo::material).orElse(null)
					: null;
			ItemIcons.draw(graphics, material, row.entry().isLinked() ? row.entry().getItemId() : null, row.iconX(), row.y() + 4);
			if (row.table() != null) {
				// Only items that can be crafted, forged or bought from an NPC get the button.
				boolean craftable = recipes.isLoaded() && recipes.isObtainable(row.entry().getItemId());
				row.table().visible = craftable;
				row.table().active = craftable;
			}
			UiText.left(graphics, this.font, row.name(), row.textX(), row.y() + 3, Theme.TEXT);
			PriceText.Line price = PriceText.entry(sidequests.priceOf(row.entry()), row.entry().getQuantity(), now);
			UiText.left(graphics, this.font, UiText.truncate(this.font, price.text(), row.textWidth()), row.textX(), row.y() + 14, themed(price.color()));
		}
	}

	@Override
	protected void extractOverlay(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		for (RowText row : rowTexts) {
			if (row.table() != null && row.table().visible) {
				ItemIcons.drawCraftingTable(graphics, row.tableX(), row.y() + 4);
			}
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
			return new Notice(Component.translatable("skyledger.sidequests.readonly").getString(), Theme.ERROR);
		}
		return sidequests.lastSaveError().map(text -> new Notice(text, Theme.ERROR)).orElse(null);
	}

	// ---- actions ----

	private void changePage(int delta) {
		this.minecraft.gui.setScreen(refreshed(page + delta, null));
	}

	private Screen refreshed(int atPage, Notice withNotice) {
		return new SidequestDetailScreen(parent, home, sidequests, catalog, recipes, questId, atPage, withNotice);
	}

	/** Runs a change, then returns this sidequest again, with a message about the result. */
	private Screen run(Runnable change, String successText) {
		try {
			change.run();
		} catch (SidequestException e) {
			return refreshed(page, new Notice(e.getMessage(), Theme.ERROR));
		}
		if (sidequests.find(questId).isEmpty()) {
			// The sidequest was completed: it now lives only in Goal History, so go back to the sidequests.
			return new com.skyledger.ui.CongratsScreen(home);
		}
		return refreshed(page, successText == null ? null : new Notice(successText, Theme.SUCCESS));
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
				ThemedScreen.Style.DANGER,
				refreshed(page, null),
				() -> {
					try {
						sidequests.deleteSidequest(questId);
						return parent;
					} catch (SidequestException e) {
						return refreshed(page, new Notice(e.getMessage(), Theme.ERROR));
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
