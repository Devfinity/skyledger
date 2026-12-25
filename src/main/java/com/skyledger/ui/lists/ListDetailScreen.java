package com.skyledger.ui.lists;

import java.util.function.Supplier;
import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.ItemInfo;
import com.skyledger.common.CoinFormat;
import com.skyledger.lists.CostSummary;
import com.skyledger.lists.ListEntry;
import com.skyledger.lists.ListException;
import com.skyledger.lists.ListService;
import com.skyledger.lists.PriorityList;
import com.skyledger.ui.ConfirmDialogScreen;
import com.skyledger.ui.Theme;
import com.skyledger.ui.ThemedScreen;
import com.skyledger.ui.FormScreen;
import com.skyledger.recipes.RecipeService;
import com.skyledger.ui.recipes.RecipeBreakdownScreen;
import com.skyledger.ui.ItemFormScreen;
import com.skyledger.ui.ItemIcons;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * One priority list: its entries with check boxes, price lines and actions.
 *
 * <p>The list is looked up by id every time the screen is built, so the screen always shows the
 * current state. A completed list is shown locked: no checking, adding, editing or removing.
 */
public final class ListDetailScreen extends ThemedScreen {

	private static final int ROW_HEIGHT = 30;
	private static final int FIRST_ROW_Y = 72;
	private static final int FOOTER_HEIGHT = 80;

	/** A message shown under the title. */
	private record Notice(String text, int color) {
	}

	/** What is drawn next to a row's buttons. The price line is worked out every frame so it follows live price updates. */
	private record RowText(ListEntry entry, String name, int textWidth, int y, int textX, int iconX, int tableX, Button table) {
	}

	private final Screen parent;
	private final Supplier<Screen> home;
	private final ListService lists;
	private final ItemCatalog catalog;
	private final RecipeService recipes;
	private final String listId;
	private final Notice notice;
	private final List<RowText> rowTexts = new ArrayList<>();
	private int page;

	public ListDetailScreen(Screen parent, Supplier<Screen> home, ListService lists, ItemCatalog catalog, RecipeService recipes, String listId) {
		this(parent, home, lists, catalog, recipes, listId, 0, null);
	}

	private ListDetailScreen(Screen parent, Supplier<Screen> home, ListService lists, ItemCatalog catalog, RecipeService recipes, String listId, int page, Notice notice) {
		super(Component.translatable("skyledger.lists.detail.title"));
		this.parent = parent;
		this.home = home;
		this.lists = lists;
		this.catalog = catalog;
		this.recipes = recipes;
		this.listId = listId;
		this.page = page;
		this.notice = notice;
	}

	@Override
	protected void init() {
		rowTexts.clear();
		// Asking is cheap: the refresh gate decides whether anything is downloaded.
		lists.requestPriceRefresh(false);
		recipes.requestRecipeLoad();
		Optional<PriorityList> found = lists.find(listId);
		if (found.isEmpty()) {
			this.minecraft.gui.setScreen(parent);
			return;
		}
		PriorityList list = found.get();
		boolean locked = list.isCompleted() || lists.isReadOnly();

		beginWideLayout();
		header(list.getName());
		int x = panelX;
		List<ListEntry> entries = list.getEntries();

		CostSummary summary = lists.summarize(list);
		String line;
		if (list.isCompleted()) {
			line = Component.translatable("skyledger.lists.completed", list.getCompletedOn() == null ? "?" : list.getCompletedOn().toString()).getString();
		} else {
			line = Component.translatable("skyledger.lists.detail.summary",
					summary.completedEntries(), summary.totalEntries(), CoinFormat.format(summary.remainingCoins())).getString();
		}
		text(x, 22, line, list.isCompleted() ? Theme.SUCCESS : Theme.TEXT, panelWidth);
		double fraction = summary.totalEntries() == 0 ? 0 : (double) summary.completedEntries() / summary.totalEntries();
		bar(x, 33, panelWidth, 4, fraction, Theme.ACCENT);
		String notes = ListsScreen.summaryNotes(summary);
		if (!notes.isEmpty()) {
			text(x, 40, notes, Theme.WARNING, panelWidth);
		}
		if (list.isCompleted()) {
			text(x, 49, Component.translatable("skyledger.lists.locked").getString(), Theme.MUTED, panelWidth);
		}

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = Math.max(1, (entries.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));

		int from = page * perPage;
		int to = Math.min(entries.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			ListEntry entry = entries.get(i);
			panel(x, y - 2, panelWidth, 28, Theme.CARD, entry.isCompleted() ? Theme.SUCCESS : Theme.BORDER);
			addEntryRow(list, entry, x, panelWidth, y, locked);
			y += ROW_HEIGHT;
		}
		if (entries.isEmpty()) {
			emptyState(FIRST_ROW_Y, Component.translatable("skyledger.lists.detail.empty").getString());
		}

		pager(this.height - 72, page, pageCount, this::changePage);

		int half = Math.min(150, (panelWidth - 6) / 2);
		int left = this.width / 2 - half - 3;
		int right = this.width / 2 + 3;
		int row1 = this.height - 48;
		int row2 = this.height - 26;

		Button add = addButton(Component.translatable("skyledger.lists.add"), left, row1, half, 18, Style.PRIMARY, this::openAddForm);
		add.active = !locked;
		Button rename = addButton(Component.translatable("skyledger.lists.rename"), right, row1, half, 18, Style.NORMAL, () -> openRenameForm(list));
		rename.active = !locked;
		Button delete = addButton(Component.translatable("skyledger.lists.delete"), left, row2, half, 18, Style.DANGER, () -> confirmDeleteList(list));
		delete.active = !lists.isReadOnly();
		addButton(Component.translatable("skyledger.common.back"), right, row2, half, 18, Style.NORMAL, this::onClose);
	}

