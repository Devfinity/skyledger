package com.skyledger.ui.lists;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.ItemInfo;
import com.skyledger.common.CoinFormat;
import com.skyledger.lists.CostSummary;
import com.skyledger.lists.ListEntry;
import com.skyledger.lists.ListException;
import com.skyledger.lists.ListService;
import com.skyledger.lists.PriorityList;
import com.skyledger.ui.ConfirmDialogScreen;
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
public final class ListDetailScreen extends Screen {

	private static final int ROW_HEIGHT = 24;
	private static final int FIRST_ROW_Y = 66;
	private static final int FOOTER_HEIGHT = 80;

	/** A message shown under the title. */
	private record Notice(String text, int color) {
	}

	/** What is drawn next to a row's buttons. The price line is worked out every frame so it follows live price updates. */
	private record RowText(ListEntry entry, String name, int textWidth, int y, int textX, int tableX, Button table) {
	}

	private final Screen parent;
	private final ListService lists;
	private final ItemCatalog catalog;
	private final RecipeService recipes;
	private final String listId;
	private final Notice notice;
	private final List<RowText> rowTexts = new ArrayList<>();
	private int page;

	public ListDetailScreen(Screen parent, ListService lists, ItemCatalog catalog, RecipeService recipes, String listId) {
		this(parent, lists, catalog, recipes, listId, 0, null);
	}

	private ListDetailScreen(Screen parent, ListService lists, ItemCatalog catalog, RecipeService recipes, String listId, int page, Notice notice) {
		super(Component.translatable("skyledger.lists.detail.title"));
		this.parent = parent;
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

		int panelWidth = Math.min(360, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		List<ListEntry> entries = list.getEntries();

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT) / ROW_HEIGHT);
		int pageCount = Math.max(1, (entries.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));

		int from = page * perPage;
		int to = Math.min(entries.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			ListEntry entry = entries.get(i);
			addEntryRow(list, entry, x, panelWidth, y, locked);
			y += ROW_HEIGHT;
		}

		int footerTop = this.height - 76;
		Button previous = Button.builder(Component.literal("<"), clicked -> goToPage(page - 1))
				.bounds(x, footerTop, 20, 20).build();
		previous.active = page > 0;
		this.addRenderableWidget(previous);
		Button next = Button.builder(Component.literal(">"), clicked -> goToPage(page + 1))
				.bounds(x + panelWidth - 20, footerTop, 20, 20).build();
		next.active = page < pageCount - 1;
		this.addRenderableWidget(next);

		int half = Math.min(150, (panelWidth - 4) / 2);
		int left = this.width / 2 - half - 2;
		int right = this.width / 2 + 2;
		int row1 = this.height - 52;
		int row2 = this.height - 28;

		Button add = Button.builder(Component.translatable("skyledger.lists.add"), clicked -> openAddForm())
				.bounds(left, row1, half, 20).build();
		add.active = !locked;
		this.addRenderableWidget(add);
		Button rename = Button.builder(Component.translatable("skyledger.lists.rename"), clicked -> openRenameForm(list))
				.bounds(right, row1, half, 20).build();
		rename.active = !locked;
		this.addRenderableWidget(rename);

