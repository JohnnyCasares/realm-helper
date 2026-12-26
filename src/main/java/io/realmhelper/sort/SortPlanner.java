package io.realmhelper.sort;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Works out which slots to left-click to sort a container. Pure logic with no Minecraft classes, so
 * it can be unit tested. Items only ever move by ordinary left clicks, exactly as a player would do.
 */
public final class SortPlanner {
	/**
	 * One slot's contents. {@code kind} is equal for items that stack together and lower kinds sort
	 * first. {@code max} is the largest stack the slot takes. An empty slot is {@link #EMPTY}.
	 */
	public record Stack(int kind, int count, int max) {
		public static final Stack EMPTY = new Stack(-1, 0, 0);

		public boolean isEmpty() {
			return count == 0;
		}

		Stack withCount(int newCount) {
			return newCount == 0 ? EMPTY : new Stack(kind, newCount, max);
		}
	}

	private static final Comparator<Stack> ORDER = Comparator.comparing(Stack::isEmpty)
			.thenComparingInt(Stack::kind)
			.thenComparing(Comparator.comparingInt(Stack::count).reversed());

	private final List<Stack> slots;
	private final List<List<Integer>> moves = new ArrayList<>();

	private SortPlanner(List<Stack> slots) {
		this.slots = new ArrayList<>(slots);
	}

	/**
	 * Returns the moves to make, in order. Each move is a list of indexes to left-click, starts and
	 * ends with an empty cursor, and is safe to stop after. An empty result means already sorted.
	 */
	public static List<List<Integer>> plan(List<Stack> slots) {
		SortPlanner planner = new SortPlanner(slots);
		planner.merge();
		planner.arrange();
		return planner.moves;
	}

	private void merge() {
		for (int to = 0; to < slots.size(); to++) {
			for (int from = to + 1; from < slots.size() && isPartial(to); from++) {
				if (isPartial(from) && slots.get(from).kind() == slots.get(to).kind()) {
					move(from, to);
				}
			}
		}
	}

	private void arrange() {
		List<Stack> target = new ArrayList<>(slots);
		target.sort(ORDER);
		for (int to = 0; to < target.size(); to++) {
			if (slots.get(to).equals(target.get(to))) {
				continue;
			}
			// Everything before "to" is final, so the wanted stack is always further on.
			int from = to + 1;
			while (!slots.get(from).equals(target.get(to))) {
				from++;
			}
			move(from, to);
		}
	}

	private boolean isPartial(int slot) {
		Stack stack = slots.get(slot);
		return !stack.isEmpty() && stack.count() < stack.max();
	}

	/** Picks up {@code from}, clicks {@code to}, and puts whatever is then on the cursor back in {@code from}. */
	private void move(int from, int to) {
		Stack moving = slots.get(from);
		Stack other = slots.get(to);
		Stack left;
		if (!other.isEmpty() && other.kind() == moving.kind()) {
			int added = Math.max(0, Math.min(moving.count(), other.max() - other.count()));
			slots.set(to, other.withCount(other.count() + added));
			left = moving.withCount(moving.count() - added);
		} else {
			slots.set(to, moving);
			left = other;
		}
		slots.set(from, left);
		moves.add(left.isEmpty() ? List.of(from, to) : List.of(from, to, from));
	}
}
