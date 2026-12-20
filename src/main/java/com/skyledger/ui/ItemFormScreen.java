package com.skyledger.ui;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.ItemInfo;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The form for adding or editing a list item, with a search-as-you-type item box.
 *
 * <p>While the name is typed, matching SkyBlock items appear underneath, each with its icon. The player clicks one,
 * moves with the Up and Down keys, or just presses Enter (which takes the highlighted or else the first match). The
 * chosen item is what the entry is linked to, so it gets a real price without any extra step. If nothing matches,
 * the typed name is kept as a custom item without a price.
 *
 * <p>Enter in the name box picks the item and moves to the quantity; Enter in the quantity box saves.
 */
public final class ItemFormScreen extends Screen {

	/** Called on Save with the final name, the typed quantity and the chosen item (null for a custom item). */
	@FunctionalInterface
	public interface Submit {
		Optional<String> apply(String name, String quantity, ItemInfo chosen);
	}

	private static final int KEY_ENTER = 257;
	private static final int KEY_KEYPAD_ENTER = 335;
	private static final int KEY_DOWN = 264;
	private static final int KEY_UP = 265;
	private static final int ROW_HEIGHT = 20;
	private static final int FIRST_ROW_Y = 78;
	private static final int MAX_ROWS = 7;

	private final ItemCatalog catalog;
	private final Screen cancelTarget;
	private final Submit submit;
	private final Supplier<Screen> afterSuccess;
	private final int maxNameLength;

	private String typedName;
	private String typedQuantity;
	private ItemInfo chosen;
	private List<ItemInfo> suggestions = new ArrayList<>();
	private int highlight;
	private boolean settingText;
	private String error = "";

	private EditBox nameBox;
	private EditBox quantityBox;
	private final List<Button> rowButtons = new ArrayList<>();
	private int rowCount;

	public ItemFormScreen(Component title, ItemCatalog catalog, String initialName, ItemInfo initialItem,
			String initialQuantity, int maxNameLength, Screen cancelTarget, Submit submit, Supplier<Screen> afterSuccess) {
		super(title);
		this.catalog = catalog;
		this.typedName = initialName;
		this.chosen = initialItem;
		this.typedQuantity = initialQuantity;
		this.maxNameLength = maxNameLength;
		this.cancelTarget = cancelTarget;
		this.submit = submit;
		this.afterSuccess = afterSuccess;
	}

