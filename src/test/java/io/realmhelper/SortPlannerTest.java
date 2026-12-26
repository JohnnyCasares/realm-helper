package io.realmhelper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

import io.realmhelper.chat.ChatBridge;
import io.realmhelper.sort.SortPlanner;
import io.realmhelper.sort.SortPlanner.Stack;
import io.realmhelper.window.Wire;
import org.junit.jupiter.api.Test;

class SortPlannerTest {
	/** Independent model of a vanilla left click. */
	private static Stack click(List<Stack> slots, int index, Stack cursor) {
		Stack slot = slots.get(index);
		if (!cursor.isEmpty() && !slot.isEmpty() && cursor.kind() == slot.kind()) {
			int added = Math.min(cursor.count(), slot.max() - slot.count());
			slots.set(index, new Stack(slot.kind(), slot.count() + added, slot.max()));
			return cursor.count() == added ? Stack.EMPTY : new Stack(cursor.kind(), cursor.count() - added, cursor.max());
		}
		slots.set(index, cursor);
		return slot;
	}

	private static Map<Integer, Integer> totals(List<Stack> slots) {
		Map<Integer, Integer> totals = new TreeMap<>();
		slots.stream().filter(s -> !s.isEmpty()).forEach(s -> totals.merge(s.kind(), s.count(), Integer::sum));
		return totals;
	}

	@Test
	void sortsRandomChestsWithoutLosingItems() {
		Random random = new Random(1);
		for (int round = 0; round < 20_000; round++) {
			int size = random.nextInt(55);
			int kinds = 1 + random.nextInt(12);
			List<Stack> slots = new ArrayList<>();
			for (int i = 0; i < size; i++) {
				int kind = random.nextInt(kinds);
				int max = kind % 3 == 0 ? 1 : kind % 3 == 1 ? 16 : 64;
				slots.add(random.nextInt(4) == 0 ? Stack.EMPTY : new Stack(kind, 1 + random.nextInt(max), max));
			}
			Map<Integer, Integer> before = totals(slots);

			// As in the game: a few moves, then plan again from what is there.
			int ticks = 0;
			for (List<List<Integer>> plan; !(plan = SortPlanner.plan(slots)).isEmpty(); ticks++) {
				for (List<Integer> move : plan.subList(0, Math.min(3, plan.size()))) {
					Stack cursor = Stack.EMPTY;
					for (int index : move) {
						cursor = click(slots, index, cursor);
					}
					assertTrue(cursor.isEmpty(), "cursor empty after each move");
				}
			}

			assertTrue(ticks < 100, "finishes within the tick limit");
			assertEquals(before, totals(slots));
			for (int i = 1; i < slots.size(); i++) {
				Stack a = slots.get(i - 1);
				Stack b = slots.get(i);
				assertTrue(b.isEmpty() || !a.isEmpty() && (a.kind() < b.kind() || a.kind() == b.kind() && a.count() == a.max()));
			}
		}
	}

	@Test
	void wireKeepsAwkwardText() {
		for (String text : List.of("", "hi", "a\tb", "line\nbreak", "C:\\new", "\\n", "ñ 日本 🎉")) {
			assertEquals(text, Wire.decode(Wire.encode(Wire.LINE, text))[1]);
		}
	}

	@Test
	void folderNamesStayInsideTheLogFolder() {
		assertEquals("My Realm", ChatBridge.folderName("My Realm"));
		assertEquals("other", ChatBridge.folderName(""));
		assertEquals("______etc", ChatBridge.folderName("../../etc"));
	}
}
