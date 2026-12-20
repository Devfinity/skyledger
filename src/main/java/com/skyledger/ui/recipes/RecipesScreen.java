package com.skyledger.ui.recipes;

import com.skyledger.catalog.ItemCatalog;
import com.skyledger.recipes.RecipeService;
import com.skyledger.ui.ItemFormScreen;
import com.skyledger.ui.UiText;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Optional;

/** The recipes entry screen: shows the state of the recipe data and opens an item look-up. */
public final class RecipesScreen extends Screen {

	private static final int MAX_QUANTITY = 1_000_000;

	private final Screen parent;
	private final RecipeService recipes;
	private final ItemCatalog catalog;

	public RecipesScreen(Screen parent, RecipeService recipes, ItemCatalog catalog) {
		super(Component.translatable("skyledger.recipes.title"));
		this.parent = parent;
		this.recipes = recipes;
		this.catalog = catalog;
	}

	@Override
	protected void init() {
		recipes.requestRecipeLoad();
		catalog.requestLoadIfNeeded();
		int x = this.width / 2 - 100;
		int y = this.height / 2 - 20;
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.recipes.lookup"), clicked -> openLookup())
				.bounds(x, y, 200, 20).build());
		Button reload = Button.builder(Component.translatable("skyledger.recipes.reload"), clicked -> recipes.reloadRecipes())
				.bounds(x, y + 24, 200, 20).build();
		this.addRenderableWidget(reload);
		this.addRenderableWidget(Button.builder(Component.translatable("skyledger.common.back"), clicked -> this.onClose())
				.bounds(x, y + 56, 200, 20).build());
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);
		int center = this.width / 2;
		UiText.centered(graphics, this.font, this.title.getString(), center, 14, UiText.WHITE);
		String status;
		int color = UiText.GREY;
		if (recipes.isDownloading()) {
			status = Component.translatable("skyledger.recipes.status.downloading").getString();
			color = UiText.YELLOW;
		} else if (recipes.isLoaded()) {
			status = Component.translatable("skyledger.recipes.status.loaded", recipes.itemCount()).getString();
		} else {
			status = Component.translatable("skyledger.recipes.status.none").getString();
		}
		UiText.centered(graphics, this.font, UiText.truncate(this.font, status, this.width - 20), center, 34, color);
		Optional<String> error = recipes.lastError();
		if (error.isPresent()) {
			UiText.centered(graphics, this.font, UiText.truncate(this.font, error.get(), this.width - 20), center, 46, UiText.RED);
		}
		UiText.centered(graphics, this.font, Component.translatable("skyledger.recipes.credit").getString(), center, this.height - 14, UiText.GREY);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(parent);
	}

	private void openLookup() {
		int[] chosen = new int[1];
		String[] chosenId = new String[1];
		Screen form = new ItemFormScreen(Component.translatable("skyledger.recipes.lookup.title"), catalog, "", null, "1", 64, this,
				(name, quantity, item) -> {
					if (item == null) {
						return Optional.of(Component.translatable("skyledger.recipes.error.pick").getString());
					}
					int amount;
					try {
						amount = Integer.parseInt(quantity.trim());
					} catch (NumberFormatException e) {
						return Optional.of(Component.translatable("skyledger.recipes.error.quantity").getString());
					}
					if (amount < 1 || amount > MAX_QUANTITY) {
						return Optional.of(Component.translatable("skyledger.recipes.error.quantity").getString());
					}
					chosen[0] = amount;
					chosenId[0] = item.id();
					return Optional.empty();
				},
				() -> new RecipeBreakdownScreen(this, recipes, chosenId[0], chosen[0]));
		this.minecraft.gui.setScreen(form);
	}
}
