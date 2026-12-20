package com.skyledger.sidequests;

import com.skyledger.common.CompletionListener;
import com.skyledger.common.GoalSnapshot;
import com.skyledger.common.GoalType;
import com.skyledger.common.ItemKeys;
import com.skyledger.lists.CostSummary;
import com.skyledger.lists.ListException;
import com.skyledger.lists.ListService;
import com.skyledger.lists.NewEntry;
import com.skyledger.lists.PriorityList;
import com.skyledger.pricing.BazaarDetails;
import com.skyledger.pricing.BazaarMode;
import com.skyledger.pricing.PriceLookup;
import com.skyledger.pricing.PriceService;
import com.skyledger.pricing.PriceState;
import com.skyledger.pricing.PriceStatus;
import com.skyledger.pricing.RefreshResult;
import com.skyledger.pricing.UnavailableReason;
import com.skyledger.storage.AsyncSaver;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * All rules for sidequests. The screens call this class and never change sidequests directly.
 *
 * <p>Rules enforced here:
 * <ul>
 *   <li>A sidequest needs at least one entry before it can be completed or promoted.</li>
 *   <li>It is completed only by an explicit action. Completing records a goal through {@link CompletionListener}.</li>
 *   <li>Promoting moves its items into a priority list, either a new list (which keeps the sidequest's creation
 *       date) or an existing open list (which keeps its own date). The sidequest is then removed.</li>
 *   <li>A completed sidequest is locked: it can only be deleted. Deleting records nothing.</li>
 *   <li>If the file on disk came from a newer mod version, sidequests are read-only so nothing is lost.</li>
 * </ul>
 *
 * <p>Call this class from the client thread only. Saving happens on a background thread.
 */
public final class SidequestService {

	public static final int MAX_NAME_LENGTH = ListService.MAX_LIST_NAME_LENGTH;

	private final SidequestsData data;
	private final AsyncSaver<SidequestsData> saver;
	private final PriceService prices;
	private final ListService lists;
	private final CompletionListener completionListener;
	private final Clock clock;
	private final boolean readOnly;

	public SidequestService(SidequestsData data, AsyncSaver<SidequestsData> saver, PriceService prices,
			ListService lists, CompletionListener completionListener, Clock clock) {
		this.data = data;
		this.saver = saver;
		this.prices = prices;
		this.lists = lists;
		this.completionListener = completionListener;
		this.clock = clock;
		this.readOnly = data.getSchemaVersion() > SidequestsData.CURRENT_SCHEMA_VERSION;
		data.repair();
		// Promoted and completed sidequests are removed at once now. Remove ones an earlier version left in the file.
		if (!readOnly && data.mutableSidequests().removeIf(quest -> quest.getStatus() == SidequestStatus.PROMOTED
				|| quest.getStatus() == SidequestStatus.COMPLETED)) {
			persist();
		}
	}

	// ---- reading ----

	public List<Sidequest> sidequests() {
		return Collections.unmodifiableList(data.mutableSidequests());
	}

	public Optional<Sidequest> find(String id) {
		for (Sidequest quest : data.mutableSidequests()) {
			if (quest.getId().equals(id)) {
				return Optional.of(quest);
			}
		}
		return Optional.empty();
	}

	public boolean isReadOnly() {
		return readOnly;
	}

	public Optional<String> lastSaveError() {
		return saver.lastError();
	}

	/** The open priority lists a sidequest could be merged into, in the order of the lists screen. */
	public List<PriorityList> mergeTargets() {
		List<PriorityList> targets = new ArrayList<>();
		for (PriorityList list : lists.lists()) {
			if (!list.isCompleted()) {
				targets.add(list);
			}
		}
		return targets;
	}

	public boolean isListsReadOnly() {
		return lists.isReadOnly();
	}

	// ---- validation ----

	public Optional<String> validateName(String raw, String exceptId) {
		String name = clean(raw);
		if (name.isEmpty()) {
			return Optional.of("The sidequest name cannot be empty.");
		}
		if (name.length() > MAX_NAME_LENGTH) {
			return Optional.of("The sidequest name can be at most " + MAX_NAME_LENGTH + " characters.");
		}
		String key = ItemKeys.normalize(name);
		for (Sidequest quest : data.mutableSidequests()) {
			if (!quest.getId().equals(exceptId) && ItemKeys.normalize(quest.getName()).equals(key)) {
				return Optional.of("A sidequest with this name already exists.");
			}
		}
		return Optional.empty();
	}

