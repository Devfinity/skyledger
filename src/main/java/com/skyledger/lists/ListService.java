package com.skyledger.lists;

import com.skyledger.common.CompletionListener;
import com.skyledger.common.GoalSnapshot;
import com.skyledger.common.GoalType;
import com.skyledger.common.ItemKeys;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceService;
import com.skyledger.pricing.PriceState;
import com.skyledger.pricing.PriceStatus;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.pricing.UnavailableReason;
import com.skyledger.pricing.BazaarDetails;
import com.skyledger.pricing.BazaarMode;
import com.skyledger.storage.AsyncSaver;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * All rules for priority lists. The screens call this class and never change lists directly.
 *
 * <p>Rules enforced here:
 * <ul>
 *   <li>A list completes automatically when every entry is done and at least one entry exists.</li>
 *   <li>That includes removing the last unchecked entry, as long as at least one entry remains.</li>
 *   <li>A completed list is locked: it can only be deleted.</li>
 *   <li>Deleting a list never records a completed goal.</li>
 *   <li>If the file on disk was written by a newer version of the mod, lists are read-only so that
 *       nothing is lost.</li>
 * </ul>
 *
 * <p>Call this class from the client thread only. Saving happens on a background thread.
 */
public final class ListService {

	public static final int MAX_LIST_NAME_LENGTH = 40;
	public static final int MAX_ITEM_NAME_LENGTH = 60;
	public static final int MAX_QUANTITY = 1_000_000;

	private final ListsData data;
	private final AsyncSaver<ListsData> saver;
	private final PriceService prices;
	private final CompletionListener completionListener;
	private final Clock clock;
	private final boolean readOnly;

	public ListService(ListsData data, AsyncSaver<ListsData> saver, PriceService prices,
			CompletionListener completionListener, Clock clock) {
		this.data = data;
		this.saver = saver;
		this.prices = prices;
		this.completionListener = completionListener;
		this.clock = clock;
		this.readOnly = data.getSchemaVersion() > ListsData.CURRENT_SCHEMA_VERSION;
		data.repair();
		// Completed lists are removed at once now (Phase 6). Remove ones an earlier version left in the file.
		if (!readOnly && data.mutableLists().removeIf(PriorityList::isCompleted)) {
			persist();
		}
	}

	// ---- reading ----

	public List<PriorityList> lists() {
		return Collections.unmodifiableList(data.mutableLists());
	}

	public Optional<PriorityList> find(String listId) {
		for (PriorityList list : data.mutableLists()) {
			if (list.getId().equals(listId)) {
				return Optional.of(list);
			}
		}
		return Optional.empty();
	}

	/** True if the lists file came from a newer mod version and cannot be changed safely. */
	public boolean isReadOnly() {
		return readOnly;
	}

	public Optional<String> lastSaveError() {
		return saver.lastError();
	}

	// ---- validation (also used by the form screens before they submit) ----

	/** Returns an error message for the player, or empty if the name is acceptable. */
	public Optional<String> validateListName(String raw, String exceptListId) {
		String name = clean(raw);
		if (name.isEmpty()) {
			return Optional.of("The list name cannot be empty.");
		}
		if (name.length() > MAX_LIST_NAME_LENGTH) {
			return Optional.of("The list name can be at most " + MAX_LIST_NAME_LENGTH + " characters.");
		}
		String key = ItemKeys.normalize(name);
		for (PriorityList list : data.mutableLists()) {
			if (!list.getId().equals(exceptListId) && ItemKeys.normalize(list.getName()).equals(key)) {
				return Optional.of("A list with this name already exists.");
			}
		}
		return Optional.empty();
	}

	public Optional<String> validateItemName(String raw) {
		String name = clean(raw);
		if (name.isEmpty()) {
			return Optional.of("The item name cannot be empty.");
		}
		if (name.length() > MAX_ITEM_NAME_LENGTH) {
			return Optional.of("The item name can be at most " + MAX_ITEM_NAME_LENGTH + " characters.");
		}
		return Optional.empty();
	}

	/** Parses a quantity typed by the player. Digits only, 1 to {@link #MAX_QUANTITY}. */
	public static int parseQuantity(String raw) {
		String text = raw == null ? "" : raw.trim();
		if (text.isEmpty() || !text.chars().allMatch(c -> c >= '0' && c <= '9') || text.length() > 9) {
			throw new ListException("The quantity must be a whole number from 1 to " + MAX_QUANTITY + ".");
		}
		int value = Integer.parseInt(text);
		if (value < 1 || value > MAX_QUANTITY) {
			throw new ListException("The quantity must be a whole number from 1 to " + MAX_QUANTITY + ".");
		}
		return value;
	}