		Button delete = Button.builder(Component.translatable("skyledger.lists.delete"), clicked -> confirmDeleteList(list))
				.bounds(left, row2, half, 20).build();
		delete.active = !lists.isReadOnly();
		this.addRenderableWidget(delete);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(right, row2, half, 20).build());
	}

	private void addEntryRow(PriorityList list, ListEntry entry, int x, int panelWidth, int y, boolean locked) {
		Button toggle = Button.builder(Component.literal(entry.isCompleted() ? "[x]" : "[ ]"), clicked -> onToggle(entry))
				.bounds(x, y, 24, 20).build();
		toggle.active = !locked;
		this.addRenderableWidget(toggle);

		int removeX = x + panelWidth - 20;
		int editX = removeX - 40;
		int leftmostButton = editX;
		int slotX = editX - 24;
		int tableX = -1;
		Button table = null;
		if (entry.isLinked()) {
			// The crafting table icon is drawn over this button; it shows the recipe and craft-or-buy.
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

		int textX = x + 28 + ItemIcons.SIZE + 4;
		int textWidth = leftmostButton - textX - 4;
		String name = UiText.truncate(this.font, entry.getQuantity() + " x " + entry.getName(), textWidth);
		rowTexts.add(new RowText(entry, name, textWidth, y, textX, tableX, table));
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		Optional<PriorityList> found = lists.find(listId);
		if (found.isEmpty()) {
			return;
		}
		PriorityList list = found.get();
		int panelWidth = Math.min(360, this.width - 20);
		int x = (this.width - panelWidth) / 2;

		UiText.centered(graphics, this.font, UiText.truncate(this.font, list.getName(), this.width - 20), center, 10, UiText.WHITE);

		CostSummary summary = lists.summarize(list);
		String line;
		if (list.isCompleted()) {
			line = Component.translatable("skyledger.lists.completed", list.getCompletedOn() == null ? "?" : list.getCompletedOn().toString()).getString();
		} else {
			line = Component.translatable("skyledger.lists.detail.summary",
					summary.completedEntries(), summary.totalEntries(), CoinFormat.format(summary.remainingCoins())).getString();
		}
		UiText.centered(graphics, this.font, UiText.truncate(this.font, line, this.width - 20), center, 24, list.isCompleted() ? UiText.GREEN : UiText.WHITE);

		String notes = ListsScreen.summaryNotes(summary);
		if (!notes.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, notes, this.width - 20), center, 36, UiText.YELLOW);
		}
		// The price update status is shown on the lists overview only, not inside a list.
		if (list.isCompleted()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.lists.locked").getString(), center, 48, UiText.GREY);
		}

		Notice shown = currentNotice();
		if (shown != null) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, shown.text(), this.width - 20), center, list.isCompleted() ? 57 : 48, shown.color());
		}

		Instant now = Instant.now();
		for (RowText row : rowTexts) {
			String material = row.entry().isLinked()
					? catalog.find(row.entry().getItemId()).map(ItemInfo::material).orElse(null)
					: null;
			ItemIcons.draw(graphics, material, x + 28, row.y() + 2);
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
			PriceText.Line price = PriceText.entry(lists.priceOf(row.entry()), row.entry().getQuantity(), now);
			UiText.left(graphics, this.font, UiText.truncate(this.font, price.text(), row.textWidth()), row.textX(), row.y() + 11, price.color());
		}
		if (list.getEntries().isEmpty()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.lists.detail.empty").getString(), center, FIRST_ROW_Y + 8, UiText.GREY);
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
			return new Notice(Component.translatable("skyledger.lists.readonly").getString(), UiText.RED);
		}
		return lists.lastSaveError().map(text -> new Notice(text, UiText.RED)).orElse(null);
	}

	// ---- actions ----

	private void goToPage(int newPage) {
		this.minecraft.gui.setScreen(refreshed(newPage, null));
	}

	private Screen refreshed(int atPage, Notice withNotice) {
		return new ListDetailScreen(parent, lists, catalog, recipes, listId, atPage, withNotice);
	}

	/** Runs a change, then returns the screen to show: this list again, or the parent if it vanished. */
	private Screen run(Runnable change, String successText) {
		try {
			change.run();
		} catch (ListException e) {
			return refreshed(page, new Notice(e.getMessage(), UiText.RED));
		}
		Optional<PriorityList> list = lists.find(listId);
		if (list.isPresent() && list.get().isCompleted()) {
			return refreshed(page, new Notice(Component.translatable("skyledger.lists.just_completed").getString(), UiText.GREEN));
		}
		return refreshed(page, successText == null ? null : new Notice(successText, UiText.GREEN));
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
				refreshed(page, null),
				() -> {
					try {
						lists.deleteList(listId);
						return parent;
					} catch (ListException e) {
						return refreshed(page, new Notice(e.getMessage(), UiText.RED));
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