	@Override
	protected void init() {
		catalog.requestLoadIfNeeded();
		rowButtons.clear();
		int panelWidth = Math.min(320, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		int quantityWidth = 64;

		nameBox = new EditBox(this.font, x, 48, panelWidth - quantityWidth - 6, 20, Component.translatable("skyledger.lists.field.item"));
		nameBox.setMaxLength(maxNameLength);
		nameBox.setValue(typedName);
		nameBox.setResponder(this::onNameTyped);
		this.addRenderableWidget(nameBox);

		quantityBox = new EditBox(this.font, x + panelWidth - quantityWidth, 48, quantityWidth, 20, Component.translatable("skyledger.lists.field.quantity"));
		quantityBox.setMaxLength(7);
		quantityBox.setValue(typedQuantity);
		quantityBox.setResponder(text -> typedQuantity = text);
		this.addRenderableWidget(quantityBox);
		this.setInitialFocus(nameBox);

		rowCount = Math.max(3, Math.min(MAX_ROWS, (this.height - FIRST_ROW_Y - 62) / ROW_HEIGHT));
		for (int i = 0; i < rowCount; i++) {
			final int index = i;
			// The button only provides the frame and the click; the icon and name are drawn over it.
			Button row = Button.builder(Component.empty(), clicked -> choose(index))
					.bounds(x, FIRST_ROW_Y + i * ROW_HEIGHT, panelWidth, ROW_HEIGHT - 2).build();
			rowButtons.add(row);
			this.addRenderableWidget(row);
		}
		updateRows();

		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.save"), clicked -> save())
				.bounds(this.width / 2 - 104, this.height - 28, 100, 20).build());
		this.addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), clicked -> this.onClose())
				.bounds(this.width / 2 + 4, this.height - 28, 100, 20).build());
	}

	// ---- suggestions ----

	private void onNameTyped(String text) {
		if (settingText) {
			return;
		}
		typedName = text;
		if (chosen != null && !chosen.name().equals(text)) {
			chosen = null;
		}
		highlight = 0;
		suggestions = chosen != null ? new ArrayList<>() : new ArrayList<>(catalog.search(text, rowCount));
		updateRows();
	}

	private void updateRows() {
		for (int i = 0; i < rowButtons.size(); i++) {
			Button row = rowButtons.get(i);
			row.visible = i < suggestions.size();
			row.active = row.visible;
		}
	}

	/** Takes the suggestion at {@code index}: the name box shows the official name and the quantity box gets the focus. */
	private void choose(int index) {
		if (index < 0 || index >= suggestions.size()) {
			return;
		}
		pick(suggestions.get(index));
		this.setFocused(quantityBox);
	}

	private void pick(ItemInfo item) {
		chosen = item;
		typedName = item.name();
		settingText = true;
		try {
			nameBox.setValue(item.name());
		} finally {
			settingText = false;
		}
		suggestions = new ArrayList<>();
		updateRows();
	}

	// ---- drawing ----

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		int panelWidth = Math.min(320, this.width - 20);
		int x = (this.width - panelWidth) / 2;
		UiText.centered(graphics, this.font, this.title.getString(), center, 14, UiText.WHITE);
		UiText.left(graphics, this.font, Component.translatable("skyledger.lists.field.item").getString(), x, 37, UiText.GREY);
		UiText.left(graphics, this.font, Component.translatable("skyledger.lists.field.quantity").getString(), x + panelWidth - 64, 37, UiText.GREY);

		for (int i = 0; i < suggestions.size() && i < rowButtons.size(); i++) {
			ItemInfo item = suggestions.get(i);
			int rowY = FIRST_ROW_Y + i * ROW_HEIGHT;
			boolean selected = i == highlight;
			ItemIcons.draw(graphics, item.material(), x + 3, rowY + 0);
			int textX = x + 3 + ItemIcons.SIZE + 4;
			int color = selected ? UiText.YELLOW : UiText.WHITE;
			String label = (selected ? "> " : "") + item.name();
			if (!catalog.isPriced(item.id())) {
				label += " " + Component.translatable("skyledger.form.unpriced").getString();
			}
			UiText.left(graphics, this.font, UiText.truncate(this.font, label, panelWidth - 30), textX, rowY + 5, color);
		}

		int infoY = FIRST_ROW_Y + rowCount * ROW_HEIGHT + 2;
		String hint = hint();
		if (!hint.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, hint, this.width - 20), center, infoY, UiText.GREY);
		}
		if (!error.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, error, this.width - 20), center, this.height - 42, UiText.RED);
		}
	}

	private String hint() {
		if (chosen != null) {
			return Component.translatable("skyledger.form.chosen").getString();
		}
		if (!suggestions.isEmpty()) {
			return Component.translatable("skyledger.form.hint").getString();
		}
		if (!catalog.isLoaded()) {
			return catalog.lastError().orElse(Component.translatable("skyledger.picker.loading").getString());
		}
		if (!typedName.isBlank()) {
			return Component.translatable("skyledger.form.custom").getString();
		}
		return Component.translatable("skyledger.form.start").getString();
	}

	// ---- keys ----

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		boolean inName = this.getFocused() == nameBox;
		if (inName && !suggestions.isEmpty() && (key == KEY_DOWN || key == KEY_UP)) {
			int count = suggestions.size();
			highlight = (highlight + (key == KEY_DOWN ? 1 : count - 1)) % count;
			return true;
		}
		if (key == KEY_ENTER || key == KEY_KEYPAD_ENTER) {
			if (inName) {
				if (chosen == null && !suggestions.isEmpty()) {
					choose(Math.max(0, Math.min(highlight, suggestions.size() - 1)));
				} else {
					this.setFocused(quantityBox);
				}
			} else {
				save();
			}
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(cancelTarget);
	}

	private void save() {
		// Nothing chosen yet but there are matches: take the highlighted (or first) one, as Enter does.
		if (chosen == null && !suggestions.isEmpty()) {
			pick(suggestions.get(Math.max(0, Math.min(highlight, suggestions.size() - 1))));
		}
		String name = chosen != null ? chosen.name() : typedName;
		Optional<String> result = submit.apply(name, typedQuantity, chosen);
		if (result.isPresent()) {
			error = result.get();
		} else {
			this.minecraft.gui.setScreen(afterSuccess.get());
		}
	}
}