	// ---- changing lists ----

	public PriorityList createList(String rawName) {
		requireWritable();
		validateListName(rawName, null).ifPresent(ListService::fail);
		PriorityList list = new PriorityList(clean(rawName), today(), clock.millis());
		data.mutableLists().add(list);
		persist();
		return list;
	}

	/**
	 * Creates a list that already holds the given entries and starts on the given date (a promoted sidequest keeps
	 * its own creation date, so "days taken" counts from when the sidequest was made).
	 */
	public PriorityList createListFrom(String rawName, LocalDate createdOn, List<NewEntry> newEntries) {
		requireWritable();
		validateListName(rawName, null).ifPresent(ListService::fail);
		if (newEntries == null || newEntries.isEmpty()) {
			throw new ListException("There is nothing to put in the list.");
		}
		List<ListEntry> built = new ArrayList<>();
		for (NewEntry newEntry : newEntries) {
			built.add(build(newEntry));
		}
		PriorityList list = new PriorityList(clean(rawName), createdOn, clock.millis());
		list.mutableEntries().addAll(built);
		data.mutableLists().add(list);
		persist();
		return list;
	}

	/**
	 * Adds entries to an open list. An item that is already on the list and not yet done gets its quantity raised
	 * instead of a second line. Everything is checked first, so a refused merge changes nothing. The list keeps its
	 * own creation date.
	 */
	public void mergeEntries(String listId, List<NewEntry> newEntries) {
		requireWritable();
		PriorityList list = requireActive(listId);
		if (newEntries == null || newEntries.isEmpty()) {
			throw new ListException("There is nothing to add to the list.");
		}
		Map<ListEntry, Integer> raised = new IdentityHashMap<>();
		List<ListEntry> additions = new ArrayList<>();
		for (NewEntry newEntry : newEntries) {
			ListEntry built = build(newEntry);
			ListEntry target = null;
			for (ListEntry existing : list.getEntries()) {
				if (!existing.isCompleted() && sameItem(existing, built)) {
					target = existing;
					break;
				}
			}
			if (target != null) {
				int sum = raised.getOrDefault(target, target.getQuantity()) + built.getQuantity();
				checkMergedQuantity(sum, target);
				raised.put(target, sum);
				continue;
			}
			for (ListEntry added : additions) {
				if (sameItem(added, built)) {
					target = added;
					break;
				}
			}
			if (target != null) {
				int sum = target.getQuantity() + built.getQuantity();
				checkMergedQuantity(sum, target);
				target.setQuantity(sum);
			} else {
				additions.add(built);
			}
		}
		for (Map.Entry<ListEntry, Integer> change : raised.entrySet()) {
			change.getKey().setQuantity(change.getValue());
		}
		list.mutableEntries().addAll(additions);
		persist();
	}

	private ListEntry build(NewEntry newEntry) {
		validateItemName(newEntry.name()).ifPresent(ListService::fail);
		checkQuantity(newEntry.quantity());
		ListEntry entry = new ListEntry(clean(newEntry.name()), newEntry.quantity());
		if (newEntry.itemId() != null && !newEntry.itemId().isBlank()) {
			entry.link(newEntry.itemId(), clean(newEntry.name()));
		}
		return entry;
	}

	private static boolean sameItem(ListEntry a, ListEntry b) {
		if (a.isLinked() || b.isLinked()) {
			return a.isLinked() && b.isLinked() && a.getItemId().equals(b.getItemId());
		}
		return ItemKeys.normalize(a.getName()).equals(ItemKeys.normalize(b.getName()));
	}

	private static void checkMergedQuantity(int sum, ListEntry entry) {
		if (sum > MAX_QUANTITY) {
			throw new ListException("Merging would make '" + entry.getName() + "' more than " + MAX_QUANTITY + ".");
		}
	}

	public void renameList(String listId, String rawName) {
		requireWritable();
		PriorityList list = requireActive(listId);
		validateListName(rawName, listId).ifPresent(ListService::fail);
		list.setName(clean(rawName));
		persist();
	}

	/** Deletes a list, completed or not. A deleted list is never recorded as a completed goal. */
	public void deleteList(String listId) {
		requireWritable();
		PriorityList list = require(listId);
		data.mutableLists().remove(list);
		persist();
	}

	public ListEntry addEntry(String listId, String rawName, int quantity) {
		requireWritable();
		PriorityList list = requireActive(listId);
		validateItemName(rawName).ifPresent(ListService::fail);
		checkQuantity(quantity);
		ListEntry entry = new ListEntry(clean(rawName), quantity);
		list.mutableEntries().add(entry);
		persist();
		return entry;
	}

