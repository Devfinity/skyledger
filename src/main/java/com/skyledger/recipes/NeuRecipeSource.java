package com.skyledger.recipes;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.skyledger.api.Errors;
import com.skyledger.storage.AsyncSaver;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Recipes from NotEnoughUpdates-REPO (MIT licence, Moulberry). The repository is downloaded as one archive on a
 * background thread, reduced to the crafting and forge recipes and cached in {@code recipes.json}. Nothing of it is
 * bundled with the mod. A failed download keeps the old data.
 */
public final class NeuRecipeSource implements RecipeSource {

	/** The repository's branch archive. GitHub redirects this link to its download host. */
	public static final String ARCHIVE_URL = "https://github.com/NotEnoughUpdates/NotEnoughUpdates-REPO/archive/refs/heads/master.zip";

	private static final Logger LOGGER = LoggerFactory.getLogger("skyledger/recipes");
	private static final Duration MAX_AGE = Duration.ofDays(7);
	private static final Duration RETRY_AFTER_FAILURE = Duration.ofMinutes(15);
	private static final Pattern ITEM_FILE = Pattern.compile(".*/items/[^/]+\\.json");
	/** Safety limits against a broken or hostile archive. */
	private static final int MAX_FILE_BYTES = 2_000_000;
	private static final int MAX_ITEM_FILES = 60_000;

	private record Index(Map<String, List<Recipe>> recipes, Map<String, String> names, Map<String, NpcOffer> offers, int count) {
		static final Index EMPTY = new Index(Map.of(), Map.of(), Map.of(), 0);
	}

	/** What reading the archive found. */
	record Archive(List<RecipeData.StoredItem> items, List<RecipeData.StoredOffer> offers) {
	}

	private final ArchiveFetcher fetcher;
	private final String url;
	private final AsyncSaver<RecipeData> saver;
	private final Executor worker;
	private final Clock clock;
	private final AtomicReference<Index> index = new AtomicReference<>(Index.EMPTY);
	private final AtomicReference<String> error = new AtomicReference<>();
	private final AtomicBoolean running = new AtomicBoolean();
	private volatile boolean loaded;
	private volatile long fetchedAtMillis;
	private volatile long lastAttemptMillis;

	public NeuRecipeSource(ArchiveFetcher fetcher, String url, RecipeData stored, AsyncSaver<RecipeData> saver,
			Executor worker, Clock clock) {
		this.fetcher = fetcher;
		this.url = url;
		this.saver = saver;
		this.worker = worker;
		this.clock = clock;
		if (stored != null && !stored.items().isEmpty()) {
			index.set(buildIndex(stored.items(), stored.npcOffers()));
			// A cache written before NPC offers existed is used, but counts as old so it is downloaded again.
			fetchedAtMillis = stored.getSchemaVersion() < 2 ? 0 : stored.getFetchedAtMillis();
			loaded = true;
		}
	}

	@Override
	public boolean isLoaded() {
		return loaded;
	}

	@Override
	public List<Recipe> recipesFor(String itemId) {
		return index.get().recipes().getOrDefault(itemId, List.of());
	}

	@Override
	public Optional<NpcOffer> npcOffer(String itemId) {
		return Optional.ofNullable(index.get().offers().get(itemId));
	}

	@Override
	public Optional<String> displayName(String itemId) {
		String name = index.get().names().get(itemId);
		return name == null || name.isBlank() ? Optional.empty() : Optional.of(name);
	}

	@Override
	public void requestLoadIfNeeded() {
		long now = clock.millis();
		boolean fresh = loaded && now - fetchedAtMillis < MAX_AGE.toMillis();
		boolean recentlyFailed = error.get() != null && now - lastAttemptMillis < RETRY_AFTER_FAILURE.toMillis();
		if (fresh || recentlyFailed) {
			return;
		}
		start();
	}

	@Override
	public void requestReload() {
		start();
	}

	private void start() {
		if (!running.compareAndSet(false, true)) {
			return;
		}
		lastAttemptMillis = clock.millis();
		try {
			worker.execute(this::download);
		} catch (RuntimeException e) {
			running.set(false);
			throw e;
		}
	}

	@Override
	public boolean isDownloading() {
		return running.get();
	}

	@Override
	public int itemCount() {
		return index.get().count();
	}

	@Override
	public Optional<String> lastError() {
		return Optional.ofNullable(error.get());
	}

