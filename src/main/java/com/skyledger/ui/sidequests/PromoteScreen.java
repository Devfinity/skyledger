package com.skyledger.ui.sidequests;

import com.skyledger.lists.PriorityList;
import com.skyledger.sidequests.Sidequest;
import com.skyledger.sidequests.SidequestException;
import com.skyledger.sidequests.SidequestService;
import com.skyledger.ui.ConfirmDialogScreen;
import com.skyledger.ui.FormScreen;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * Promoting a sidequest: the player chooses between a new priority list (which keeps the sidequest's creation date)
 * and merging the items into one of the open lists (which keeps its own date).
 */
public final class PromoteScreen extends Screen {

	private static final int ROW_HEIGHT = 24;
	private static final int FIRST_ROW_Y = 92;
	private static final int FOOTER_HEIGHT = 40;

	private final Screen cancelTarget;
	private final SidequestService sidequests;
	private final String questId;
	private final Supplier<Screen> afterPromotion;
	private int page;
	private String error = "";

	/**
	 * @param cancelTarget   the screen to return to when the player backs out
	 * @param afterPromotion creates the screen to show once the promotion worked
	 */
	public PromoteScreen(Screen cancelTarget, SidequestService sidequests, String questId, Supplier<Screen> afterPromotion) {
		super(Component.translatable("skyledger.sidequests.promote.title"));
		this.cancelTarget = cancelTarget;
		this.sidequests = sidequests;
		this.questId = questId;
		this.afterPromotion = afterPromotion;
	}

	@Override
	protected void init() {
		Optional<Sidequest> found = sidequests.find(questId);
		if (found.isEmpty()) {
			this.minecraft.gui.setScreen(cancelTarget);
			return;
		}
		Sidequest quest = found.get();
		int panelWidth = Math.min(300, this.width - 20);
		int x = (this.width - panelWidth) / 2;

		Button newList = Button.builder(Component.translatable("skyledger.sidequests.promote.new"), clicked -> openNewListForm(quest))
				.bounds(x, 44, panelWidth, 20).build();
		newList.active = !sidequests.isListsReadOnly();
		this.addRenderableWidget(newList);

		List<PriorityList> targets = sidequests.mergeTargets();
		int perPage = Math.max(1, (this.height - FIRST_ROW_Y - FOOTER_HEIGHT - 24) / ROW_HEIGHT);
		int pageCount = Math.max(1, (targets.size() + perPage - 1) / perPage);
		page = Math.max(0, Math.min(page, pageCount - 1));
		int from = page * perPage;
		int to = Math.min(targets.size(), from + perPage);
		int y = FIRST_ROW_Y;
		for (int i = from; i < to; i++) {
			PriorityList list = targets.get(i);
			String label = UiText.truncate(this.font, list.getName() + " (" + list.getEntries().size() + ")", panelWidth - 12);
			Button row = Button.builder(Component.literal(label), clicked -> confirmMerge(quest, list))
					.bounds(x, y, panelWidth, 20).build();
			row.active = !sidequests.isListsReadOnly();
			this.addRenderableWidget(row);
			y += ROW_HEIGHT;
		}

		int footerY = this.height - 28;
		int pagerY = footerY - 24;
		Button previous = Button.builder(Component.literal("<"), clicked -> changePage(-1))
				.bounds(x, pagerY, 20, 20).build();
		previous.active = page > 0;
		this.addRenderableWidget(previous);
		Button next = Button.builder(Component.literal(">"), clicked -> changePage(1))
				.bounds(x + panelWidth - 20, pagerY, 20, 20).build();
		next.active = page < pageCount - 1;
		this.addRenderableWidget(next);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(this.width / 2 - 50, footerY, 100, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		Optional<Sidequest> found = sidequests.find(questId);
		UiText.centered(graphics, this.font, this.title.getString(), center, 10, UiText.WHITE);
		if (found.isPresent()) {
			String line = Component.translatable("skyledger.sidequests.promote.intro", found.get().getName(), found.get().getEntries().size()).getString();
			UiText.centered(graphics, this.font, UiText.truncate(this.font, line, this.width - 20), center, 26, UiText.GREY);
		}
		if (!error.isEmpty()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, error, this.width - 20), center, 68, UiText.RED);
		}
		String mergeLine = sidequests.mergeTargets().isEmpty()
				? Component.translatable("skyledger.sidequests.promote.no_lists").getString()
				: Component.translatable("skyledger.sidequests.promote.merge").getString();
		UiText.centered(graphics, this.font, UiText.truncate(this.font, mergeLine, this.width - 20), center, 78, UiText.WHITE);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(cancelTarget);
	}

	private void changePage(int delta) {
		page += delta;
		this.minecraft.gui.setScreen(this);
	}

	private void openNewListForm(Sidequest quest) {
		this.minecraft.gui.setScreen(new FormScreen(
				Component.translatable("skyledger.sidequests.promote.form"),
				List.of(new FormScreen.Field(Component.translatable("skyledger.lists.field.name"), quest.getName(), SidequestService.MAX_NAME_LENGTH)),
				this,
				values -> {
					try {
						sidequests.promoteToNewList(questId, values[0]);
						return Optional.empty();
					} catch (SidequestException e) {
						return Optional.of(e.getMessage());
					}
				},
				afterPromotion));
	}

	private void confirmMerge(Sidequest quest, PriorityList list) {
		this.minecraft.gui.setScreen(new ConfirmDialogScreen(
				Component.translatable("skyledger.sidequests.confirm.merge.title"),
				List.of(Component.translatable("skyledger.sidequests.confirm.merge.line1", quest.getEntries().size(), list.getName()).getString(),
						Component.translatable("skyledger.sidequests.confirm.merge.line2").getString()),
				Component.translatable("skyledger.sidequests.confirm.merge.button"),
				this,
				() -> {
					try {
						sidequests.promoteIntoList(questId, list.getId());
						return afterPromotion.get();
					} catch (SidequestException e) {
						error = e.getMessage();
						return this;
					}
				}));
	}
}