	public void editEntry(String listId, String entryId, String rawName, int quantity) {
		requireWritable();
		PriorityList list = requireActive(listId);
		ListEntry entry = requireEntry(list, entryId);
		validateItemName(rawName).ifPresent(ListService::fail);
		checkQuantity(quantity);
		String newName = clean(rawName);
		if (!ItemKeys.normalize(newName).equals(ItemKeys.normalize(entry.getName()))) {
			// A different name means a different item: the old link no longer applies.
			entry.unlink();
		}
		entry.setName(newName);
		entry.setQuantity(quantity);
		persist();
	}

	/** Links an entry to a real SkyBlock item; the entry takes the item's official name. */
	public void linkEntry(String listId, String entryId, String itemId, String officialName) {
		requireWritable();
		PriorityList list = requireActive(listId);
		ListEntry entry = requireEntry(list, entryId);
		if (itemId == null || itemId.isBlank() || officialName == null || officialName.isBlank()) {
			throw new ListException("That item cannot be linked.");
		}
		entry.link(itemId, officialName);
		persist();
	}

	/**
	 * Removes an entry. If that leaves at least one entry and all of them are done, the list completes.
	 *
	 * @return true if the list completed because of this removal
	 */
	public boolean removeEntry(String listId, String entryId) {
		requireWritable();
		PriorityList list = requireActive(listId);
		ListEntry entry = requireEntry(list, entryId);
		boolean completes = wouldCompleteByRemoving(listId, entryId);
		if (completes) {
			// If recording the goal fails, the entry is put back so nothing is lost.
			list.mutableEntries().remove(entry);
			try {
				return completeList(list);
			} catch (ListException e) {
				list.mutableEntries().add(entry);
				throw e;
			}
		}
		list.mutableEntries().remove(entry);
		persist();
		return false;
	}

	/**
	 * Checks or unchecks an entry. Checking the last open entry completes the list.
	 *
	 * @return true if the list completed because of this change
	 */
	public boolean setEntryCompleted(String listId, String entryId, boolean completed) {
		requireWritable();
		PriorityList list = requireActive(listId);
		ListEntry entry = requireEntry(list, entryId);
		boolean wasCompleted = entry.isCompleted();
		entry.setCompleted(completed);
		if (completed && allDone(list)) {
			try {
				return completeList(list);
			} catch (ListException e) {
				entry.setCompleted(wasCompleted);
				throw e;
			}
		}
		persist();
		return false;
	}

	/** True if checking this entry would complete the list (the screen asks for confirmation first). */
	public boolean wouldCompleteByChecking(String listId, String entryId) {
		PriorityList list = require(listId);
		if (list.isCompleted()) {
			return false;
		}
		ListEntry target = requireEntry(list, entryId);
		if (target.isCompleted()) {
			return false;
		}
		for (ListEntry entry : list.getEntries()) {
			if (entry != target && !entry.isCompleted()) {
				return false;
			}
		}
		return true;
	}

	/** True if removing this entry would complete the list. */
	public boolean wouldCompleteByRemoving(String listId, String entryId) {
		PriorityList list = require(listId);
		if (list.isCompleted()) {
			return false;
		}
		ListEntry target = requireEntry(list, entryId);
		int remaining = 0;
		for (ListEntry entry : list.getEntries()) {
			if (entry == target) {
				continue;
			}
			if (!entry.isCompleted()) {
				return false;
			}
			remaining++;
		}
		return remaining >= 1;
	}

	// ---- prices and totals ----

	/** The price of one unit. An entry that is not linked to a real item has no price. */
	public PriceLookup priceOf(ListEntry entry) {
		if (!entry.isLinked()) {
			return PriceLookup.unavailable(UnavailableReason.NOT_LINKED);
		}
		return prices.lookup(entry.getItemId());
	}

	/** Item ids of linked entries on active lists: the items that prices are needed for. */
	public Set<String> wantedItemIds() {
		Set<String> ids = new LinkedHashSet<>();
		for (PriorityList list : data.mutableLists()) {
			if (list.isCompleted()) {
				continue;
			}
			for (ListEntry entry : list.getEntries()) {
				if (entry.isLinked() && !entry.isCompleted()) {
					ids.add(entry.getItemId());
				}
			}
		}
		return ids;
	}

	/** Asks the price service to refresh the prices these lists need. Returns at once. */
	public RefreshResult requestPriceRefresh(boolean manual) {
		return prices.requestRefresh(wantedItemIds(), manual);
	}

