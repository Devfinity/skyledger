package com.skyledger.ui;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.common.ItemInfo;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Suggests real SkyBlock items for a typed name. The player picks one, searches again with other
 * words, or skips (the entry then stays unlinked and has no price).
 */
public final class ItemPickerScreen extends Screen {

	private static final int KEY_ENTER = 257;
	private static final int KEY_KEYPAD_ENTER = 335;
	private static final int ROW_HEIGHT = 22;
	private static final int FIRST_ROW_Y = 66;

	private final ItemCatalog catalog;
	private final String query;
	private final Function<ItemInfo, Screen> onPick;
	private final Supplier<Screen> onSkip;
	private String typed;
	private EditBox box;
	private boolean noMatches;

	public ItemPickerScreen(Component title, String query, ItemCatalog catalog,
			Function<ItemInfo, Screen> onPick, Supplier<Screen> onSkip) {
		super(title);
		this.query = query;
		this.typed = query;
		this.catalog = catalog;
		this.onPick = onPick;
		this.onSkip = onSkip;
	}

	@Override
	protected void init() {
		catalog.requestLoadIfNeeded();
		int panelWidth = Math.min(320, this.width - 20);
		int x = (this.width - panelWidth) / 2;

		box = new EditBox(this.font, x, 38, panelWidth - 70, 20, Component.translatable("skyledger.picker.search_field"));
		box.setMaxLength(60);
		box.setValue(typed);
		box.setResponder(text -> typed = text);
		this.addRenderableWidget(box);
		this.setInitialFocus(box);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.picker.search"), clicked -> search())
				.bounds(x + panelWidth - 66, 38, 66, 20).build());

		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - 36) / ROW_HEIGHT);
		List<ItemInfo> matches = catalog.search(query, perPage);
		noMatches = matches.isEmpty();
		int y = FIRST_ROW_Y;
		for (ItemInfo item : matches) {
			String label = UiText.truncate(this.font, item.name() + "  (" + item.id() + ")", panelWidth - 12);
			this.addRenderableWidget(Button.builder(Component.literal(label),
							clicked -> this.minecraft.gui.setScreen(onPick.apply(item)))
					.bounds(x, y, panelWidth, 20).build());
			y += ROW_HEIGHT;
		}

		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.picker.skip"), clicked -> this.onClose())
				.bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		UiText.centered(graphics, this.font, this.title.getString(), center, 12, UiText.WHITE);
		UiText.centered(graphics, this.font, Component.translatable("skyledger.picker.hint").getString(), center, 25, UiText.GREY);
		if (!catalog.isLoaded()) {
			String text = catalog.lastError().orElse(Component.translatable("skyledger.picker.loading").getString());
			int color = catalog.lastError().isPresent() ? UiText.RED : UiText.YELLOW;
			UiText.centered(graphics, this.font, UiText.truncate(this.font, text, this.width - 20), center, FIRST_ROW_Y + 4, color);
		} else if (noMatches) {
			UiText.centered(graphics, this.font, Component.translatable("skyledger.picker.none").getString(), center, FIRST_ROW_Y + 4, UiText.GREY);
		}
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == KEY_ENTER || key == KEY_KEYPAD_ENTER) {
			search();
			return true;
		}
		return super.keyPressed(event);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(onSkip.get());
	}

	private void search() {
		this.minecraft.gui.setScreen(new ItemPickerScreen(this.title, typed, catalog, onPick, onSkip));
	}
}
