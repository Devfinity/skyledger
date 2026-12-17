package com.skyledger.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The SkyLedger main menu: one button per {@link MenuEntry} plus a Done button.
 *
 * <p>Navigation rule used by every SkyLedger screen: a screen receives its parent and returns to it
 * in {@link #onClose()}. The menu itself is opened with a {@code null} parent, which closes the
 * menu.
 */
public final class MainMenuScreen extends Screen {

	private static final int BUTTON_WIDTH = 200;
	private static final int BUTTON_HEIGHT = 20;
	private static final int BUTTON_SPACING = 24;
	private static final int FIRST_BUTTON_Y = 56;
	private static final int TEXT_COLOR = 0xFFFFFFFF;
	private static final int HINT_COLOR = 0xFFAAAAAA;

	private final Screen parent;
	private final List<MenuEntry> entries;

	public MainMenuScreen(Screen parent, List<MenuEntry> entries) {
		super(Component.translatable("skyledger.screen.main.title"));
		this.parent = parent;
		this.entries = List.copyOf(entries);
	}

	@Override
	protected void init() {
		int x = (this.width - BUTTON_WIDTH) / 2;
		int y = FIRST_BUTTON_Y;

		for (MenuEntry entry : entries) {
			Button button = Button.builder(entry.title(), clicked -> open(entry))
					.bounds(x, y, BUTTON_WIDTH, BUTTON_HEIGHT)
					.build();
			button.active = entry.isAvailable();
			this.addRenderableWidget(button);
			y += BUTTON_SPACING;
		}

		Button done = Button.builder(Component.translatable("gui.done"), clicked -> this.onClose())
				.bounds(x, this.height - 28, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build();
		this.addRenderableWidget(done);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);

		drawCentered(graphics, this.title.getString(), 20, TEXT_COLOR);
		drawCentered(graphics, Component.translatable("skyledger.screen.main.status").getString(), 34, HINT_COLOR);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private void open(MenuEntry entry) {
		if (entry.isAvailable()) {
			this.minecraft.gui.setScreen(entry.screenFactory().apply(this));
		}
	}

	private void drawCentered(GuiGraphicsExtractor graphics, String text, int y, int color) {
		graphics.text(this.font, text, (this.width - this.font.width(text)) / 2, y, color, true);
	}
}