	public PriceStatus priceStatus() {
		return prices.status();
	}

	/** Bazaar buy/sell details of a linked entry, if it is a Bazaar product with data. */
	public Optional<BazaarDetails> bazaarDetails(ListEntry entry) {
		return entry.isLinked() ? prices.bazaarDetails(entry.getItemId()) : Optional.empty();
	}

	public BazaarMode bazaarMode() {
		return prices.bazaarMode();
	}

	public void setBazaarMode(BazaarMode mode) {
		prices.setBazaarMode(mode);
	}

	public CostSummary summarize(PriorityList list) {
		double remainingCoins = 0;
		double completedCoins = 0;
		int remaining = 0;
		int completed = 0;
		int unpriced = 0;
		int stale = 0;
		int unlinked = 0;
		for (ListEntry entry : list.getEntries()) {
			if (entry.isCompleted()) {
				completed++;
			} else {
				remaining++;
			}
			PriceLookup price = priceOf(entry);
			if (!entry.isLinked()) {
				unlinked++;
			}
			if (!price.hasPrice()) {
				unpriced++;
				continue;
			}
			if (price.state() == PriceState.STALE) {
				stale++;
			}
			double line = price.coins() * entry.getQuantity();
			if (entry.isCompleted()) {
				completedCoins += line;
			} else {
				remainingCoins += line;
			}
		}
		return new CostSummary(remainingCoins, completedCoins, remaining, completed, unpriced, stale, unlinked);
	}

	/** Totals over all active lists (completed lists are history, not open costs). */
	public CostSummary summarizeAll() {
		CostSummary total = CostSummary.EMPTY;
		for (PriorityList list : data.mutableLists()) {
			if (!list.isCompleted()) {
				total = total.plus(summarize(list));
			}
		}
		return total;
	}

	// ---- internals ----

	private boolean completeList(PriorityList list) {
		if (list.getEntries().isEmpty()) {
			throw new ListException("An empty list cannot be completed.");
		}
		LocalDate completedOn = today();
		List<GoalSnapshot.Item> items = new ArrayList<>();
		double total = 0;
		int unpriced = 0;
		for (ListEntry entry : list.getEntries()) {
			PriceLookup price = priceOf(entry);
			Double unit = null;
			if (price.hasPrice()) {
				unit = price.coins();
				total += unit * entry.getQuantity();
			} else {
				unpriced++;
			}
			items.add(new GoalSnapshot.Item(
					entry.getName(),
					entry.snapshotKey(),
					entry.getQuantity(),
					unit,
					price.method() == null ? null : price.method().name(),
					price.state().name(),
					price.fetchedAt()));
		}
		GoalSnapshot snapshot = new GoalSnapshot(list.getId(), GoalType.PRIORITY_LIST, list.getName(),
				list.getCreatedOn(), completedOn, items, total, unpriced);
		try {
			completionListener.onGoalCompleted(snapshot);
		} catch (RuntimeException e) {
			throw new ListException("Could not record the completed goal: " + e.getMessage());
		}
		// The goal now lives in the history only. The list is removed from here (its snapshot is already saved).
		data.mutableLists().remove(list);
		persist();
		return true;
	}

	private static boolean allDone(PriorityList list) {
		if (list.getEntries().isEmpty()) {
			return false;
		}
		for (ListEntry entry : list.getEntries()) {
			if (!entry.isCompleted()) {
				return false;
			}
		}
		return true;
	}

	private void persist() {
		saver.save(data);
	}

	private LocalDate today() {
		return LocalDate.now(clock);
	}

	private void requireWritable() {
		if (readOnly) {
			throw new ListException("lists.json was written by a newer version of SkyLedger and is read-only.");
		}
	}

	private PriorityList require(String listId) {
		return find(listId).orElseThrow(() -> new ListException("That list no longer exists."));
	}

	private PriorityList requireActive(String listId) {
		PriorityList list = require(listId);
		if (list.isCompleted()) {
			throw new ListException("A completed list is locked. You can only delete it.");
		}
		return list;
	}

	private static ListEntry requireEntry(PriorityList list, String entryId) {
		for (ListEntry entry : list.getEntries()) {
			if (entry.getId().equals(entryId)) {
				return entry;
			}
		}
		throw new ListException("That item no longer exists.");
	}

	private static void checkQuantity(int quantity) {
		if (quantity < 1 || quantity > MAX_QUANTITY) {
			throw new ListException("The quantity must be a whole number from 1 to " + MAX_QUANTITY + ".");
		}
	}

	private static String clean(String raw) {
		return raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
	}

	private static void fail(String message) {
		throw new ListException(message);
	}
}
