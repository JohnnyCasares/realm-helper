package io.realmhelper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.realmhelper.hud.DayBar;
import org.junit.jupiter.api.Test;

class DayBarTest {
	@Test
	void countsDownToTheNextChange() {
		assertEquals(628, DayBar.secondsLeft(0));
		assertEquals(1, DayBar.secondsLeft(DayBar.NIGHT_START - 1));
		assertEquals(546, DayBar.secondsLeft(DayBar.NIGHT_START));
		// Just after sunrise the next night is on the following day.
		assertEquals(655, DayBar.secondsLeft(DayBar.NIGHT_END));
		assertEquals(628, DayBar.secondsLeft(24000L * 500));
	}

	@Test
	void knowsNight() {
		assertFalse(DayBar.isNight(24000L * 3 + 6000));
		assertTrue(DayBar.isNight(24000L * 3 + 18000));
	}
}