	private void download() {
		try (InputStream body = fetcher.open(url)) {
			Archive archive = readArchive(body);
			List<RecipeData.StoredItem> items = archive.items();
			if (items.isEmpty()) {
				throw new IOException("the archive contained no recipes");
			}
			long now = clock.millis();
			index.set(buildIndex(items, archive.offers()));
			fetchedAtMillis = now;
			loaded = true;
			error.set(null);
			saver.save(RecipeData.of(items, archive.offers(), now));
		} catch (Exception e) {
			// A failed download keeps the old recipes (if any); only the error message changes.
			LOGGER.warn("Could not download the recipes", e);
			error.set("Recipe download failed: " + Errors.describe(e));
		} finally {
			running.set(false);
		}
	}

	/** Reads every {@code items/*.json} file of the archive and keeps the ones that have a crafting or forge recipe. */
	static Archive readArchive(InputStream archive) throws IOException {
		List<RecipeData.StoredItem> items = new ArrayList<>();
		List<RecipeData.StoredOffer> offers = new ArrayList<>();
		int files = 0;
		try (ZipInputStream zip = new ZipInputStream(archive)) {
			ZipEntry entry;
			while ((entry = zip.getNextEntry()) != null) {
				if (entry.isDirectory() || !ITEM_FILE.matcher(entry.getName()).matches()) {
					continue;
				}
				if (++files > MAX_ITEM_FILES) {
					throw new IOException("the archive has too many item files");
				}
				byte[] bytes = readLimited(zip);
				if (bytes == null) {
					continue;
				}
				try (InputStreamReader reader = new InputStreamReader(new java.io.ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
					var element = JsonParser.parseReader(reader);
					if (element.isJsonObject()) {
						JsonObject file = element.getAsJsonObject();
						NeuRecipeParser.parseItem(file).ifPresent(items::add);
						offers.addAll(NeuRecipeParser.parseNpcOffers(file));
					}
				} catch (RuntimeException e) {
					// One damaged file must not spoil the rest.
					LOGGER.debug("Skipped a recipe file that could not be read: {}", entry.getName());
				}
			}
		}
		return new Archive(items, offers);
	}

	/** Reads the current zip entry, or returns null if it is larger than the limit. */
	private static byte[] readLimited(InputStream in) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[8192];
		int total = 0;
		int read;
		boolean tooBig = false;
		while ((read = in.read(buffer)) != -1) {
			total += read;
			if (total > MAX_FILE_BYTES) {
				tooBig = true;
				continue;
			}
			out.write(buffer, 0, read);
		}
		return tooBig ? null : out.toByteArray();
	}

	private static Index buildIndex(List<RecipeData.StoredItem> items, List<RecipeData.StoredOffer> storedOffers) {
		Map<String, List<Recipe>> recipes = new HashMap<>();
		Map<String, String> names = new HashMap<>();
		for (RecipeData.StoredItem item : items) {
			if (item == null || item.id == null || item.id.isBlank() || item.recipes == null) {
				continue;
			}
			List<Recipe> converted = new ArrayList<>();
			for (RecipeData.StoredRecipe stored : item.recipes) {
				Recipe recipe = convert(stored);
				if (recipe != null) {
					converted.add(recipe);
				}
			}
			if (!converted.isEmpty()) {
				recipes.put(item.id, List.copyOf(converted));
				if (item.name != null && !item.name.isBlank()) {
					names.put(item.id, item.name);
				}
			}
		}
		// The cheapest NPC offer per item. Both the recipe id (COAL-1) and the market id (COAL:1) find it.
		Map<String, NpcOffer> offers = new HashMap<>();
		for (RecipeData.StoredOffer offer : storedOffers) {
			if (offer == null || offer.item == null || offer.item.isBlank() || offer.count < 1 || offer.coins <= 0) {
				continue;
			}
			NpcOffer candidate = new NpcOffer(offer.npc == null ? "" : offer.npc, offer.coins / offer.count);
			for (String key : new String[] {offer.item, RecipeIds.priceId(offer.item)}) {
				NpcOffer known = offers.get(key);
				if (known == null || candidate.coinsPerUnit() < known.coinsPerUnit()) {
					offers.put(key, candidate);
				}
			}
		}
		return new Index(recipes, names, offers, recipes.size());
	}

	private static Recipe convert(RecipeData.StoredRecipe stored) {
		if (stored == null || stored.in == null || stored.in.isEmpty()) {
			return null;
		}
		RecipeType type = "FORGE".equals(stored.type) ? RecipeType.FORGE : RecipeType.CRAFTING;
		List<Ingredient> ingredients = new ArrayList<>();
		for (String text : stored.in) {
			if (text != null && !text.isBlank()) {
				ingredients.add(RecipeIds.parseIngredient(text));
			}
		}
		return ingredients.isEmpty() ? null : new Recipe(type, stored.count, ingredients, stored.duration);
	}
}
