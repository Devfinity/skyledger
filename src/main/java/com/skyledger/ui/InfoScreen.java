package com.skyledger.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** A read-only screen with a title, some lines of text and a Back button. */
public final class InfoScreen extends Screen {

	/** One line of text and its colour. */
	public record Line(String text, int color) {
	}

	private final Screen parent;
	private final List<Line> lines;

	public InfoScreen(Component title, List<Line> lines, Screen parent) {
		super(title);
		this.lines = List.copyOf(lines);
		this.parent = parent;
	}

	@Override
	protected void init() {
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(this.width / 2 - 100, this.height - 28, 200, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int x = Math.max(10, (this.width - 300) / 2);
		UiText.centered(graphics, this.font, UiText.truncate(this.font, this.title.getString(), this.width - 20), this.width / 2, 14, UiText.WHITE);
		int y = 34;
		for (Line line : lines) {
			UiText.left(graphics, this.font, UiText.truncate(this.font, line.text(), this.width - x - 10), x, y, line.color());
			y += 12;
		}
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}
}