	// ---- changing sidequests ----

	public Sidequest createSidequest(String rawName) {
		requireWritable();
		validateName(rawName, null).ifPresent(SidequestService::fail);
		Sidequest quest = new Sidequest(clean(rawName), today(), clock.millis());
		data.mutableSidequests().add(quest);
		persist();
		return quest;
	}

	public void renameSidequest(String id, String rawName) {
		requireWritable();
		Sidequest quest = requireActive(id);
		validateName(rawName, id).ifPresent(SidequestService::fail);
		quest.setName(clean(rawName));
		persist();
	}

	/** Deletes a sidequest in any state. Nothing is recorded as a completed goal. */
	public void deleteSidequest(String id) {
		requireWritable();
		Sidequest quest = require(id);
		data.mutableSidequests().remove(quest);
		persist();
	}

	public SidequestEntry addEntry(String id, String rawName, int quantity) {
		requireWritable();
		Sidequest quest = requireActive(id);
		validateItemName(rawName);
		checkQuantity(quantity);
		SidequestEntry entry = new SidequestEntry(clean(rawName), quantity);
		quest.mutableEntries().add(entry);
		persist();
		return entry;
	}

	public void editEntry(String id, String entryId, String rawName, int quantity) {
		requireWritable();
		Sidequest quest = requireActive(id);
		SidequestEntry entry = requireEntry(quest, entryId);
		validateItemName(rawName);
		checkQuantity(quantity);
		String newName = clean(rawName);
		if (!ItemKeys.normalize(newName).equals(ItemKeys.normalize(entry.getName()))) {
			entry.unlink();
		}
		entry.setName(newName);
		entry.setQuantity(quantity);
		persist();
	}

	public void linkEntry(String id, String entryId, String itemId, String officialName) {
		requireWritable();
		Sidequest quest = requireActive(id);
		SidequestEntry entry = requireEntry(quest, entryId);
		if (itemId == null || itemId.isBlank() || officialName == null || officialName.isBlank()) {
			throw new SidequestException("That item cannot be linked.");
		}
		entry.link(itemId, officialName);
		persist();
	}

	public void removeEntry(String id, String entryId) {
		requireWritable();
		Sidequest quest = requireActive(id);
		SidequestEntry entry = requireEntry(quest, entryId);
		quest.mutableEntries().remove(entry);
		persist();
	}

	/** Completes a sidequest: records the goal with a price snapshot, then locks it. Needs at least one entry. */
	public void complete(String id) {
		requireWritable();
		Sidequest quest = requireActive(id);
		if (quest.getEntries().isEmpty()) {
			throw new SidequestException("An empty sidequest cannot be completed. Add at least one item first.");
		}
		LocalDate completedOn = today();
		List<GoalSnapshot.Item> items = new ArrayList<>();
		double total = 0;
		int unpriced = 0;
		for (SidequestEntry entry : quest.getEntries()) {
			PriceLookup price = priceOf(entry);
			Double unit = null;
			if (price.hasPrice()) {
				unit = price.coins();
				total += unit * entry.getQuantity();
			} else {
				unpriced++;
			}
			items.add(new GoalSnapshot.Item(entry.getName(), entry.snapshotKey(), entry.getQuantity(), unit,
					price.method() == null ? null : price.method().name(), price.state().name(), price.fetchedAt()));
		}
		GoalSnapshot snapshot = new GoalSnapshot(quest.getId(), GoalType.SIDEQUEST, quest.getName(),
				quest.getCreatedOn(), completedOn, items, total, unpriced);
		try {
			completionListener.onGoalCompleted(snapshot);
		} catch (RuntimeException e) {
			throw new SidequestException("Could not record the completed goal: " + e.getMessage());
		}
		// The goal now lives in the history only. The sidequest is removed from here.
		data.mutableSidequests().remove(quest);
		persist();
	}

	// ---- promotion ----

	/**
	 * Promotes the sidequest into a new priority list that keeps the sidequest's creation date. The sidequest is
	 * removed afterwards; its items now live in the list.
	 *
	 * @return the id of the new list
	 */
	public String promoteToNewList(String id, String rawListName) {
		requireWritable();
		Sidequest quest = requirePromotable(id);
		PriorityList list;
		try {
			list = lists.createListFrom(rawListName, quest.getCreatedOn(), toNewEntries(quest));
		} catch (ListException e) {
			throw new SidequestException(e.getMessage());
		}
		data.mutableSidequests().remove(quest);
		persist();
		return list.getId();
	}