	private void addEntryRow(PriorityList list, ListEntry entry, int x, int panelWidth, int y, boolean locked) {
		Button toggle = addButton(Component.literal(entry.isCompleted() ? "[x]" : "[ ]"), x + 3, y + 2, 24, 20,
				entry.isCompleted() ? Style.DONE : Style.NORMAL, () -> onToggle(entry));
		toggle.active = !locked;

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
			// The crafting table icon is drawn over this button; it shows the recipe and craft-or-buy.
			table = addButton(Component.empty(), slotX, y + 2, 20, 20, Style.NORMAL, () -> openRecipe(entry));
			tableX = slotX + 2;
			leftmostButton = slotX;
		}
		Button edit = addButton(Component.translatable("skyledger.lists.edit"), editX, y + 2, editWidth, 20, Style.NORMAL, () -> openEditForm(entry));
		edit.active = !locked;
		Button remove = addButton(Component.literal("X"), removeX, y + 2, removeWidth, 20, Style.DANGER_SOFT, () -> onRemove(entry));
		remove.active = !locked;

		int iconX = x + 31;
		int textX = iconX + ItemIcons.SIZE + 4;
		int textWidth = leftmostButton - textX - 4;
		String name = UiText.truncate(this.font, entry.getQuantity() + " x " + entry.getName(), textWidth);
		rowTexts.add(new RowText(entry, name, textWidth, y, textX, iconX, tableX, table));
	}

	/** Notices and the per-row text: live, because prices update while the screen is open. */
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
			UiText.left(graphics, this.font, row.name(), row.textX(), row.y() + 3, row.entry().isCompleted() ? Theme.MUTED : Theme.TEXT);
			PriceText.Line price = PriceText.entry(lists.priceOf(row.entry()), row.entry().getQuantity(), now);
			UiText.left(graphics, this.font, UiText.truncate(this.font, price.text(), row.textWidth()), row.textX(), row.y() + 14, themed(price.color()));
		}
	}

	/** The crafting table icons go on top of the themed button faces. */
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
		if (lists.isReadOnly()) {
			return new Notice(Component.translatable("skyledger.lists.readonly").getString(), Theme.ERROR);
		}
		return lists.lastSaveError().map(text -> new Notice(text, Theme.ERROR)).orElse(null);
	}

	// ---- actions ----

	private void changePage(int delta) {
		this.minecraft.gui.setScreen(refreshed(page + delta, null));
	}

	private Screen refreshed(int atPage, Notice withNotice) {
		return new ListDetailScreen(parent, home, lists, catalog, recipes, listId, atPage, withNotice);
	}

	/** Runs a change, then returns the screen to show: this list again, or the parent if it vanished. */
	private Screen run(Runnable change, String successText) {
		try {
			change.run();
		} catch (ListException e) {
			return refreshed(page, new Notice(e.getMessage(), Theme.ERROR));
		}
		Optional<PriorityList> list = lists.find(listId);
		if (list.isEmpty()) {
			// The list was completed: it now lives only in Goal History, so go back to the lists.
			return new com.skyledger.ui.CongratsScreen(home);
		}
		return refreshed(page, successText == null ? null : new Notice(successText, Theme.SUCCESS));
	}

	private void onToggle(ListEntry entry) {
		boolean target = !entry.isCompleted();
		Runnable change = () -> lists.setEntryCompleted(listId, entry.getId(), target);
		if (target && lists.wouldCompleteByChecking(listId, entry.getId())) {
			confirm(Component.translatable("skyledger.lists.confirm.complete.title"),
					List.of(Component.translatable("skyledger.lists.confirm.complete.line1").getString(),
							Component.translatable("skyledger.lists.confirm.complete.line2").getString()),
					Component.translatable("skyledger.lists.confirm.complete.button"), change);
		} else {
			this.minecraft.gui.setScreen(run(change, null));
		}
	}

	private void onRemove(ListEntry entry) {
		Runnable change = () -> lists.removeEntry(listId, entry.getId());
		if (lists.wouldCompleteByRemoving(listId, entry.getId())) {
			confirm(Component.translatable("skyledger.lists.confirm.remove_complete.title"),
					List.of(Component.translatable("skyledger.lists.confirm.remove_complete.line1").getString(),
							Component.translatable("skyledger.lists.confirm.complete.line2").getString()),
					Component.translatable("skyledger.lists.confirm.complete.button"), change);
		} else {
			this.minecraft.gui.setScreen(run(change, null));
		}
	}

	private void confirm(Component title, List<String> lines, Component confirmLabel, Runnable change) {
		this.minecraft.gui.setScreen(new ConfirmDialogScreen(title, lines, confirmLabel, refreshed(page, null),
				() -> run(change, null)));
	}

	private void confirmDeleteList(PriorityList list) {
		this.minecraft.gui.setScreen(new ConfirmDialogScreen(
				Component.translatable("skyledger.lists.confirm.delete.title"),
				List.of(list.getName(), Component.translatable("skyledger.lists.confirm.delete.line").getString()),
				Component.translatable("skyledger.lists.delete"),
				ThemedScreen.Style.DANGER,
				refreshed(page, null),
				() -> {
					try {
						lists.deleteList(listId);
						return parent;
					} catch (ListException e) {
						return refreshed(page, new Notice(e.getMessage(), Theme.ERROR));
					}
				}));
	}

	private void openAddForm() {
		this.minecraft.gui.setScreen(new ItemFormScreen(
				Component.translatable("skyledger.lists.form.add"), catalog, "", null, "1",
				ListService.MAX_ITEM_NAME_LENGTH, refreshed(page, null),
				(name, quantity, chosen) -> {
					try {
						int amount = ListService.parseQuantity(quantity);
						ListEntry created = lists.addEntry(listId, name, amount);
						// The item picked while typing is linked at once, so the entry has a real price straight away.
						if (chosen != null) {
							lists.linkEntry(listId, created.getId(), chosen.id(), chosen.name());
						}
						return Optional.empty();
					} catch (ListException e) {
						return Optional.of(e.getMessage());
					}
				},
				() -> refreshed(lastPage(), null)));
	}

	private void openEditForm(ListEntry entry) {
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
						lists.editEntry(listId, entry.getId(), name, amount);
						if (chosen != null && !chosen.id().equals(entry.getItemId())) {
							lists.linkEntry(listId, entry.getId(), chosen.id(), chosen.name());
						}
						return Optional.empty();
					} catch (ListException e) {
						return Optional.of(e.getMessage());
					}
				},
				() -> refreshed(page, null)));
	}

	private void openRecipe(ListEntry entry) {
		this.minecraft.gui.setScreen(new RecipeBreakdownScreen(refreshed(page, null), recipes, entry.getItemId(), entry.getQuantity()));
	}

	private void openRenameForm(PriorityList list) {
		this.minecraft.gui.setScreen(new FormScreen(
				Component.translatable("skyledger.lists.form.rename"),
				List.of(new FormScreen.Field(Component.translatable("skyledger.lists.field.name"), list.getName(), ListService.MAX_LIST_NAME_LENGTH)),
				refreshed(page, null),
				values -> {
					try {
						lists.renameList(listId, values[0]);
						return Optional.empty();
					} catch (ListException e) {
						return Optional.of(e.getMessage());
					}
				},
				() -> refreshed(page, null)));
	}

	/** A large page number; init() clamps it to the real last page, so a new entry is visible. */
	private static int lastPage() {
		return Integer.MAX_VALUE / 2;
	}
}
