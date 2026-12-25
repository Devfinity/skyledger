package com.skyledger.ui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * A small form with one or two text fields, a Save button and a Cancel button.
 *
 * <p>On Save, {@code submit} receives the typed values and returns an error message to show (the
 * form stays open) or an empty Optional on success (the form then shows {@code afterSuccess}).
 * Enter moves to the next field and saves from the last one. Typed text is mirrored into an array so it survives the window being resized.
 */
public final class FormScreen extends ThemedScreen {

	/** One text field. */
	public record Field(Component label, String initialValue, int maxLength) {
	}

	private static final int KEY_ENTER = 257;
	private static final int KEY_KEYPAD_ENTER = 335;

	private final Screen cancelTarget;
	private final List<Field> fields;
	private final Function<String[], Optional<String>> submit;
	private final Supplier<Screen> afterSuccess;
	private final String[] values;
	private EditBox[] boxes;
	private String error = "";
	private int errorY;

	public FormScreen(Component title, List<Field> fields, Screen cancelTarget,
			Function<String[], Optional<String>> submit, Supplier<Screen> afterSuccess) {
		super(title);
		this.fields = List.copyOf(fields);
		this.cancelTarget = cancelTarget;
		this.submit = submit;
		this.afterSuccess = afterSuccess;
		this.values = new String[this.fields.size()];
		for (int i = 0; i < values.length; i++) {
			values[i] = this.fields.get(i).initialValue();
		}
	}

	@Override
	protected void init() {
		beginLayout(340);
		header(this.title.getString());
		int boxWidth = Math.min(260, panelWidth - 24);
		int x = (this.width - boxWidth) / 2;
		boxes = new EditBox[fields.size()];
		int cardHeight = 14 + fields.size() * 40 + 34;
		// Centred in the window (the error line under the card counts as part of the block).
		int cardTop = Math.max(24, (this.height - cardHeight - 16) / 2);
		panel(panelX, cardTop, panelWidth, cardHeight, Theme.CARD, Theme.BORDER);
		int y = cardTop + 28;
		for (int i = 0; i < fields.size(); i++) {
			final int index = i;
			text(x, y - 12, fields.get(i).label().getString(), Theme.MUTED, boxWidth);
			EditBox box = new EditBox(this.font, x, y, boxWidth, 20, fields.get(i).label());
			box.setMaxLength(fields.get(i).maxLength());
			box.setValue(values[i]);
			box.setResponder(text -> values[index] = text);
			this.addRenderableWidget(box);
			boxes[i] = box;
			y += 40;
		}
		this.setInitialFocus(boxes[0]);

		int buttonY = y - 6;
		int half = (boxWidth - 6) / 2;
		addButton(Component.translatable("skyledger.common.save"), x, buttonY, half, 18, Style.PRIMARY, this::save);
		addButton(Component.translatable("gui.cancel"), x + half + 6, buttonY, boxWidth - half - 6, 18, Style.NORMAL, this::onClose);
		errorY = buttonY + 24;
	}

	@Override
	protected void extractLive(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
		if (!error.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, error, this.width - 20), this.width / 2, errorY, Theme.ERROR);
		}
	}

	/**
	 * Enter moves to the next field; Enter in the last field saves. Handled before the text box sees
	 * the key, so it works whichever box has focus.
	 */
	@Override
	public boolean keyPressed(KeyEvent event) {
		int key = event.key();
		if (key == KEY_ENTER || key == KEY_KEYPAD_ENTER) {
			int focused = -1;
			for (int i = 0; i < boxes.length; i++) {
				if (this.getFocused() == boxes[i]) {
					focused = i;
				}
			}
			if (focused >= 0 && focused < boxes.length - 1) {
				this.setFocused(boxes[focused + 1]);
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
		Optional<String> result = submit.apply(values.clone());
		if (result.isPresent()) {
			error = result.get();
		} else {
			this.minecraft.gui.setScreen(afterSuccess.get());
		}
	}

	@Override
	protected boolean showColumn() {
		return false;
	}
}