	/**
	 * Promotes the sidequest by merging its items into an open priority list. The list keeps its own creation date;
	 * an item that is already on the list (and not done) has its quantity raised. The sidequest is removed afterwards.
	 */
	public void promoteIntoList(String id, String listId) {
		requireWritable();
		Sidequest quest = requirePromotable(id);
		lists.find(listId).orElseThrow(() -> new SidequestException("That list no longer exists."));
		try {
			lists.mergeEntries(listId, toNewEntries(quest));
		} catch (ListException e) {
			throw new SidequestException(e.getMessage());
		}
		data.mutableSidequests().remove(quest);
		persist();
	}

	// ---- prices and totals ----

	public PriceLookup priceOf(SidequestEntry entry) {
		if (!entry.isLinked()) {
			return PriceLookup.unavailable(UnavailableReason.NOT_LINKED);
		}
		return prices.lookup(entry.getItemId());
	}

	/** Item ids of linked entries on active sidequests. */
	public Set<String> wantedItemIds() {
		Set<String> ids = new LinkedHashSet<>();
		for (Sidequest quest : data.mutableSidequests()) {
			if (!quest.isActive()) {
				continue;
			}
			for (SidequestEntry entry : quest.getEntries()) {
				if (entry.isLinked()) {
					ids.add(entry.getItemId());
				}
			}
		}
		return ids;
	}

	public RefreshResult requestPriceRefresh(boolean manual) {
		return prices.requestRefresh(wantedItemIds(), manual);
	}

	public PriceStatus priceStatus() {
		return prices.status();
	}

	public Optional<BazaarDetails> bazaarDetails(SidequestEntry entry) {
		return entry.isLinked() ? prices.bazaarDetails(entry.getItemId()) : Optional.empty();
	}

	public BazaarMode bazaarMode() {
		return prices.bazaarMode();
	}

	/** Cost of all items of a sidequest. A sidequest has no done items, so everything counts as remaining. */
	public CostSummary summarize(Sidequest quest) {
		double coins = 0;
		int unpriced = 0;
		int stale = 0;
		int unlinked = 0;
		for (SidequestEntry entry : quest.getEntries()) {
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
			coins += price.coins() * entry.getQuantity();
		}
		return new CostSummary(coins, 0, quest.getEntries().size(), 0, unpriced, stale, unlinked);
	}

	// ---- internals ----

	private List<NewEntry> toNewEntries(Sidequest quest) {
		List<NewEntry> result = new ArrayList<>();
		for (SidequestEntry entry : quest.getEntries()) {
			result.add(new NewEntry(entry.getName(), entry.getItemId(), entry.getQuantity()));
		}
		return result;
	}

	private Sidequest requirePromotable(String id) {
		Sidequest quest = requireActive(id);
		if (quest.getEntries().isEmpty()) {
			throw new SidequestException("An empty sidequest cannot be promoted. Add at least one item first.");
		}
		return quest;
	}

	private void persist() {
		saver.save(data);
	}

	private LocalDate today() {
		return LocalDate.now(clock);
	}

	private void requireWritable() {
		if (readOnly) {
			throw new SidequestException("sidequests.json was written by a newer version of SkyLedger and is read-only.");
		}
	}

	private Sidequest require(String id) {
		return find(id).orElseThrow(() -> new SidequestException("That sidequest no longer exists."));
	}

	private Sidequest requireActive(String id) {
		Sidequest quest = require(id);
		if (!quest.isActive()) {
			throw new SidequestException("A completed sidequest is locked. You can only delete it.");
		}
		return quest;
	}

	private static SidequestEntry requireEntry(Sidequest quest, String entryId) {
		for (SidequestEntry entry : quest.getEntries()) {
			if (entry.getId().equals(entryId)) {
				return entry;
			}
		}
		throw new SidequestException("That item no longer exists.");
	}

	private void validateItemName(String raw) {
		lists.validateItemName(raw).ifPresent(SidequestService::fail);
	}

	private static void checkQuantity(int quantity) {
		if (quantity < 1 || quantity > ListService.MAX_QUANTITY) {
			throw new SidequestException("The quantity must be a whole number from 1 to " + ListService.MAX_QUANTITY + ".");
		}
	}

	private static String clean(String raw) {
		return raw == null ? "" : raw.trim().replaceAll("\\s+", " ");
	}

	private static void fail(String message) {
		throw new SidequestException(message);
	}
}
