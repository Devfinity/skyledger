package com.skyledger.ui.lists;

import com.skyledger.common.CoinFormat;
import com.skyledger.lists.CostSummary;
import com.skyledger.lists.ListEntry;
import com.skyledger.lists.ListException;
import com.skyledger.lists.ListService;
import com.skyledger.lists.PriorityList;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceState;
import com.skyledger.ui.ConfirmDialogScreen;
import com.skyledger.ui.FormScreen;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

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

	/** Text drawn next to a row's buttons. */
	private record RowText(String name, String price, int priceColor, int y) {
	}

	private final Screen parent;
	private final ListService lists;
	private final String listId;
	private final Notice notice;
	private final List<RowText> rowTexts = new ArrayList<>();
	private int page;

	public ListDetailScreen(Screen parent, ListService lists, String listId) {
		this(parent, lists, listId, 0, null);
	}

	private ListDetailScreen(Screen parent, ListService lists, String listId, int page, Notice notice) {
		super(Component.translatable("skyledger.lists.detail.title"));
		this.parent = parent;
		this.lists = lists;
		this.listId = listId;
		this.page = page;
		this.notice = notice;
	}

	@Override
	protected void init() {
		rowTexts.clear();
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
		Button edit = Button.builder(Component.translatable("skyledger.lists.edit"), clicked -> openEditForm(entry))
				.bounds(editX, y, 38, 20).build();
		edit.active = !locked;
		this.addRenderableWidget(edit);
		Button remove = Button.builder(Component.literal("X"), clicked -> onRemove(entry))
				.bounds(removeX, y, 20, 20).build();
		remove.active = !locked;
		this.addRenderableWidget(remove);

		int textX = x + 28;
		int textWidth = editX - textX - 4;
		String name = UiText.truncate(this.font, entry.getQuantity() + " x " + entry.getName(), textWidth);
		PriceLookup price = lists.priceOf(entry);
		String priceText;
		int priceColor = UiText.GREY;
		if (!price.hasPrice()) {
			priceText = Component.translatable("skyledger.lists.price.unavailable").getString();
			priceColor = UiText.RED;
		} else {
			priceText = CoinFormat.format(price.coins()) + " ea = " + CoinFormat.format(price.coins() * entry.getQuantity());
			if (price.method() != null && price.method().name().equals("PLACEHOLDER")) {
				priceText += " " + Component.translatable("skyledger.lists.price.placeholder").getString();
			}
			if (price.state() == PriceState.STALE) {
				priceText += " " + Component.translatable("skyledger.lists.price.stale").getString();
				priceColor = UiText.YELLOW;
			}
		}
		rowTexts.add(new RowText(name, UiText.truncate(this.font, priceText, textWidth), priceColor, y));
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
		if (list.isCompleted()) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.lists.locked").getString(), center, 48, UiText.GREY);
		}

		Notice shown = currentNotice();
		if (shown != null) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, shown.text(), this.width - 20), center, list.isCompleted() ? 57 : 48, shown.color());
		}

		for (RowText row : rowTexts) {
			UiText.left(graphics, this.font, row.name(), x + 28, row.y() + 1, UiText.WHITE);
			UiText.left(graphics, this.font, row.price(), x + 28, row.y() + 11, row.priceColor());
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
		return new ListDetailScreen(parent, lists, listId, atPage, withNotice);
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
		this.minecraft.gui.setScreen(new FormScreen(
				Component.translatable("skyledger.lists.form.add"),
				List.of(new FormScreen.Field(Component.translatable("skyledger.lists.field.item"), "", ListService.MAX_ITEM_NAME_LENGTH),
						new FormScreen.Field(Component.translatable("skyledger.lists.field.quantity"), "1", 7)),
				refreshed(page, null),
				values -> submitEntry(values, null),
				() -> refreshed(lastPage(), null)));
	}

	private void openEditForm(ListEntry entry) {
		this.minecraft.gui.setScreen(new FormScreen(
				Component.translatable("skyledger.lists.form.edit"),
				List.of(new FormScreen.Field(Component.translatable("skyledger.lists.field.item"), entry.getName(), ListService.MAX_ITEM_NAME_LENGTH),
						new FormScreen.Field(Component.translatable("skyledger.lists.field.quantity"), Integer.toString(entry.getQuantity()), 7)),
				refreshed(page, null),
				values -> submitEntry(values, entry),
				() -> refreshed(page, null)));
	}

	private Optional<String> submitEntry(String[] values, ListEntry existing) {
		try {
			int quantity = ListService.parseQuantity(values[1]);
			if (existing == null) {
				lists.addEntry(listId, values[0], quantity);
			} else {
				lists.editEntry(listId, existing.getId(), values[0], quantity);
			}
			return Optional.empty();
		} catch (ListException e) {
			return Optional.of(e.getMessage());
		}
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
